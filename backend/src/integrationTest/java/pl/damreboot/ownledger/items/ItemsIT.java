package pl.damreboot.ownledger.items;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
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
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.LinkedMultiValueMap;
import pl.damreboot.ownledger.TestcontainersConfiguration;
import pl.damreboot.ownledger.spaces.SpaceFixtures;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Items end to end: an item with its purchase receipt, expenses, the costs and value the API works out, the totals for
 * the overview, and what happens when the receipt is deleted. The arithmetic itself is in {@code OwnershipTest}.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
class ItemsIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    RestTestClient http;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Clock clock;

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
    void anItemCollectsItsExpensesAndShowsWhatItCosts() {
        var receipt = upload("laptop-receipt");
        var bought = LocalDate.now(clock).minusMonths(18);
        var created = send(HttpMethod.POST, "/items", """
                {"name": "Laptop 14", "category": "ELECTRONICS", "purchasedOn": "%s", "price": 6000,
                 "documentId": "%s", "serialNumber": "SN-1", "depreciation": "STRAIGHT_LINE",
                 "lifeMonths": 36, "residual": 600}""".formatted(bought, receipt));
        assertThat(created.status()).as(created.body()).isEqualTo(201);
        var item = created.json();
        assertThat(item.path("currency").asString()).as("the space's currency").isEqualTo("PLN");
        assertThat(item.path("document").path("title").asString()).isEqualTo("laptop receipt");
        var id = item.path("id").asString();

        send(HttpMethod.POST, "/items/" + id + "/expenses", expense(bought.plusMonths(2), "UPGRADE", "400", "RAM"));
        send(HttpMethod.POST, "/items/" + id + "/expenses", expense(bought.plusMonths(12), "PARTS", "350", "Battery"));
        var detail = send(
                        HttpMethod.POST,
                        "/items/" + id + "/expenses",
                        expense(bought.plusMonths(13), "SERVICE", "150", "Cleaning"))
                .json();

        var costs = detail.path("costs");
        assertThat(costs.path("paid").decimalValue()).isEqualByComparingTo("6900");
        assertThat(costs.path("upgrades").decimalValue()).isEqualByComparingTo("400");
        assertThat(costs.path("care").decimalValue()).isEqualByComparingTo("500");
        assertThat(costs.path("value").decimalValue())
                .isBetween(new java.math.BigDecimal("3200"), new java.math.BigDecimal("3400"));
        assertThat(costs.path("perYear").decimalValue())
                .isEqualByComparingTo(costs.path("perMonth").decimalValue().multiply(java.math.BigDecimal.valueOf(12)));
        assertThat(costs.path("curve")).hasSize(37);
        assertThat(costs.path("byCategory").get(0).path("category").asString()).isEqualTo("UPGRADE");
        assertThat(detail.path("expenses")).hasSize(3);
        assertThat(detail.path("expenses").get(0).path("description").asString())
                .isEqualTo("Cleaning");

        var list = get("/items?q=laptop").json();
        assertThat(list.path("total").asInt()).isEqualTo(1);
        assertThat(list.path("items").get(0).path("lastYear")).hasSize(12);
        assertThat(get("/items?document=" + receipt).json().path("total").asInt())
                .isEqualTo(1);
        assertThat(get("/items?category=VEHICLE").json().path("total").asInt()).isZero();

        var totals = get("/items/totals").json();
        assertThat(totals.path("currency").asString()).isEqualTo("PLN");
        assertThat(totals.path("items").asInt()).isEqualTo(1);
        assertThat(totals.path("value").decimalValue())
                .isEqualByComparingTo(costs.path("value").decimalValue());

        assertThat(send(HttpMethod.DELETE, "/documents/" + receipt, null).status())
                .isEqualTo(204);
        assertThat(get("/items/" + id).json().path("document").isMissingNode()
                        || get("/items/" + id).json().path("document").isNull())
                .as("the item stays when its receipt is deleted")
                .isTrue();
    }

    @Test
    void expensesAreChangedAndDeleted() {
        var id = send(HttpMethod.POST, "/items", """
                        {"name": "Bike", "category": "SPORT", "purchasedOn": "2025-04-01", "price": 3000,
                         "currency": "EUR", "depreciation": "DECLINING_BALANCE", "ratePercent": 20}""").json().path("id").asString();
        var expense = send(
                        HttpMethod.POST,
                        "/items/" + id + "/expenses",
                        expense(LocalDate.of(2025, 6, 1), "PARTS", "80", "Tyres"))
                .json()
                .path("expenses")
                .get(0)
                .path("id")
                .asString();

        var changed = send(
                        HttpMethod.PUT,
                        "/items/" + id + "/expenses/" + expense,
                        expense(LocalDate.of(2025, 6, 2), "PARTS", "95.50", "Tyres and tubes"))
                .json();
        assertThat(changed.path("expenses").get(0).path("amount").decimalValue())
                .isEqualByComparingTo("95.50");
        assertThat(changed.path("currency").asString()).isEqualTo("EUR");

        var left = send(HttpMethod.DELETE, "/items/" + id + "/expenses/" + expense, null)
                .json();
        assertThat(left.path("expenses")).isEmpty();
        assertThat(get("/items/totals").json().path("inOtherCurrencies").asInt())
                .isEqualTo(1);

        assertThat(send(HttpMethod.DELETE, "/items/" + id, null).status()).isEqualTo(204);
        assertThat(get("/items/" + id).body()).contains("\"item-not-found\"");
    }

    @Test
    void wrongItemsAreRefused() {
        var noLife = send(HttpMethod.POST, "/items", """
                {"name": "TV", "category": "ELECTRONICS", "purchasedOn": "2025-01-01", "price": 2000,
                 "depreciation": "STRAIGHT_LINE"}""");
        assertThat(noLife.status()).isEqualTo(400);
        assertThat(noLife.body()).contains("\"invalid-depreciation\"");

        var soldBefore = send(HttpMethod.POST, "/items", """
                {"name": "TV", "category": "ELECTRONICS", "purchasedOn": "2025-01-01", "price": 2000,
                 "depreciation": "NONE", "disposedOn": "2024-12-31"}""");
        assertThat(soldBefore.body()).contains("\"invalid-dates\"");

        var foreign = send(HttpMethod.POST, "/items", """
                {"name": "TV", "category": "ELECTRONICS", "purchasedOn": "2025-01-01", "price": 2000,
                 "depreciation": "NONE", "documentId": "%s"}""".formatted(UUID.randomUUID()));
        assertThat(foreign.body()).contains("\"unknown-document\"");

        var negative = send(HttpMethod.POST, "/items", """
                {"name": "TV", "category": "ELECTRONICS", "purchasedOn": "2025-01-01", "price": -1,
                 "depreciation": "NONE"}""");
        assertThat(negative.status()).isEqualTo(400);
    }

    @Test
    void anItemIsReachableOnlyThroughItsOwnSpaceAndAViewerOnlyReads() {
        var id = send(HttpMethod.POST, "/items", """
                        {"name": "Drill", "category": "TOOL", "purchasedOn": "2025-03-01", "price": 450,
                         "depreciation": "NONE"}""").json().path("id").asString();

        // The editor also owns another space: the item's id there is unknown, and nothing leaks into its lists.
        var other = fixtures.space("Workshop", editor);
        for (var method : new HttpMethod[] {HttpMethod.GET, HttpMethod.DELETE}) {
            var response = call(method, other, "/items/" + id, editor, null);
            assertThat(response.status()).as(method.name()).isEqualTo(404);
            assertThat(response.body()).contains("item-not-found");
        }
        var expense = call(
                HttpMethod.POST,
                other,
                "/items/" + id + "/expenses",
                editor,
                expense(LocalDate.of(2025, 4, 1), "PARTS", "20", "Bits"));
        assertThat(expense.status()).isEqualTo(404);
        assertThat(call(HttpMethod.GET, other, "/items", editor, null)
                        .json()
                        .path("total")
                        .asInt())
                .isZero();
        assertThat(call(HttpMethod.GET, other, "/items/totals", editor, null)
                        .json()
                        .path("items")
                        .asInt())
                .isZero();

        var viewer = fixtures.user("Viewer");
        fixtures.member(space, viewer, "VIEWER");
        assertThat(call(HttpMethod.GET, space, "/items/" + id, viewer, null).status())
                .isEqualTo(200);
        assertThat(call(HttpMethod.DELETE, space, "/items/" + id, viewer, null).status())
                .isEqualTo(403);
        assertThat(call(
                                HttpMethod.POST,
                                space,
                                "/items/" + id + "/expenses",
                                viewer,
                                expense(LocalDate.of(2025, 4, 1), "PARTS", "20", "Bits"))
                        .status())
                .isEqualTo(403);

        var outsider = fixtures.user("Outsider");
        assertThat(call(HttpMethod.GET, space, "/items/" + id, outsider, null).status())
                .isIn(403, 404);
        assertThat(get("/items/" + id).status()).isEqualTo(200);
    }

    // --- helpers ---

    private static String expense(LocalDate on, String category, String amount, String description) {
        return """
                {"spentOn": "%s", "category": "%s", "amount": %s, "description": "%s"}""".formatted(on, category, amount, description);
    }

    private UUID upload(String name) {
        byte[] pdf;
        try (var document = new PDDocument();
                var out = new ByteArrayOutputStream()) {
            document.addPage(new PDPage());
            document.getDocumentInformation().setSubject(name);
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
