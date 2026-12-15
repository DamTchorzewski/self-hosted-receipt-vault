package pl.damreboot.ownledger.extraction;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.LinkedMultiValueMap;
import pl.damreboot.ownledger.TestcontainersConfiguration;
import pl.damreboot.ownledger.spaces.SpaceFixtures;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Extraction end to end: a document is read, its details are read by the rules and a local LLM (a fake Ollama that
 * answers like the real one), a member confirms and corrects them, and the corrections are remembered.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ExtractionIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Duration READING = Duration.ofSeconds(60);
    private static final FakeOllama OLLAMA = FakeOllama.start();

    @DynamicPropertySource
    static void ollama(DynamicPropertyRegistry registry) {
        registry.add("ownledger.ai.url", OLLAMA::url);
    }

    @Autowired
    RestTestClient http;

    @Autowired
    JdbcTemplate jdbc;

    private SpaceFixtures.Caller editor;
    private SpaceFixtures.Caller viewer;
    private UUID space;

    @AfterAll
    void stopOllama() {
        OLLAMA.stop();
    }

    @BeforeEach
    void freshSpace() {
        var fixtures = new SpaceFixtures(jdbc);
        editor = fixtures.user("Editor");
        viewer = fixtures.user("Viewer");
        space = fixtures.space("Home", editor);
        fixtures.member(space, viewer, "VIEWER");
        OLLAMA.answer(null);
        OLLAMA.requests.clear();
    }

    @Test
    void rulesAndTheLocalAiReadAnInvoiceTogether() {
        OLLAMA.answer("""
                {"vendor": "Harbour Lane Hardware Ltd", "total": "144.00", "currency": "GBP",
                 "serialNumber": "HL-2026-77", "date": "2026-03-03", "lines": []}""");
        var id = upload(invoice("Harbour Lane Hardware Ltd", "Total GBP 144.00", "1"));
        var extraction = awaitExtraction(id);

        assertThat(extraction.path("status").asString()).isEqualTo("TO_REVIEW");
        assertThat(extraction.path("method").asString()).isEqualTo("RULES_AND_AI");
        assertThat(extraction.path("model").asString()).isEqualTo("qwen3-vl:4b");
        var fields = extraction.path("fields");
        assertThat(fields.path("total").path("value").asString()).isEqualTo("144.00");
        assertThat(fields.path("total").path("confidence").asString()).isEqualTo("HIGH");
        assertThat(fields.path("vendor").path("reason").asString())
                .isEqualTo("The rules and the local AI read the same.");
        assertThat(fields.path("serialNumber").path("source").asString()).isEqualTo("AI");
        assertThat(fields.path("serialNumber").path("confidence").asString()).isEqualTo("CHECK");
        assertThat(fields.path("number").path("value").asString()).isEqualTo("INV-2026-1");
        assertThat(fields.path("lines").path("items")).hasSize(2);

        var request = OLLAMA.requests.getFirst();
        assertThat(request.path("model").asString()).isEqualTo("qwen3-vl:4b");
        assertThat(request.path("format").path("properties").has("vendor")).isTrue();
        assertThat(request.path("messages").get(0).path("content").asString()).contains("never guess");
        assertThat(request.path("messages").get(1).path("content").asString()).contains("Harbour Lane");
        assertThat(request.path("messages").get(1).has("images"))
                .as("a PDF with a text layer is sent as text only")
                .isFalse();

        var queue = getJson("/extractions/to-review", viewer);
        assertThat(queue.path("total").asLong()).isEqualTo(1);
        assertThat(queue.path("items").get(0).path("title").asString()).isEqualTo("invoice-1");
        assertThat(queue.path("items").get(0).path("total").decimalValue()).isEqualByComparingTo("144.00");
    }

    @Test
    void theRulesStandWhenTheLocalAiDoesNotAnswer() {
        OLLAMA.failing = true;
        try {
            var id = upload(invoice("Quay Tools", "Total GBP 20.00", "2"));
            var extraction = awaitExtraction(id);

            assertThat(extraction.path("method").asString()).isEqualTo("RULES");
            assertThat(extraction.path("note").asString()).contains("local AI did not answer");
            assertThat(extraction.path("fields").path("total").path("value").asString())
                    .isEqualTo("20.00");
        } finally {
            OLLAMA.failing = false;
        }
    }

    @Test
    void aCorrectedShopNameIsRememberedForTheNextDocument() {
        var first = upload(invoice("HARBOUR LANE HDW", "Total GBP 15.00", "3"));
        awaitExtraction(first);
        var confirmed = confirm(first, """
                {"vendor": "Harbour Lane Hardware", "date": "2026-03-03", "total": "15.00", "currency": "GBP",
                 "lines": [{"name": "Cordless drill 18V", "quantity": "1", "unitPrice": "7.50", "amount": "7.50"},
                           {"name": "Batteries AA", "quantity": "1", "unitPrice": "7.50", "amount": "7.50"}]}""");
        assertThat(confirmed.path("status").asString()).isEqualTo("CONFIRMED");
        assertThat(confirmed.path("fields").path("vendor").path("source").asString())
                .isEqualTo("USER");
        assertThat(confirmed.path("fields").path("total").path("reason").asString())
                .isEqualTo("Confirmed by you.");
        assertThat(getJson("/extractions/to-review", editor).path("total").asLong())
                .isZero();

        OLLAMA.requests.clear();
        var second = upload(invoice("HARBOUR LANE HDW", "Total GBP 30.00", "4"));
        var vendor = awaitExtraction(second).path("fields").path("vendor");

        assertThat(vendor.path("value").asString()).isEqualTo("Harbour Lane Hardware");
        assertThat(vendor.path("source").asString()).isEqualTo("MEMORY");
        assertThat(vendor.path("confidence").asString()).isEqualTo("HIGH");
        assertThat(OLLAMA.requests
                        .getFirst()
                        .path("messages")
                        .get(1)
                        .path("content")
                        .asString())
                .as("the correction is an example for the local AI")
                .contains("\"HARBOUR LANE HDW\" is \"Harbour Lane Hardware\"");
    }

    @Test
    void confirmedDetailsSurviveANewReadingUntilAMemberAsks() {
        var id = upload(invoice("Pier Supplies", "Total GBP 9.99", "5"));
        awaitExtraction(id);
        confirm(id, """
                {"vendor": "Pier Supplies Ltd", "total": "9.99", "lines": []}""");

        assertThat(post("/documents/" + id + "/read", editor)).isEqualTo(200);
        awaitDocumentRead(id);
        pause(Duration.ofSeconds(3));
        assertThat(getJson("/documents/" + id + "/extraction", editor)
                        .path("status")
                        .asString())
                .isEqualTo("CONFIRMED");

        assertThat(post("/documents/" + id + "/extraction/read", editor)).isEqualTo(202);
        await(() -> getJson("/documents/" + id + "/extraction", editor)
                .path("status")
                .asString()
                .equals("TO_REVIEW"));
    }

    @Test
    void badValuesAreRefused() {
        var id = upload(invoice("Pier Supplies", "Total GBP 1.00", "6"));
        awaitExtraction(id);

        var date = put(id, "{\"date\": \"2026-02-31\", \"lines\": []}", editor);
        assertThat(date.status()).isEqualTo(400);
        assertThat(date.body()).contains("\"invalid-date\"");
        assertThat(put(id, "{\"currency\": \"pln\", \"lines\": []}", editor).status())
                .isEqualTo(400);
        assertThat(put(id, "{\"lines\": []}", viewer).status()).isEqualTo(403);
        assertThat(put(UUID.randomUUID().toString(), "{\"lines\": []}", editor).body())
                .contains("\"document-not-found\"");
    }

    @Test
    void theHeaderKnowsWhetherTheLocalAiWorks() {
        var info = JSON.readTree(http.get()
                .uri("/api/system/info")
                .exchange()
                .returnResult(String.class)
                .getResponseBody());
        var ai = info.path("capabilities")
                .valueStream()
                .filter(c -> c.path("id").asString().equals("ai"))
                .findFirst()
                .orElseThrow();
        assertThat(ai.path("state").asString()).isEqualTo("ON");
        assertThat(ai.toString()).doesNotContain(OLLAMA.url());
        assertThat(info.path("capabilities").valueStream().map(c -> c.path("id").asString()))
                .contains("ocr");
    }

    // --- helpers ---

    private record Response(int status, String body) {}

    @SuppressWarnings("ArrayRecordComponent")
    private record Pdf(String name, byte[] content) {}

    /** A one-page PDF with a text layer, named {@code invoice-<number>}; the number keeps the files apart. */
    private static Pdf invoice(String vendor, String total, String number) {
        try (var pdf = new PDDocument();
                var out = new ByteArrayOutputStream()) {
            var page = new PDPage();
            pdf.addPage(page);
            try (var text = new PDPageContentStream(pdf, page)) {
                text.beginText();
                text.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                text.setLeading(16);
                text.newLineAtOffset(60, 720);
                for (var line : List.of(
                        vendor,
                        "12 Quay Street, Bristol",
                        "Invoice INV-2026-" + number,
                        "Date: 3 March 2026",
                        "Cordless drill 18V      1 x 7.50",
                        "Batteries AA            1 x 7.50",
                        total)) {
                    text.showText(line);
                    text.newLine();
                }
                text.endText();
            }
            pdf.save(out);
            return new Pdf("invoice-" + number, out.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String upload(Pdf pdf) {
        var parts = new LinkedMultiValueMap<String, Object>();
        parts.add("file", new ByteArrayResource(pdf.content()) {
            @Override
            public String getFilename() {
                return pdf.name() + ".pdf";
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
        return JSON.readTree(result.getResponseBody()).path("id").asString();
    }

    private JsonNode awaitExtraction(String id) {
        var deadline = Instant.now().plus(READING);
        while (true) {
            var response = get("/documents/" + id + "/extraction", editor);
            if (response.status() == 200) {
                return JSON.readTree(response.body());
            }
            assertThat(response.body()).contains("extraction-not-found");
            assertThat(Instant.now()).as("details of %s are read", id).isBefore(deadline);
            pause(Duration.ofMillis(250));
        }
    }

    private void awaitDocumentRead(String id) {
        await(() ->
                getJson("/documents/" + id, editor).path("status").asString().equals("READY"));
    }

    private JsonNode confirm(String id, String json) {
        var response = put(id, json, editor);
        assertThat(response.status()).as(response.body()).isEqualTo(200);
        return JSON.readTree(response.body());
    }

    private Response put(String id, String json, SpaceFixtures.Caller caller) {
        var result = http.put()
                .uri("/api/spaces/" + space + "/documents/" + id + "/extraction")
                .header("Authorization", caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .body(json)
                .exchange()
                .returnResult(String.class);
        var body = result.getResponseBody();
        return new Response(result.getStatus().value(), body != null ? body : "");
    }

    private int post(String path, SpaceFixtures.Caller caller) {
        return http.post()
                .uri("/api/spaces/" + space + path)
                .header("Authorization", caller.bearer())
                .exchange()
                .returnResult(String.class)
                .getStatus()
                .value();
    }

    private Response get(String path, SpaceFixtures.Caller caller) {
        var result = http.get()
                .uri("/api/spaces/" + space + path)
                .header("Authorization", caller.bearer())
                .exchange()
                .returnResult(String.class);
        var body = result.getResponseBody();
        return new Response(result.getStatus().value(), body != null ? body : "");
    }

    private JsonNode getJson(String path, SpaceFixtures.Caller caller) {
        var response = get(path, caller);
        assertThat(response.status()).as(response.body()).isEqualTo(200);
        return JSON.readTree(response.body());
    }

    private static void await(java.util.function.BooleanSupplier condition) {
        var deadline = Instant.now().plus(READING);
        while (!condition.getAsBoolean()) {
            assertThat(Instant.now()).isBefore(deadline);
            pause(Duration.ofMillis(250));
        }
    }

    private static void pause(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** Answers {@code /api/tags} and {@code /api/chat} the way Ollama does; records the chat requests. */
    static final class FakeOllama {

        final List<JsonNode> requests = new CopyOnWriteArrayList<>();
        volatile boolean failing;
        private volatile String answer = "{}";
        private final HttpServer server;

        private FakeOllama(HttpServer server) {
            this.server = server;
        }

        static FakeOllama start() {
            try {
                var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
                var fake = new FakeOllama(server);
                server.createContext("/api/tags", exchange -> fake.reply(exchange, 200, """
                        {"models": [{"name": "qwen3-vl:4b"}]}"""));
                server.createContext("/api/chat", fake::chat);
                server.start();
                return fake;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        String url() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        void answer(String json) {
            answer = json == null ? "{\"lines\": []}" : json;
        }

        void stop() {
            server.stop(0);
        }

        private void chat(HttpExchange exchange) throws IOException {
            var request = JSON.readTree(exchange.getRequestBody().readAllBytes());
            requests.add(request);
            if (failing) {
                reply(exchange, 500, "{\"error\": \"model runner has unexpectedly stopped\"}");
                return;
            }
            ObjectNode response = JSON.createObjectNode();
            response.put("model", request.path("model").asString());
            response.put("created_at", "2026-12-15T10:00:00Z");
            response.putObject("message").put("role", "assistant").put("content", answer);
            response.put("done", true);
            response.put("done_reason", "stop");
            response.put("prompt_eval_count", 100);
            response.put("eval_count", 50);
            reply(exchange, 200, response.toString());
        }

        private void reply(HttpExchange exchange, int status, String body) throws IOException {
            var bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (var out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        }
    }
}
