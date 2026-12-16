package pl.damreboot.ownledger.system.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.damreboot.ownledger.system.api.Capability;
import pl.damreboot.ownledger.system.api.CapabilityStatus;
import pl.damreboot.ownledger.system.api.SystemInfo;

@RestController
@RequestMapping("/api/system")
@Tag(name = "System", description = "What the instance is and can do")
class SystemController {

    private final String version;
    private final List<Capability> capabilities;

    SystemController(ObjectProvider<BuildProperties> build, List<Capability> capabilities) {
        var properties = build.getIfAvailable();
        var found = properties != null ? properties.getVersion() : null;
        this.version = found != null ? found : "dev";
        this.capabilities = capabilities;
    }

    @GetMapping("/info")
    @Operation(summary = "Name, version and optional parts (OCR, local AI) of the running instance")
    SystemInfo info() {
        var statuses = capabilities.stream()
                .map(Capability::status)
                .sorted(Comparator.comparing(CapabilityStatus::id))
                .toList();
        return new SystemInfo("OwnLedger", version, statuses);
    }
}
