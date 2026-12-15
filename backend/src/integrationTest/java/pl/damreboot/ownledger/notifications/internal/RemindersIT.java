package pl.damreboot.ownledger.notifications.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import pl.damreboot.ownledger.TestcontainersConfiguration;
import pl.damreboot.ownledger.spaces.SpaceFixtures;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reminders end to end against a fake Apprise that answers like the real API: settings and channels through the API,
 * the sweep run at chosen moments around the daylight saving change in Warsaw (29 March 2026, 02:00 -> 03:00), the
 * delivery log, retries and quiet hours. The scheduled job itself runs every few minutes on the real clock and finds
 * nothing of these past dates.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RemindersIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final FakeApprise APPRISE = FakeApprise.start();

    @DynamicPropertySource
    static void apprise(DynamicPropertyRegistry registry) {
        registry.add("ownledger.notifications.apprise-url", APPRISE::url);
    }

    @Autowired
    RestTestClient http;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ReminderSweep sweep;

    private SpaceFixtures fixtures;
    private SpaceFixtures.Caller owner;
    private UUID space;

    @AfterAll
    void stopApprise() {
        APPRISE.stop();
    }

    @BeforeEach
    void fresh() {
        // Coverages of other tests (other spaces) may end on these days too; the counts below are per person.
        fixtures = new SpaceFixtures(jdbc);
        owner = fixtures.user("Owner");
        space = fixtures.space("Home", owner);
        APPRISE.messages.clear();
        APPRISE.status = 200;
    }

    @Test
    void theReminderComesAtNineLocalTimeOnTheDayOfTheChangeAndOnlyOnce() {
        settings(owner, """
                {"enabled": true, "zone": "Europe/Warsaw", "remindAt": "09:00", "daysBefore": [7, 1],
                 "kinds": ["WARRANTY", "INSPECTION"]}""");
        channel(owner, "Phone", "json://phone.example.test/" + owner.id());
        coverage("WARRANTY", "Laptop Corvo 14", "2026-03-30");

        // 1 day before = 29 March 09:00 CEST = 07:00 UTC (it would be 08:00 UTC without the change).
        assertThat(sweep.run(Instant.parse("2026-03-29T06:59:00Z"))).isZero();
        assertThat(mine(owner))
                .as("7 days before was more than two days ago: skipped")
                .isEmpty();
        sweep.run(Instant.parse("2026-03-29T07:00:00Z"));
        var sent = mine(owner);
        assertThat(sent).hasSize(1);
        assertThat(sent.getFirst().path("title").asString()).isEqualTo("Warranty: Laptop Corvo 14 ends in 1 day");
        assertThat(sent.getFirst().path("type").asString()).isEqualTo("warning");

        sweep.run(Instant.parse("2026-03-29T07:05:00Z"));
        sweep.run(Instant.parse("2026-03-29T12:00:00Z"));
        assertThat(mine(owner)).as("sent once").hasSize(1);

        var log = list("/api/me/notifications/deliveries", owner);
        assertThat(log).hasSize(1);
        assertThat(log.get(0).path("status").asString()).isEqualTo("SENT");
        assertThat(log.get(0).path("channel").asString()).isEqualTo("Phone");
        assertThat(log.get(0).path("dueAt").asString()).startsWith("2026-03-29T07:00");
    }

    @Test
    void everyMemberWithAChannelIsRemindedButNobodyOutsideTheSpace() {
        var viewer = fixtures.user("Viewer");
        fixtures.member(space, viewer, "VIEWER");
        var outsider = fixtures.user("Outsider");
        fixtures.space("Elsewhere", outsider);
        for (var person : List.of(owner, viewer, outsider)) {
            settings(person, """
                    {"enabled": true, "zone": "UTC", "remindAt": "08:00", "daysBefore": [30],
                     "kinds": ["INSURANCE"]}""");
            channel(person, "Mail", "json://mail.example.test/" + person.id());
        }
        coverage("INSURANCE", "Home insurance", "2026-05-01");

        sweep.run(Instant.parse("2026-04-01T08:00:00Z"));
        assertThat(mine(owner)).hasSize(1);
        assertThat(mine(viewer)).hasSize(1);
        assertThat(mine(outsider)).isEmpty();
    }

    @Test
    void aFailedReminderIsTriedAgainOutsideQuietHoursThenGivenUp() {
        settings(owner, """
                {"enabled": true, "zone": "Europe/Warsaw", "remindAt": "21:00", "daysBefore": [3],
                 "kinds": ["SERVICE"], "quietFrom": "22:00", "quietTo": "07:00"}""");
        channel(owner, "Discord", "json://discord.example.test/" + owner.id());
        coverage("SERVICE", "Boiler check", "2026-06-13");
        APPRISE.status = 500;

        // 10 June 21:00 CEST = 19:00 UTC: tried, fails.
        sweep.run(Instant.parse("2026-06-10T19:00:00Z"));
        var log = list("/api/me/notifications/deliveries", owner);
        assertThat(log.get(0).path("status").asString()).isEqualTo("FAILED");
        assertThat(log.get(0).path("error").asString()).contains("Apprise answered 500");

        // 23:30 local time is quiet: no retry. 07:00 the next morning: the second attempt, still failing.
        var before = APPRISE.messages.size();
        sweep.run(Instant.parse("2026-06-10T21:30:00Z"));
        assertThat(APPRISE.messages).hasSize(before);
        sweep.run(Instant.parse("2026-06-11T05:00:00Z"));
        sweep.run(Instant.parse("2026-06-11T06:00:00Z"));
        log = list("/api/me/notifications/deliveries", owner);
        assertThat(log.get(0).path("attempts").asInt()).isEqualTo(3);
        assertThat(log.get(0).path("status").asString()).isEqualTo("GAVE_UP");

        APPRISE.status = 200;
        sweep.run(Instant.parse("2026-06-11T07:00:00Z"));
        assertThat(list("/api/me/notifications/deliveries", owner)
                        .get(0)
                        .path("status")
                        .asString())
                .as("given up stays given up")
                .isEqualTo("GAVE_UP");
    }

    @Test
    void aTestMessageReportsWhetherItArrivedAndChannelsAreEachPersonsOwn() {
        var id = channel(owner, "Phone", "tgram://bot-token/chat-id");
        var listed = list("/api/me/notifications/channels", owner);
        assertThat(listed.get(0).path("scheme").asString()).isEqualTo("tgram");
        assertThat(listed.toString()).as("the URL holds tokens").doesNotContain("bot-token");

        var ok = send(HttpMethod.POST, "/api/me/notifications/channels/" + id + "/test", owner, null);
        assertThat(ok.path("sent").asBoolean()).isTrue();
        assertThat(APPRISE.messages.getLast().path("urls").asString()).isEqualTo("tgram://bot-token/chat-id");
        APPRISE.status = 424;
        var failed = send(HttpMethod.POST, "/api/me/notifications/channels/" + id + "/test", owner, null);
        assertThat(failed.path("sent").asBoolean()).isFalse();
        assertThat(failed.path("error").asString()).contains("424");

        var stranger = fixtures.user("Stranger");
        assertThat(status(HttpMethod.POST, "/api/me/notifications/channels/" + id + "/test", stranger))
                .isEqualTo(404);
        assertThat(status(HttpMethod.DELETE, "/api/me/notifications/channels/" + id, stranger))
                .isEqualTo(404);
        assertThat(status(HttpMethod.DELETE, "/api/me/notifications/channels/" + id, owner))
                .isEqualTo(204);
    }

    @Test
    void settingsHaveDefaultsAndRefuseNonsense() {
        var defaults = send(HttpMethod.GET, "/api/me/notifications/settings", owner, null);
        assertThat(defaults.path("remindAt").asString()).isEqualTo("09:00");
        assertThat(defaults.path("daysBefore")).hasSize(3);
        assertThat(defaults.path("sending").asBoolean()).isTrue();

        assertThat(raw(HttpMethod.PUT, "/api/me/notifications/settings", owner, """
                        {"enabled": true, "zone": "Mars/Olympus", "remindAt": "09:00", "daysBefore": [1],
                         "kinds": []}""")
                        .body())
                .contains("invalid-zone");
        assertThat(raw(HttpMethod.PUT, "/api/me/notifications/settings", owner, """
                        {"enabled": true, "zone": "UTC", "remindAt": "09:00", "daysBefore": [1],
                         "kinds": [], "quietFrom": "22:00"}""")
                        .body())
                .contains("invalid-quiet-hours");
        assertThat(raw(HttpMethod.POST, "/api/me/notifications/channels", owner, """
                        {"name": "Bad", "url": "not a url"}""")
                        .status())
                .isEqualTo(400);
    }

    // --- helpers ---

    private List<JsonNode> mine(SpaceFixtures.Caller person) {
        return APPRISE.messages.stream()
                .filter(m -> m.path("urls").asString().endsWith(person.id().toString()))
                .toList();
    }

    private void settings(SpaceFixtures.Caller person, String json) {
        var response = raw(HttpMethod.PUT, "/api/me/notifications/settings", person, json);
        assertThat(response.status()).as(response.body()).isEqualTo(200);
    }

    private String channel(SpaceFixtures.Caller person, String name, String url) {
        return send(HttpMethod.POST, "/api/me/notifications/channels", person, """
                        {"name": "%s", "url": "%s"}""".formatted(name, url))
                .path("id")
                .asString();
    }

    private void coverage(String kind, String title, String endsOn) {
        var response =
                raw(HttpMethod.POST, "/api/spaces/" + space + "/coverages", owner, """
                {"kind": "%s", "title": "%s", "startsOn": "2025-01-01", "endsOn": "%s"}""".formatted(kind, title, endsOn));
        assertThat(response.status()).as(response.body()).isEqualTo(201);
    }

    private JsonNode list(String path, SpaceFixtures.Caller person) {
        return send(HttpMethod.GET, path, person, null);
    }

    private JsonNode send(HttpMethod method, String path, SpaceFixtures.Caller person, @Nullable String json) {
        return JSON.readTree(raw(method, path, person, json).body());
    }

    private int status(HttpMethod method, String path, SpaceFixtures.Caller person) {
        return raw(method, path, person, null).status();
    }

    private record Raw(int status, String body) {}

    private Raw raw(HttpMethod method, String path, SpaceFixtures.Caller person, @Nullable String json) {
        var request = http.method(method).uri(path).header("Authorization", person.bearer());
        var ready = json == null
                ? request
                : request.contentType(MediaType.APPLICATION_JSON).body(json);
        var result = ready.exchange().returnResult(String.class);
        var body = result.getResponseBody();
        return new Raw(result.getStatus().value(), body == null || body.isEmpty() ? "{}" : body);
    }

    /** Answers {@code POST /notify/} like the Apprise API in stateless mode, keeping every message. */
    static final class FakeApprise {

        final List<JsonNode> messages = new CopyOnWriteArrayList<>();
        volatile int status = 200;
        private final HttpServer server;

        private FakeApprise(HttpServer server) {
            this.server = server;
        }

        static FakeApprise start() {
            try {
                var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
                var fake = new FakeApprise(server);
                server.createContext("/notify/", fake::notify);
                server.createContext("/status", exchange -> fake.reply(exchange, 200, "OK"));
                server.start();
                return fake;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        String url() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        void stop() {
            server.stop(0);
        }

        private void notify(HttpExchange exchange) throws IOException {
            messages.add(JSON.readTree(exchange.getRequestBody().readAllBytes()));
            var code = status;
            reply(
                    exchange,
                    code,
                    code == 200 ? "Notification(s) sent." : "One or more notification could not be sent.");
        }

        private void reply(HttpExchange exchange, int code, String body) throws IOException {
            var bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(code, bytes.length);
            try (var out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        }
    }
}
