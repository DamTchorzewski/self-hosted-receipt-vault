package pl.damreboot.ownledger.system.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.damreboot.ownledger.system.api.SystemInfo;

@RestController
@RequestMapping("/api/system")
@Tag(name = "System", description = "What the instance is and can do")
class SystemController {

    private final SystemInfo info;

    SystemController(ObjectProvider<BuildProperties> build) {
        var properties = build.getIfAvailable();
        var version = properties != null ? properties.getVersion() : null;
        this.info = new SystemInfo("OwnLedger", version != null ? version : "dev");
    }

    @GetMapping("/info")
    @Operation(summary = "Name and version of the running instance")
    SystemInfo info() {
        return info;
    }
}
