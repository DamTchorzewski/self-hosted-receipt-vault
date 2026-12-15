package pl.damreboot.ownledger.spaces.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class SecurityHeadersTest {

    /** The e2e tests run against the Vite preview: it must send the policy the API sends. */
    @Test
    void theWebPreviewSendsTheSamePolicy() throws IOException {
        var config = Files.readString(Path.of("../web/vite.config.ts"));
        var literal = Pattern.compile("const contentSecurityPolicy =\\s*((?:\"[^\"]*\"\\s*\\+?\\s*)+);")
                .matcher(config);
        assertThat(literal.find()).as("contentSecurityPolicy in vite.config.ts").isTrue();
        var policy = new StringBuilder();
        var part = Pattern.compile("\"([^\"]*)\"").matcher(literal.group(1));
        while (part.find()) {
            policy.append(part.group(1));
        }
        assertThat(policy.toString()).isEqualTo(SecurityHeaders.CONTENT_SECURITY_POLICY);
    }
}
