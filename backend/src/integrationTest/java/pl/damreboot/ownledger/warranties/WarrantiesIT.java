package pl.damreboot.ownledger.warranties;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.LinkedMultiValueMap;
import pl.damreboot.ownledger.TestcontainersConfiguration;
import pl.damreboot.ownledger.extraction.api.ExtractionConfirmed;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.spaces.SpaceFixtures;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Warranties and dates end to end: added, linked, marked done, made from a confirmed receipt, kept in their space. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
class WarrantiesIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    RestTestClient http;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Clock clock;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    TransactionTemplate transactions;

    private SpaceFixtures fixtures;
    private SpaceFixtures.Caller editor;
    private UUID space;

    private record Response(int status, String body) {
        JsonNode json() {
            return JSON.readTree(body);
        }
    }

    @BeforeEach
    void freshSpace() {
        fixtures = new SpaceFixtures(jdbc);
        editor = fixtures.user("Editor");
        space = fixtures.space("Home", editor);
    }

    @Test
    void aWarrantyOfAnItemShowsWhereItStandsAndTheSummaryCountsIt() {
        var today = LocalDate.now(clock);
        var item = send(HttpMethod.POST, "/items", """
                        {"name": "Laptop Corvo 14", "category": "ELECTRONICS", "purchasedOn": "%s", "price": 6000,
                         "depreciation": "NONE"}""".formatted(today.minusYears(1)))
                .json()
                .path("id")
                .asString();
        var created = send(
                HttpMethod.POST,
                "/coverages",
                coverage("WARRANTY", "Laptop warranty", item, today.minusYears(1), today.plusDays(10), null));
        assertThat(created.status()).as(created.body()).isEqualTo(201);
        var warranty = created.json();
        assertThat(warranty.path("item").path("name").asString()).isEqualTo("Laptop Corvo 14");
        assertThat(warranty.path("state").asString()).isEqualTo("ENDING");
        assertThat(warranty.path("daysLeft").asLong()).isEqualTo(10);
        assertThat(warranty.path("fromReceipt").asBoolean()).isFalse();

        send(
                HttpMethod.POST,
                "/coverages",
                coverage("INSURANCE", "Home insurance", null, today.minusMonths(2), today.plusMonths(10), null));
        send(
                HttpMethod.POST,
                "/coverages",
                coverage("STATUTORY", "Old kettle", null, today.minusYears(3), today.minusYears(1), null));

        var summary = get("/coverages/summary").json();
        assertThat(summary.path("active").asInt()).isEqualTo(2);
        assertThat(summary.path("endingSoon").asInt()).isEqualTo(1);
        assertThat(summary.path("next").get(0).path("title").asString()).isEqualTo("Laptop warranty");

        assertThat(get("/coverages?item=" + item).json().path("total").asInt()).isEqualTo(1);
        assertThat(get("/coverages?state=EXPIRED")
                        .json()
                        .path("coverages")
                        .get(0)
                        .path("title")
                        .asString())
                .isEqualTo("Old kettle");
        var month = today.withDayOfMonth(1);
        assertThat(get("/coverages?from=" + month.minusYears(2) + "&to="
                                + month.minusYears(2).plusMonths(1))
                        .json()
                        .path("total")
                        .asInt())
                .as("only the kettle was running two years ago")
                .isEqualTo(1);

        assertThat(send(HttpMethod.DELETE, "/items/" + item, null).status()).isEqualTo(204);
        assertThat(get("/coverages/" + warranty.path("id").asString())
                        .json()
                        .path("item")
                        .isNull())
                .as("the warranty stays when its item goes")
                .isTrue();
    }

    @Test
    void aRepeatingInspectionMovesToItsNextPeriodWhenDone() {
        var today = LocalDate.now(clock);
        var id = send(
                        HttpMethod.POST,
                        "/coverages",
                        coverage("INSPECTION", "Car inspection", null, today.minusMonths(11), today.plusDays(20), 12))
                .json()
                .path("id")
                .asString();
        var done = send(HttpMethod.POST, "/coverages/" + id + "/done", null).json();
        assertThat(done.path("startsOn").asString())
                .isEqualTo(today.plusDays(20).toString());
        assertThat(done.path("endsOn").asString())
                .isEqualTo(today.plusDays(20).plusMonths(12).toString());
        assertThat(done.path("state").asString()).isEqualTo("UPCOMING");

        var once = send(
                        HttpMethod.POST,
                        "/coverages",
                        coverage("WARRANTY", "Drill", null, today, today.plusYears(2), null))
                .json()
                .path("id")
                .asString();
        assertThat(send(HttpMethod.POST, "/coverages/" + once + "/done", null).body())
                .contains("not-repeating");
    }

    @Test
    void aConfirmedReceiptWithAWarrantyPeriodBecomesAWarrantyOnce() throws InterruptedException {
        var document = upload("drill-invoice");
        var bought = LocalDate.of(2026, 5, 4);
        confirm(document, bought, 24, "Cordless drill DR-18");
        var found = await(() -> get("/coverages").json().path("coverages"), 1);
        var warranty = found.get(0);
        assertThat(warranty.path("title").asString()).isEqualTo("Cordless drill DR-18");
        assertThat(warranty.path("kind").asString()).isEqualTo("WARRANTY");
        assertThat(warranty.path("endsOn").asString()).isEqualTo("2028-05-04");
        assertThat(warranty.path("document").path("name").asString()).isEqualTo("drill invoice");
        assertThat(warranty.path("fromReceipt").asBoolean()).isTrue();

        // Confirmed again with a corrected period: the same warranty follows.
        confirm(document, bought, 36, "Cordless drill DR-18");
        await(() -> get("/coverages?from=2029-01-01").json().path("coverages"), 1);
        assertThat(get("/coverages").json().path("total").asInt()).isEqualTo(1);

        // Once a member changes it, it is theirs: a new confirmation leaves it alone.
        var id = warranty.path("id").asString();
        send(
                HttpMethod.PUT,
                "/coverages/" + id,
                coverage("WARRANTY", "Drill (extended)", null, bought, LocalDate.of(2030, 5, 4), null));
        confirm(document, bought, 12, "Cordless drill DR-18");
        Thread.sleep(1500);
        var kept = get("/coverages/" + id).json();
        assertThat(kept.path("title").asString()).isEqualTo("Drill (extended)");
        assertThat(kept.path("fromReceipt").asBoolean()).isFalse();
    }

    @Test
    void aCoverageIsReachableOnlyThroughItsOwnSpaceAndAViewerOnlyReads() {
        var today = LocalDate.now(clock);
        var id = send(
                        HttpMethod.POST,
                        "/coverages",
                        coverage("WARRANTY", "Mower", null, today, today.plusYears(2), null))
                .json()
                .path("id")
                .asString();
        var other = fixtures.space("Workshop", editor);
        for (var method : new HttpMethod[] {HttpMethod.GET, HttpMethod.DELETE}) {
            var response = call(method, other, "/coverages/" + id, editor, null);
            assertThat(response.status()).as(method.name()).isEqualTo(404);
            assertThat(response.body()).contains("coverage-not-found");
        }
        assertThat(call(HttpMethod.GET, other, "/coverages", editor, null)
                        .json()
                        .path("total")
                        .asInt())
                .isZero();
        assertThat(call(HttpMethod.GET, other, "/coverages/summary", editor, null)
                        .json()
                        .path("active")
                        .asInt())
                .isZero();
        var foreignItem = call(HttpMethod.POST, other, "/items", editor, """
                        {"name": "Saw", "category": "TOOL", "purchasedOn": "2025-01-01", "price": 100,
                         "depreciation": "NONE"}""")
                .json()
                .path("id")
                .asString();
        assertThat(send(
                                HttpMethod.POST,
                                "/coverages",
                                coverage("WARRANTY", "Saw", foreignItem, today, today.plusYears(1), null))
                        .body())
                .contains("unknown-item");

        var viewer = fixtures.user("Viewer");
        fixtures.member(space, viewer, "VIEWER");
        assertThat(call(HttpMethod.GET, space, "/coverages/" + id, viewer, null).status())
                .isEqualTo(200);
        assertThat(call(HttpMethod.DELETE, space, "/coverages/" + id, viewer, null)
                        .status())
                .isEqualTo(403);
        assertThat(call(
                                HttpMethod.POST,
                                space,
                                "/coverages",
                                viewer,
                                coverage("WARRANTY", "X", null, today, today, null))
                        .status())
                .isEqualTo(403);
        var outsider = fixtures.user("Outsider");
        assertThat(call(HttpMethod.GET, space, "/coverages", outsider, null).status())
                .isIn(403, 404);
    }

    @Test
    void wrongDatesAreRefused() {
        var response = send(
                HttpMethod.POST,
                "/coverages",
                coverage("WARRANTY", "Back to front", null, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 4, 1), null));
        assertThat(response.status()).isEqualTo(400);
        assertThat(response.body()).contains("invalid-dates");
    }

    // --- helpers ---

    private void confirm(UUID document, LocalDate date, int months, String product) {
        transactions.executeWithoutResult(status -> events.publishEvent(new ExtractionConfirmed(
                new SpaceId(space),
                document,
                new ExtractionConfirmed.Details(
                        "Tools Corner", null, null, date, null, "PLN", null, months, product, null, List.of()))));
    }

    private static JsonNode await(java.util.function.Supplier<JsonNode> list, int size) {
        var deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (true) {
            var found = list.get();
            if (found.size() == size || System.nanoTime() > deadline) {
                assertThat(found).hasSize(size);
                return found;
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    private static String coverage(
            String kind,
            String title,
            @Nullable String item,
            LocalDate starts,
            LocalDate ends,
            @Nullable Integer repeat) {
        return """
                {"kind": "%s", "title": "%s", "itemId": %s, "startsOn": "%s", "endsOn": "%s", "repeatMonths": %s}""".formatted(kind, title, item == null ? "null" : "\"" + item + "\"", starts, ends, repeat);
    }

    private UUID upload(String name) {
        byte[] pdf;
        try (var document = new PDDocument();
                var out = new ByteArrayOutputStream()) {
            document.addPage(new PDPage());
            document.save(out);
            pdf = out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        var parts = new LinkedMultiValueMap<String, Object>();
        parts.add("file", new ByteArrayResource(pdf) {
            @Override
            public String getFilename() {
                return name + ".pdf";
            }
        });
        var result = http.post()
                .uri("/api/spaces/" + space + "/documents")
                .header("Authorization", editor.bearer())
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts)
                .exchange()
                .returnResult(String.class);
        assertThat(result.getStatus().value()).as(result.getResponseBody()).isEqualTo(201);
        return UUID.fromString(
                JSON.readTree(result.getResponseBody()).path("id").asString());
    }

    private Response get(String path) {
        return send(HttpMethod.GET, path, null);
    }

    private Response send(HttpMethod method, String path, @Nullable String json) {
        return call(method, space, path, editor, json);
    }

    private Response call(
            HttpMethod method, UUID inSpace, String path, SpaceFixtures.Caller caller, @Nullable String json) {
        var request = http.method(method).uri("/api/spaces/" + inSpace + path).header("Authorization", caller.bearer());
        var ready = json == null
                ? request
                : request.contentType(MediaType.APPLICATION_JSON).body(json);
        var result = ready.exchange().returnResult(String.class);
        var body = result.getResponseBody();
        return new Response(result.getStatus().value(), body != null ? body : "");
    }
}
