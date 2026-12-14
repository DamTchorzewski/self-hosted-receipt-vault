package pl.damreboot.ownledger.spaces;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pl.damreboot.ownledger.TestcontainersConfiguration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The browser's way in, as the web app does it: a cookie session, the XSRF-TOKEN cookie echoed in a header, the first
 * account, invitations for the next ones. Uses the JDK client with a cookie jar per "browser".
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "ownledger.auth.signup=invite")
@Import(TestcontainersConfiguration.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AuthIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    /** A browser: its own cookies, and the XSRF token it read from them. */
    final class Browser {
        final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        final HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();

        HttpResponse<String> get(String path) throws Exception {
            return client.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> send(String method, String path, Object body) throws Exception {
            var xsrf = cookies.getCookieStore().getCookies().stream()
                    .filter(c -> c.getName().equals("XSRF-TOKEN"))
                    .findFirst()
                    .map(java.net.HttpCookie::getValue)
                    .orElse("");
            return client.send(
                    HttpRequest.newBuilder(uri(path))
                            .method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)))
                            .header("Content-Type", "application/json")
                            .header("X-XSRF-TOKEN", xsrf)
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
        }

        boolean hasSession() {
            return cookies.getCookieStore().getCookies().stream()
                    .anyMatch(c -> c.getName().equals("ownledger_session"));
        }
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static JsonNode json(HttpResponse<String> response) {
        return JSON.readTree(response.body());
    }

    @Test
    @Order(1)
    void theFirstAccountNeedsNoInvitationAndGetsASpace() throws Exception {
        jdbc.update("delete from user_account");
        var browser = new Browser();
        assertThat(json(browser.get("/api/auth/options")).get("signup").asString())
                .isEqualTo("FIRST_ACCOUNT");

        var signup = browser.send(
                "POST",
                "/api/auth/signup",
                Map.of("email", "Ada@Example.test", "displayName", "Ada", "password", "correct horse battery"));
        assertThat(signup.statusCode()).as(signup.body()).isEqualTo(201);
        var me = json(signup);
        assertThat(me.get("email").asString()).isEqualTo("ada@example.test");
        assertThat(me.get("instanceAdmin").asBoolean()).isTrue();
        assertThat(me.get("spaces")).hasSize(1);
        assertThat(me.get("spaces").get(0).get("role").asString()).isEqualTo("OWNER");
        assertThat(browser.hasSession()).isTrue();

        var setCookie = signup.headers().allValues("Set-Cookie").stream()
                .filter(c -> c.startsWith("ownledger_session="))
                .findFirst()
                .orElseThrow();
        assertThat(setCookie).contains("HttpOnly").contains("SameSite=Lax").contains("Path=/");

        assertThat(browser.get("/api/me").statusCode()).isEqualTo(200);
    }

    @Test
    @Order(2)
    void aWriteWithoutTheXsrfTokenIsRefused() throws Exception {
        var browser = new Browser();
        var response = browser.client.send(
                HttpRequest.newBuilder(uri("/api/auth/login"))
                        .POST(HttpRequest.BodyPublishers.ofString(
                                "{\"email\":\"ada@example.test\",\"password\":\"correct horse battery\"}"))
                        .header("Content-Type", "application/json")
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(403);
    }

    @Test
    @Order(3)
    void signsInAndOutWithAPassword() throws Exception {
        var browser = new Browser();
        browser.get("/api/auth/options");
        var wrong = browser.send(
                "POST", "/api/auth/login", Map.of("email", "ada@example.test", "password", "not the password"));
        assertThat(wrong.statusCode()).isEqualTo(401);
        assertThat(json(wrong).get("code").asString()).isEqualTo("bad-credentials");
        var unknown = browser.send(
                "POST", "/api/auth/login", Map.of("email", "nobody@example.test", "password", "not the password"));
        assertThat(unknown.body()).isEqualTo(wrong.body());

        var login = browser.send(
                "POST", "/api/auth/login", Map.of("email", "ADA@example.test", "password", "correct horse battery"));
        assertThat(login.statusCode()).as(login.body()).isEqualTo(200);
        assertThat(browser.get("/api/me").statusCode()).isEqualTo(200);

        assertThat(browser.send("POST", "/api/auth/logout", Map.of()).statusCode())
                .isEqualTo(204);
        assertThat(browser.get("/api/me").statusCode()).isEqualTo(401);
    }

    @Test
    @Order(4)
    void laterAccountsNeedAnInvitationAndJoinItsSpace() throws Exception {
        var ada = new Browser();
        ada.get("/api/auth/options");
        var me = json(ada.send(
                "POST", "/api/auth/login", Map.of("email", "ada@example.test", "password", "correct horse battery")));
        var spaceId = me.get("spaces").get(0).get("id").asString();

        var stranger = new Browser();
        stranger.get("/api/auth/options");
        assertThat(json(stranger.get("/api/auth/options")).get("signup").asString())
                .isEqualTo("INVITE");
        var closed = stranger.send(
                "POST",
                "/api/auth/signup",
                Map.of("email", "eve@example.test", "displayName", "Eve", "password", "a long password"));
        assertThat(closed.statusCode()).isEqualTo(403);
        assertThat(json(closed).get("code").asString()).isEqualTo("signup-closed");

        var invitation = ada.send("POST", "/api/spaces/" + spaceId + "/invitations", Map.of("role", "EDITOR"));
        assertThat(invitation.statusCode()).as(invitation.body()).isEqualTo(201);
        var token = json(invitation).get("token").asString();
        assertThat(token).startsWith("oli_");

        var bob = new Browser();
        var preview = bob.get("/api/invitations/" + token);
        assertThat(preview.statusCode()).isEqualTo(200);
        assertThat(json(preview).get("invitedBy").asString()).isEqualTo("Ada");

        var signup = bob.send(
                "POST",
                "/api/auth/signup",
                Map.of(
                        "email", "bob@example.test",
                        "displayName", "Bob",
                        "password", "another long password",
                        "invitation", token));
        assertThat(signup.statusCode()).as(signup.body()).isEqualTo(201);
        var bobMe = json(signup);
        assertThat(bobMe.get("spaces")).hasSize(1);
        assertThat(bobMe.get("spaces").get(0).get("id").asString()).isEqualTo(spaceId);
        assertThat(bobMe.get("spaces").get(0).get("role").asString()).isEqualTo("EDITOR");

        assertThat(bob.get("/api/invitations/" + token).statusCode())
                .as("used once")
                .isEqualTo(404);

        var members = json(ada.get("/api/spaces/" + spaceId + "/members"));
        assertThat(members).hasSize(2);
    }

    @Test
    @Order(5)
    void theLastOwnerCannotLeave() throws Exception {
        var ada = new Browser();
        ada.get("/api/auth/options");
        var me = json(ada.send(
                "POST", "/api/auth/login", Map.of("email", "ada@example.test", "password", "correct horse battery")));
        var spaceId = me.get("spaces").get(0).get("id").asString();
        var leave = ada.send("DELETE", "/api/spaces/" + spaceId + "/membership", Map.of());
        assertThat(leave.statusCode()).isEqualTo(409);
        assertThat(json(leave).get("code").asString()).isEqualTo("last-owner");
    }

    @Test
    @Order(6)
    void apiTokensWorkWithoutACookieAndCanBeRevoked() throws Exception {
        var ada = new Browser();
        ada.get("/api/auth/options");
        ada.send("POST", "/api/auth/login", Map.of("email", "ada@example.test", "password", "correct horse battery"));
        var created = json(ada.send("POST", "/api/me/tokens", Map.of("name", "backup script")));
        var secret = created.get("secret").asString();
        assertThat(secret).startsWith("olt_");

        var script = HttpClient.newHttpClient();
        var call = HttpRequest.newBuilder(uri("/api/me"))
                .header("Authorization", "Bearer " + secret)
                .build();
        assertThat(script.send(call, HttpResponse.BodyHandlers.ofString()).statusCode())
                .isEqualTo(200);

        var id = created.get("token").get("id").asString();
        assertThat(ada.send("DELETE", "/api/me/tokens/" + id, Map.of()).statusCode())
                .isEqualTo(204);
        assertThat(script.send(call, HttpResponse.BodyHandlers.ofString()).statusCode())
                .isEqualTo(401);
    }
}
