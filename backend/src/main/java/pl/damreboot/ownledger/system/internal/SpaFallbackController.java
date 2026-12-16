package pl.damreboot.ownledger.system.internal;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the web app's {@code index.html} for its client-side routes (a reload of {@code /items/42} must not answer
 * 404). API, Actuator, OpenAPI and files with an extension are never matched.
 */
@Controller
class SpaFallbackController {

    @GetMapping({
        "/{path:^(?!api|actuator|v3|swagger-ui|assets)[^.]*}",
        "/{path:^(?!api|actuator|v3|swagger-ui|assets)[^.]*}/**"
    })
    String forward() {
        return "forward:/index.html";
    }
}
