package pl.damreboot.ownledger.search.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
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
import tools.jackson.databind.node.ArrayNode;

/**
 * Search by meaning end to end against a fake Ollama whose embeddings are bags of concepts (a drill and a "wiertarka"
 * are one concept, so are a fridge and a "lodówka"): documents are read, embedded by the job and found by meaning in
 * Polish and English, a time phrase keeps only its range, another space's documents never show, and a new model embeds
 * everything again. The relevance of a real model is not measured here (ADR 0011).
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SemanticSearchIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final FakeOllama OLLAMA = FakeOllama.start();

    @DynamicPropertySource
    static void ollama(DynamicPropertyRegistry registry) {
        registry.add("ownledger.search.ollama-url", OLLAMA::url);
        registry.add("ownledger.search.model", () -> "fake-embed");
    }

    @Autowired
    RestTestClient http;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EmbeddingIndex index;

    @Autowired
    Clock clock;

    private SpaceFixtures fixtures;
    private SpaceFixtures.Caller editor;
    private UUID space;

    @AfterAll
    void stop() {
        OLLAMA.stop();
    }

    @BeforeEach
    void fresh() {
        fixtures = new SpaceFixtures(jdbc);
        editor = fixtures.user("Editor");
        space = fixtures.space("Home", editor);
    }

    @Test
    void theDrillBoughtLastSpringIsFoundByMeaningAndByItsTime() {
        var spring = TimePhrases.parse("last spring", LocalDate.now(clock)).range();
        assertThat(spring).isNotNull();
        var springDrill = upload("Faktura VAT", "Wiertarka udarowa 18V", "Akumulator 2Ah");
        var autumnDrill = upload("Paragon", "Wiertarka wkretarka", "Wiertla do betonu");
        var fridge = upload("Invoice", "Fridge freezer 300 l", "Delivery");
        var outsider = fixtures.user("Outsider");
        var elsewhere = fixtures.space("Elsewhere", outsider);
        var foreign = upload(elsewhere, outsider, "Faktura", "Wiertarka obca", "Drill");
        embedAll(springDrill, autumnDrill, fridge, foreign);
        dated(springDrill, spring.from().plusDays(40));
        dated(autumnDrill, spring.from().minusMonths(6));

        var drills = search("cordless drill");
        assertThat(ids(drills)).containsExactlyInAnyOrder(springDrill.toString(), autumnDrill.toString());

        var lastSpring = search("the drill I bought last spring");
        assertThat(lastSpring.path("when").path("label").asString()).isEqualTo(spring.label());
        assertThat(ids(lastSpring)).containsExactly(springDrill.toString());

        assertThat(ids(search("lodówka"))).first().isEqualTo(fridge.toString());
        var onlyTime = search("last spring");
        assertThat(ids(onlyTime)).containsExactly(springDrill.toString());
        assertThat(onlyTime.path("available").asBoolean()).isTrue();
        assertThat(onlyTime.path("waiting").asLong()).isZero();
    }

    @Test
    void anotherModelEmbedsEverythingAgain() {
        var doc = upload("Invoice", "Fridge freezer", "Delivery");
        embedAll(doc);
        jdbc.update("UPDATE document_embedding SET model = 'old-model' WHERE document_id = ?", doc);
        assertThat(search("fridge").path("waiting").asLong()).isEqualTo(1);
        assertThat(index.embedWaiting()).isPositive();
        assertThat(ids(search("fridge"))).containsExactly(doc.toString());
    }

    @Test
    void aStrangerCannotSearchTheSpace() {
        var stranger = fixtures.user("Stranger");
        var result = http.get()
                .uri("/api/spaces/" + space + "/search/semantic?q=drill")
                .header("Authorization", stranger.bearer())
                .exchange()
                .returnResult(String.class);
        assertThat(result.getStatus().value()).isEqualTo(404);
    }

    // --- helpers ---

    private void embedAll(UUID... documents) {
        var deadline = Instant.now().plus(Duration.ofSeconds(60));
        while (true) {
            index.embedWaiting();
            var waiting = 0;
            for (var id : documents) {
                var done = jdbc.queryForObject(
                        "SELECT count(*) FROM document_embedding WHERE document_id = ? AND NOT stale",
                        Integer.class,
                        id);
                waiting += done == null || done == 0 ? 1 : 0;
            }
            if (waiting == 0) {
                return;
            }
            assertThat(Instant.now()).as("documents are read and embedded").isBefore(deadline);
            try {
                Thread.sleep(250);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    private void dated(UUID document, LocalDate day) {
        jdbc.update(
                "UPDATE document_embedding SET bought_on = ?, dated_on = ? WHERE document_id = ?", day, day, document);
    }

    private JsonNode search(String query) {
        var result = http.get()
                .uri(b -> b.path("/api/spaces/" + space + "/search/semantic")
                        .queryParam("q", query)
                        .build())
                .header("Authorization", editor.bearer())
                .exchange()
                .returnResult(String.class);
        assertThat(result.getStatus().value()).as(result.getResponseBody()).isEqualTo(200);
        return JSON.readTree(result.getResponseBody());
    }

    private static List<String> ids(JsonNode results) {
        return results.path("results")
                .valueStream()
                .map(r -> r.path("id").asString())
                .toList();
    }

    private UUID upload(String... lines) {
        return upload(space, editor, lines);
    }

    private UUID upload(UUID inSpace, SpaceFixtures.Caller caller, String... lines) {
        byte[] content;
        try (var pdf = new PDDocument();
                var out = new ByteArrayOutputStream()) {
            var page = new PDPage();
            pdf.addPage(page);
            try (var text = new PDPageContentStream(pdf, page)) {
                text.beginText();
                text.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                text.setLeading(16);
                text.newLineAtOffset(60, 720);
                for (var line : lines) {
                    text.showText(line);
                    text.newLine();
                }
                text.showText(UUID.randomUUID().toString());
                text.endText();
            }
            pdf.save(out);
            content = out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        var parts = new LinkedMultiValueMap<String, Object>();
        parts.add("file", new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return "scan.pdf";
            }
        });
        var result = http.post()
                .uri("/api/spaces/" + inSpace + "/documents")
                .header("Authorization", caller.bearer())
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts)
                .exchange()
                .returnResult(String.class);
        assertThat(result.getStatus().value()).as(result.getResponseBody()).isEqualTo(201);
        return UUID.fromString(
                JSON.readTree(result.getResponseBody()).path("id").asString());
    }

    /** Answers {@code POST /api/embed} like Ollama, with a vector of the concepts a text names. */
    static final class FakeOllama {

        private static final Map<String, Integer> CONCEPTS = Map.ofEntries(
                Map.entry("drill", 0),
                Map.entry("wiertarka", 0),
                Map.entry("wiertarki", 0),
                Map.entry("wkretarka", 0),
                Map.entry("wiertla", 0),
                Map.entry("fridge", 1),
                Map.entry("lodowka", 1),
                Map.entry("freezer", 1),
                Map.entry("battery", 2),
                Map.entry("akumulator", 2),
                Map.entry("invoice", 3),
                Map.entry("faktura", 3),
                Map.entry("paragon", 3),
                Map.entry("receipt", 3));

        private final HttpServer server;

        private FakeOllama(HttpServer server) {
            this.server = server;
        }

        static FakeOllama start() {
            try {
                var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
                server.createContext("/api/embed", FakeOllama::embed);
                server.start();
                return new FakeOllama(server);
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

        private static void embed(HttpExchange exchange) throws IOException {
            var request = JSON.readTree(exchange.getRequestBody().readAllBytes());
            var inputs = request.path("input").isArray()
                    ? request.path("input")
                            .valueStream()
                            .map(JsonNode::asString)
                            .toList()
                    : List.of(request.path("input").asString());
            var answer = JSON.createObjectNode();
            answer.put("model", request.path("model").asString());
            ArrayNode embeddings = answer.putArray("embeddings");
            for (var input : inputs) {
                var vector = embeddings.addArray();
                for (var value : vector(input)) {
                    vector.add(value);
                }
            }
            var bytes = JSON.writeValueAsBytes(answer);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (var out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        }

        /** Eight dimensions: one per concept, one for every other word, normalised. */
        static float[] vector(String text) {
            var vector = new float[8];
            var plain = Normalizer.normalize(text.toLowerCase(Locale.ROOT).replace('ł', 'l'), Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "");
            for (var word : plain.split("[^a-z0-9]+", -1)) {
                var concept = CONCEPTS.get(word);
                vector[concept != null ? concept : 7] += concept != null ? 1f : 0.05f;
            }
            vector[6] = 0.01f;
            var norm = 0.0;
            for (var v : vector) {
                norm += v * v;
            }
            for (int i = 0; i < vector.length; i++) {
                vector[i] = (float) (vector[i] / Math.sqrt(norm));
            }
            return vector;
        }
    }
}
