package pl.damreboot.ownledger.documents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.LinkedMultiValueMap;
import pl.damreboot.ownledger.TestcontainersConfiguration;
import pl.damreboot.ownledger.spaces.SpaceFixtures;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Documents end to end against PostgreSQL, the job queue and the file system store, with fixture receipts in Polish and
 * English (src/integrationTest/resources/fixtures, made-up shops):
 *
 * <ul>
 *   <li>{@code invoice-en.pdf}: an English invoice with a text layer;
 *   <li>{@code receipt-pl.png}: a photo of a Polish receipt, read with OCR;
 *   <li>{@code scan-pl.pdf}: a scanned Polish warranty card without a text layer, read with OCR.
 * </ul>
 *
 * OCR needs the {@code tesseract} binary with Polish and English; without it the OCR cases are skipped, unless
 * {@code OWNLEDGER_REQUIRE_OCR} is set (CI), which makes them fail instead.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DocumentsIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Duration READING = Duration.ofSeconds(90);

    @Autowired
    RestTestClient http;

    @Autowired
    JdbcTemplate jdbc;

    @Value("${ownledger.storage.path}")
    Path blobs;

    private SpaceFixtures fixtures;
    private boolean ocr;
    private SpaceFixtures.Caller editor;
    private SpaceFixtures.Caller owner;
    private UUID space;

    @BeforeAll
    void checkOcr() {
        fixtures = new SpaceFixtures(jdbc);
        ocr = tesseractAnswers();
        if (System.getenv("OWNLEDGER_REQUIRE_OCR") != null) {
            assertThat(ocr)
                    .as("OWNLEDGER_REQUIRE_OCR is set, but tesseract does not run")
                    .isTrue();
        }
    }

    @BeforeEach
    void freshSpace() {
        editor = fixtures.user("Editor");
        owner = fixtures.user("Owner");
        space = fixtures.space("Home", owner);
        fixtures.member(space, editor, "EDITOR");
    }

    @Test
    void readsTheTextLayerOfAnEnglishInvoice() {
        var id = upload("invoice-en.pdf").path("id").asString();
        var document = awaitRead(id);

        assertThat(document.path("status").asString()).isEqualTo("READY");
        assertThat(document.path("textSource").asString()).isEqualTo("TEXT_LAYER");
        assertThat(document.path("contentType").asString()).isEqualTo("application/pdf");
        assertThat(document.path("pageCount").asInt()).isEqualTo(1);
        assertThat(document.path("title").asString()).isEqualTo("invoice en");
        // Filed by its own text on the first read: "Invoice INV-2026-0142".
        assertThat(document.path("kind").asString()).isEqualTo("INVOICE");
        assertThat(document.path("content").asString())
                .contains("Harbour Lane Hardware Ltd", "Invoice INV-2026-0142", "Total GBP", "144.00");
        assertThat(document.path("hasThumbnail").asBoolean()).isTrue();
        var layout = document.path("layout");
        var invoiceLine = layout.path("lines")
                .valueStream()
                .filter(l -> l.path("text").asString().contains("INV-2026-0142"))
                .findFirst()
                .orElseThrow();
        assertThat(invoiceLine.path("x").asInt())
                .isBetween(0, layout.path("width").asInt());
        assertThat(invoiceLine.path("y").asInt())
                .isBetween(0, layout.path("height").asInt());
        assertThat(invoiceLine.path("w").asInt()).isPositive();

        var thumbnail = get("/documents/" + id + "/thumbnail");
        assertThat(thumbnail.status()).isEqualTo(200);
        assertThat(thumbnail.contentType()).isEqualTo("image/jpeg");
        assertThat(thumbnail.body()).startsWith(new byte[] {(byte) 0xFF, (byte) 0xD8});
    }

    @Test
    void readsAPolishReceiptPhotoWithOcr() {
        var id = upload("receipt-pl.png").path("id").asString();
        var document = awaitRead(id);
        assertThat(document.path("status").asString()).isEqualTo("READY");
        assertThat(document.path("hasThumbnail").asBoolean()).isTrue();
        assumeThat(ocr).as("tesseract is not installed").isTrue();

        assertThat(document.path("textSource").asString()).isEqualTo("OCR");
        assertThat(document.path("content").asString())
                .contains("PARAGON FISKALNY", "Piła łańcuchowa", "SUMA PLN", "707,99", "Gwarancja: 24 miesiące");
        assertThat(document.path("layout")
                        .path("lines")
                        .valueStream()
                        .map(l -> l.path("text").asString()))
                .anyMatch(line -> line.contains("SUMA PLN"));

        // Without Polish letters, by prefix: how people type in a search box.
        var found = list("?q=pila lancuch");
        assertThat(found.path("total").asLong()).isEqualTo(1);
        assertThat(found.path("items").get(0).path("snippet").asString()).contains("");
    }

    @Test
    void readsAScannedPolishPdfWithOcr() {
        var id = upload("scan-pl.pdf").path("id").asString();
        var document = awaitRead(id);
        assertThat(document.path("status").asString()).isEqualTo("READY");
        assumeThat(ocr).as("tesseract is not installed").isTrue();

        assertThat(document.path("textSource").asString()).isEqualTo("OCR");
        assertThat(document.path("content").asString())
                .contains("KARTA GWARANCYJNA", "KE38-2026-004417", "36 miesięcy");
        assertThat(list("?q=gwarancyjna").path("total").asLong()).isEqualTo(1);
    }

    @Test
    void findsEnglishWordsByStemAndPolishTitlesWithoutAccents() {
        var invoice = upload("invoice-en.pdf").path("id").asString();
        awaitRead(invoice);
        var receipt = upload("receipt-pl.png", "Paragon piła łańcuchowa.png")
                .path("id")
                .asString();
        awaitRead(receipt);

        // "battery" matches "Batteries" in the text through the English stemmer.
        assertThat(ids(list("?q=battery"))).containsExactly(invoice);
        // The title is indexed without accents: "pila" finds "piła".
        assertThat(ids(list("?q=pila"))).containsExactly(receipt);
        assertThat(ids(list("?q=Harb"))).containsExactly(invoice);
        assertThat(list("?q=nothing-like-this").path("total").asLong()).isZero();
        // Query syntax is never passed through: the symbols are dropped, the word is searched for.
        assertThat(list("?q=" + "zzz' | !:*").path("total").asLong()).isZero();
        assertThat(list("").path("total").asLong()).isEqualTo(2);
    }

    @Test
    void keepsAFileOncePerSpace() {
        var first = upload("invoice-en.pdf").path("id").asString();
        var again = send("invoice-en.pdf", "copy.pdf", editor);
        assertThat(again.status()).isEqualTo(409);
        var problem = JSON.readTree(again.body());
        assertThat(problem.path("code").asString()).isEqualTo("document-exists");
        assertThat(problem.path("documentId").asString()).isEqualTo(first);
    }

    @Test
    void refusesFilesThatAreNotDocumentsWhateverTheirName() {
        var response = sendBytes("<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8), "a.pdf");
        assertThat(response.status()).isEqualTo(415);
        assertThat(JSON.readTree(response.body()).path("code").asString()).isEqualTo("unsupported-file-type");
        assertThat(sendBytes(new byte[0], "empty.pdf").status()).isEqualTo(400);
    }

    @Test
    void marksADamagedPdfAsFailedWithAReason() {
        var id = sendJson("%PDF-1.7\nthis is not a pdf at all\n".getBytes(StandardCharsets.UTF_8), "broken.pdf")
                .path("id")
                .asString();
        var document = awaitRead(id);
        assertThat(document.path("status").asString()).isEqualTo("FAILED");
        assertThat(document.path("failure").asString()).isEqualTo("The PDF is damaged.");
    }

    @Test
    void servesTheOriginalToAViewer() throws IOException {
        var id = upload("invoice-en.pdf").path("id").asString();
        var viewer = fixtures.user("Viewer");
        fixtures.member(space, viewer, "VIEWER");

        var file = http.get()
                .uri("/api/spaces/" + space + "/documents/" + id + "/file?download=true")
                .header("Authorization", viewer.bearer())
                .exchange()
                .returnResult(byte[].class);
        assertThat(file.getStatus().value()).isEqualTo(200);
        assertThat(file.getResponseBody()).isEqualTo(fixture("invoice-en.pdf"));
        assertThat(file.getResponseHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(file.getResponseHeaders().getFirst("Content-Disposition"))
                .startsWith("attachment")
                .contains("invoice-en.pdf");
        assertThat(file.getResponseHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @Test
    void editsTitleKindAndTagsAndFiltersByThem() {
        var invoice = upload("invoice-en.pdf").path("id").asString();
        var receipt = upload("receipt-pl.png").path("id").asString();
        var changed = patch(
                invoice, "{\"title\":\"Drill\",\"kind\":\"INVOICE\",\"tags\":[\" Tools \",\"Garage\",\"tools\"]}");
        assertThat(changed.path("title").asString()).isEqualTo("Drill");
        assertThat(changed.path("kind").asString()).isEqualTo("INVOICE");
        assertThat(changed.path("tags").toString()).isEqualTo("[\"tools\",\"garage\"]");
        patch(receipt, "{\"tags\":[\"tools\"]}");

        assertThat(ids(list("?tag=garage"))).containsExactly(invoice);
        assertThat(ids(list("?kind=INVOICE"))).containsExactly(invoice);
        assertThat(ids(list("?q=drill"))).containsExactly(invoice);
        var tags = JSON.readTree(get("/documents/tags").text());
        assertThat(tags.toString()).isEqualTo("[{\"name\":\"tools\",\"count\":2},{\"name\":\"garage\",\"count\":1}]");
    }

    @Test
    void aDocumentIsReachableOnlyThroughItsOwnSpace() {
        var id = upload("invoice-en.pdf").path("id").asString();
        // The editor is also the owner of another space: the document's id there is unknown.
        var other = fixtures.space("Workshop", editor);
        for (var path : new String[] {"", "/file", "/thumbnail"}) {
            var response = http.get()
                    .uri("/api/spaces/" + other + "/documents/" + id + path)
                    .header("Authorization", editor.bearer())
                    .exchange()
                    .returnResult(String.class);
            assertThat(response.getStatus().value()).as(path).isEqualTo(404);
            assertThat(response.getResponseBody()).contains("document-not-found");
        }
        var deleted = http.delete()
                .uri("/api/spaces/" + other + "/documents/" + id)
                .header("Authorization", editor.bearer())
                .exchange()
                .returnResult(String.class);
        assertThat(deleted.getStatus().value()).isEqualTo(404);
        assertThat(list("").path("total").asLong()).isEqualTo(1);
        assertThat(get("/documents?q=harbour", other).text()).contains("\"total\":0");
    }

    @Test
    void deletingADocumentOrItsSpaceRemovesTheFiles() {
        var id = upload("invoice-en.pdf").path("id").asString();
        awaitRead(id);
        var folder = blobs.resolve("spaces/" + space + "/documents/" + id);
        assertThat(folder.resolve("original")).exists();
        assertThat(folder.resolve("thumbnail.jpg")).exists();

        var deleted = http.delete()
                .uri("/api/spaces/" + space + "/documents/" + id)
                .header("Authorization", editor.bearer())
                .exchange()
                .returnResult(String.class);
        assertThat(deleted.getStatus().value()).isEqualTo(204);
        await(() -> !Files.exists(folder), "the document's files are removed");

        var kept = upload("receipt-pl.png").path("id").asString();
        assertThat(blobs.resolve("spaces/" + space + "/documents/" + kept + "/original"))
                .exists();
        var spaceDeleted = http.delete()
                .uri("/api/spaces/" + space)
                .header("Authorization", owner.bearer())
                .exchange()
                .returnResult(String.class);
        assertThat(spaceDeleted.getStatus().value()).isEqualTo(204);
        await(() -> !Files.exists(blobs.resolve("spaces/" + space)), "the space's files are removed");
    }

    // --- helpers -------------------------------------------------------------------------------------------------

    private record Response(int status, String body) {}

    @SuppressWarnings("ArrayRecordComponent")
    private record Bytes(int status, String contentType, byte[] body) {
        String text() {
            return new String(body, StandardCharsets.UTF_8);
        }
    }

    private JsonNode upload(String fixture) {
        return upload(fixture, fixture);
    }

    private JsonNode upload(String fixture, String name) {
        var response = send(fixture, name, editor);
        assertThat(response.status()).as(response.body()).isEqualTo(201);
        return JSON.readTree(response.body());
    }

    private Response send(String fixture, String name, SpaceFixtures.Caller caller) {
        try {
            return sendBytes(fixture(fixture), name, caller);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private Response sendBytes(byte[] content, String name) {
        return sendBytes(content, name, editor);
    }

    private JsonNode sendJson(byte[] content, String name) {
        var response = sendBytes(content, name);
        assertThat(response.status()).as(response.body()).isEqualTo(201);
        return JSON.readTree(response.body());
    }

    private Response sendBytes(byte[] content, String name, SpaceFixtures.Caller caller) {
        var parts = new LinkedMultiValueMap<String, Object>();
        parts.add("file", new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return name;
            }
        });
        var result = http.post()
                .uri("/api/spaces/" + space + "/documents")
                .header("Authorization", caller.bearer())
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts)
                .exchange()
                .returnResult(String.class);
        var body = result.getResponseBody();
        return new Response(result.getStatus().value(), body != null ? body : "");
    }

    private JsonNode patch(String id, String json) {
        var result = http.patch()
                .uri("/api/spaces/" + space + "/documents/" + id)
                .header("Authorization", editor.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .body(json)
                .exchange()
                .returnResult(String.class);
        assertThat(result.getStatus().value()).as(result.getResponseBody()).isEqualTo(200);
        return JSON.readTree(result.getResponseBody());
    }

    private Bytes get(String path) {
        return get(path, space);
    }

    private Bytes get(String path, UUID spaceId) {
        var result = http.get()
                .uri("/api/spaces/" + spaceId + path)
                .header("Authorization", editor.bearer())
                .exchange()
                .returnResult(byte[].class);
        var type = result.getResponseHeaders().getContentType();
        var body = result.getResponseBody();
        return new Bytes(
                result.getStatus().value(), type != null ? type.toString() : "", body != null ? body : new byte[0]);
    }

    private JsonNode list(String query) {
        var response = get("/documents" + query);
        assertThat(response.status()).as(response.text()).isEqualTo(200);
        return JSON.readTree(response.text());
    }

    private static java.util.List<String> ids(JsonNode page) {
        var ids = new java.util.ArrayList<String>();
        page.path("items").forEach(item -> ids.add(item.path("id").asString()));
        return ids;
    }

    /** Waits until the job has read the document (READY or FAILED). */
    private JsonNode awaitRead(String id) {
        var deadline = Instant.now().plus(READING);
        while (true) {
            var document = JSON.readTree(get("/documents/" + id).text());
            if (!document.path("status").asString().equals("PROCESSING")) {
                return document;
            }
            assertThat(Instant.now())
                    .as("document %s is read within %s", id, READING)
                    .isBefore(deadline);
            pause();
        }
    }

    private static void await(java.util.function.BooleanSupplier condition, String what) {
        var deadline = Instant.now().plus(Duration.ofSeconds(30));
        while (!condition.getAsBoolean()) {
            assertThat(Instant.now()).as(what).isBefore(deadline);
            pause();
        }
    }

    private static void pause() {
        try {
            Thread.sleep(250);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static byte[] fixture(String name) throws IOException {
        try (var in = DocumentsIT.class.getResourceAsStream("/fixtures/" + name)) {
            assertThat(in).as(name).isNotNull();
            return in.readAllBytes();
        }
    }

    private static boolean tesseractAnswers() {
        try {
            var process = new ProcessBuilder("tesseract", "--list-langs")
                    .redirectErrorStream(true)
                    .start();
            var output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return process.waitFor(10, TimeUnit.SECONDS)
                    && process.exitValue() == 0
                    && output.lines().anyMatch("pol"::equals)
                    && output.lines().anyMatch("eng"::equals);
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
