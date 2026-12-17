package pl.damreboot.ownledger.system;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;
import pl.damreboot.ownledger.TestcontainersConfiguration;
import pl.damreboot.ownledger.spaces.SpaceFixtures;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The server's log on the System page: the administrator reads it, filtered and followed; nobody else can. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
class ServerLogIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    RestTestClient http;

    @Autowired
    JdbcTemplate jdbc;

    private record Answer(int status, JsonNode json) {}

    private Answer get(String path, SpaceFixtures.Caller caller) {
        var result = http.get()
                .uri(path)
                .header("Authorization", caller.bearer())
                .exchange()
                .returnResult(String.class);
        var body = result.getResponseBody();
        return new Answer(result.getStatus().value(), JSON.readTree(body == null || body.isEmpty() ? "{}" : body));
    }

    private SpaceFixtures.Caller admin() {
        var caller = new SpaceFixtures(jdbc).user("Admin");
        jdbc.update("update user_account set instance_admin = true where id = ?", caller.id());
        return caller;
    }

    @Test
    void theAdministratorReadsTheLatestLinesFilteredByLevelAndText() {
        var admin = admin();
        var marker = "log-it-" + UUID.randomUUID();
        var logger = LoggerFactory.getLogger("pl.damreboot.ownledger.system.ServerLogIT");
        logger.info("{} quiet", marker);
        logger.warn("{} loud", marker, new IllegalStateException("broken on purpose"));

        var all = get("/api/system/logs?contains=" + marker, admin);
        assertThat(all.status()).isEqualTo(200);
        assertThat(all.json().path("kept").asInt()).isEqualTo(1000);
        assertThat(all.json().path("startedAt").asString()).isNotBlank();
        var lines = all.json().path("lines");
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0).path("message").asString()).isEqualTo(marker + " quiet");
        assertThat(lines.get(0).path("level").asString()).isEqualTo("INFO");
        assertThat(lines.get(0).path("logger").asString()).isEqualTo("p.d.o.s.ServerLogIT");
        assertThat(lines.get(1).path("error").asString())
                .isEqualTo("java.lang.IllegalStateException: broken on purpose");

        var warnings = get("/api/system/logs?level=WARN&contains=" + marker, admin);
        assertThat(warnings.json().path("lines")).hasSize(1);

        var after = lines.get(1).path("seq").asLong();
        logger.info("{} later", marker);
        var newer = get("/api/system/logs?contains=" + marker + "&after=" + after, admin);
        assertThat(newer.json().path("lines")).hasSize(1);
        assertThat(newer.json().path("lines").get(0).path("message").asString()).isEqualTo(marker + " later");
    }

    @Test
    void someoneWhoIsNotTheAdministratorIsRefused() {
        var member = new SpaceFixtures(jdbc).user("Member");
        var answer = get("/api/system/logs", member);
        assertThat(answer.status()).isEqualTo(403);
        assertThat(answer.json().path("code").asString()).isEqualTo("not-administrator");
        assertThat(answer.json().has("lines")).isFalse();
    }

    @Test
    void aWrongLevelIsRefused() {
        assertThat(get("/api/system/logs?level=LOUD", admin()).status()).isEqualTo(400);
    }
}
