package pl.damreboot.ownledger.system.internal;

import ch.qos.logback.classic.Level;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.damreboot.ownledger.spaces.api.CurrentUser;
import pl.damreboot.ownledger.spaces.api.SpaceDirectory;
import pl.damreboot.ownledger.system.api.Capability;
import pl.damreboot.ownledger.system.api.CapabilityStatus;
import pl.damreboot.ownledger.system.api.SystemInfo;

@RestController
@RequestMapping("/api/system")
@Tag(name = "System", description = "What the instance is and can do")
class SystemController {

    /** The marker files Docker and Podman put in every container. */
    private static final boolean CONTAINER =
            Files.exists(Path.of("/.dockerenv")) || Files.exists(Path.of("/run/.containerenv"));

    private final String version;
    private final List<Capability> capabilities;
    private final LogBuffer log;
    private final SpaceDirectory directory;

    SystemController(
            ObjectProvider<BuildProperties> build,
            List<Capability> capabilities,
            LogBuffer log,
            SpaceDirectory directory) {
        var properties = build.getIfAvailable();
        var found = properties != null ? properties.getVersion() : null;
        this.version = found != null ? found : "dev";
        this.capabilities = capabilities;
        this.log = log;
        this.directory = directory;
    }

    /**
     * @param lines the newest lines that match, oldest first
     * @param kept how many lines the server keeps in memory at most
     * @param startedAt when this server started; older lines are gone
     */
    record LogView(List<LogBuffer.LogLine> lines, int kept, Instant startedAt) {}

    @GetMapping("/info")
    @Operation(summary = "Name, version and optional parts (OCR, local AI) of the running instance")
    SystemInfo info() {
        var statuses = capabilities.stream()
                .map(Capability::status)
                .sorted(Comparator.comparing(CapabilityStatus::id))
                .toList();
        return new SystemInfo("OwnLedger", version, statuses, CONTAINER);
    }

    @GetMapping("/logs")
    @Operation(
            operationId = "getServerLog",
            summary = "The latest lines of this server's log (the administrator of the instance only)")
    LogView logs(
            CurrentUser user,
            @RequestParam(defaultValue = "INFO") @Pattern(regexp = "TRACE|DEBUG|INFO|WARN|ERROR") String level,
            @RequestParam(defaultValue = "") String contains,
            @RequestParam(defaultValue = "0") @Min(0) long after,
            @RequestParam(defaultValue = "300") @Min(1) @Max(LogBuffer.CAPACITY) int limit) {
        if (!directory.instanceAdmin(user.id())) {
            var problem = ProblemDetail.forStatusAndDetail(
                    HttpStatus.FORBIDDEN, "Only the administrator of this server can read its log.");
            problem.setProperty("code", "not-administrator");
            throw new ErrorResponseException(HttpStatus.FORBIDDEN, problem, null);
        }
        var started = Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime());
        return new LogView(
                log.lines(Level.toLevel(level), contains.strip(), after, limit), LogBuffer.CAPACITY, started);
    }
}
