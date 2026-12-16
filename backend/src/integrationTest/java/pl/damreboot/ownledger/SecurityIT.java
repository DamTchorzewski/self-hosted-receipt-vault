package pl.damreboot.ownledger;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/** The security headers of every answer and the limit on sign-in attempts (docs/security.md). */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "ownledger.auth.attempts=3")
@Import(TestcontainersConfiguration.class)
class SecurityIT {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void everyAnswerCarriesTheSecurityHeaders() throws Exception {
        for (var path : new String[] {"/api/system/info", "/api/me", "/"}) {
            var headers = get(path).headers();
            assertThat(headers.firstValue("Content-Security-Policy"))
                    .as(path)
                    .hasValueSatisfying(csp -> assertThat(csp)
                            .contains("default-src 'self'", "script-src 'self';", "frame-ancestors 'none'")
                            .doesNotContain("unsafe-eval"));
            assertThat(headers.firstValue("X-Content-Type-Options")).hasValue("nosniff");
            assertThat(headers.firstValue("X-Frame-Options")).hasValue("DENY");
            assertThat(headers.firstValue("Referrer-Policy")).hasValue("same-origin");
            assertThat(headers.firstValue("Cross-Origin-Opener-Policy")).hasValue("same-origin");
            assertThat(headers.firstValue("Permissions-Policy"))
                    .hasValueSatisfying(p -> assertThat(p).contains("camera=()"));
        }
        assertThat(get("/swagger-ui/index.html").headers().firstValue("Content-Security-Policy"))
                .hasValueSatisfying(csp -> assertThat(csp).contains("style-src 'self' 'unsafe-inline'"));
    }

    @Test
    void signingInTooOftenFromOneAddressIsSlowedDown() throws Exception {
        var statuses = new int[5];
        for (var i = 0; i < statuses.length; i++) {
            var answer = http.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/login"))
                            .POST(HttpRequest.BodyPublishers.ofString(
                                    "{\"email\":\"nobody@example.test\",\"password\":\"wrong password\"}"))
                            .header("Content-Type", "application/json")
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            statuses[i] = answer.statusCode();
            if (i == statuses.length - 1) {
                assertThat(answer.headers().firstValue("Retry-After")).isPresent();
                assertThat(answer.body()).contains("too-many-attempts");
            }
        }
        // Three attempts get an answer (refused here without the XSRF token), the rest wait.
        assertThat(statuses).containsExactly(403, 403, 403, 429, 429);
    }
}
