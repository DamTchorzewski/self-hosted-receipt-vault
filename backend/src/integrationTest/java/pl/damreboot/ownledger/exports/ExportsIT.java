package pl.damreboot.ownledger.exports;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipInputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * Claim and sale exports through the API: the ZIP holds the summary and each linked document once, byte for byte; a
 * viewer may export, a stranger gets 404, and an item of another space is not exported.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
class ExportsIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    RestTestClient http;

    @Autowired
    JdbcTemplate jdbc;

    private SpaceFixtures fixtures;
    private SpaceFixtures.Caller editor;
    private UUID space;

    @BeforeEach
    void freshSpace() {
        fixtures = new SpaceFixtures(jdbc);
        editor = fixtures.user("Editor");
        space = fixtures.space("Home", editor);
    }

    @Test
    void aClaimZipHoldsTheSummaryAndEveryDocumentOnce() throws IOException {
        var receipt = pdf("faktura-łódź");
        var receiptId = upload("faktura-łódź", receipt);
        var item = json(send(HttpMethod.POST, "/items", """
                {"name": "Wiertarka Udar 18V", "category": "TOOL", "purchasedOn": "2026-02-01", "price": 499,
                 "documentId": "%s", "serialNumber": "WU-18-777", "depreciation": "NONE", "residual": 0}""".formatted(receiptId)))
                .path("id")
                .asString();
        send(HttpMethod.POST, "/items/" + item + "/expenses", """
                {"spentOn": "2026-06-01", "category": "SERVICE", "amount": 80, "description": "Szczotki",
                 "documentId": "%s"}""".formatted(receiptId));
        send(HttpMethod.POST, "/coverages", """
                {"kind": "WARRANTY", "title": "Gwarancja producenta", "itemId": "%s", "startsOn": "2026-02-01",
                 "endsOn": "2028-02-01", "provider": "Udar"}""".formatted(item));

        var zip = download("/exports/items.zip?item=" + item + "&purpose=CLAIM", editor);
        assertThat(zip.status()).isEqualTo(200);
        assertThat(zip.disposition()).contains("warranty-claim-wiertarka-udar-18v-");
        var entries = unzip(zip.body());
        assertThat(entries.keySet()).containsExactly("summary.pdf", "documents/01-faktura-lodz.pdf");
        assertThat(entries.get("documents/01-faktura-lodz.pdf")).isEqualTo(receipt);
        var summary = text(entries.get("summary.pdf"));
        assertThat(summary)
                .contains("Warranty claim", "Wiertarka Udar 18V", "WU-18-777", "Gwarancja producenta", "by Udar")
                .contains("documents/01-faktura-lodz.pdf");

        var pdfOnly = download("/exports/items.pdf?item=" + item + "&purpose=SALE", editor);
        assertThat(text(pdfOnly.body())).contains("Item history for a sale", "Value today", "Szczotki");
    }

    @Test
    void aViewerExportsAndOthersDoNot() {
        var item = json(send(HttpMethod.POST, "/items", """
                {"name": "Rower", "category": "VEHICLE", "purchasedOn": "2025-05-01", "price": 2500,
                 "depreciation": "NONE", "residual": 0}""")).path("id").asString();
        var viewer = fixtures.user("Viewer");
        fixtures.member(space, viewer, "VIEWER");
        assertThat(download("/exports/items.zip?item=" + item, viewer).status()).isEqualTo(200);

        var stranger = fixtures.user("Stranger");
        assertThat(download("/exports/items.zip?item=" + item, stranger).status())
                .isEqualTo(404);

        var elsewhere = fixtures.space("Elsewhere", stranger);
        var otherItem = call(HttpMethod.POST, elsewhere, "/items", stranger, """
                {"name": "Obcy", "category": "OTHER", "purchasedOn": "2025-05-01", "price": 1,
                 "depreciation": "NONE", "residual": 0}""");
        var otherId = JSON.readTree(otherItem.body).path("id").asString();
        var mixed = download("/exports/items.zip?item=" + item + "&item=" + otherId, editor);
        assertThat(mixed.status()).isEqualTo(404);
        assertThat(download("/exports/items.zip?item=" + UUID.randomUUID(), editor)
                        .status())
                .isEqualTo(404);
    }

    // --- helpers ---

    private record Raw(int status, String body) {}

    @SuppressWarnings("ArrayRecordComponent") // a test helper, never compared
    private record Download(int status, byte[] body, String disposition) {}

    private Raw send(HttpMethod method, String path, String json) {
        var raw = call(method, space, path, editor, json);
        assertThat(raw.status()).as(raw.body()).isBetween(200, 299);
        return raw;
    }

    private static tools.jackson.databind.JsonNode json(Raw raw) {
        return JSON.readTree(raw.body());
    }

    private Raw call(HttpMethod method, UUID inSpace, String path, SpaceFixtures.Caller caller, @Nullable String json) {
        var request = http.method(method).uri("/api/spaces/" + inSpace + path).header("Authorization", caller.bearer());
        var ready = json == null
                ? request
                : request.contentType(MediaType.APPLICATION_JSON).body(json);
        var result = ready.exchange().returnResult(String.class);
        var body = result.getResponseBody();
        return new Raw(result.getStatus().value(), body != null ? body : "");
    }

    private Download download(String path, SpaceFixtures.Caller caller) {
        var result = http.get()
                .uri("/api/spaces/" + space + path)
                .header("Authorization", caller.bearer())
                .exchange()
                .returnResult(byte[].class);
        var body = result.getResponseBody();
        var disposition = result.getResponseHeaders().getFirst("Content-Disposition");
        return new Download(
                result.getStatus().value(), body != null ? body : new byte[0], disposition != null ? disposition : "");
    }

    private static Map<String, byte[]> unzip(byte[] zip) throws IOException {
        var entries = new LinkedHashMap<String, byte[]>();
        try (var in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (var entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                entries.put(entry.getName(), in.readAllBytes());
            }
        }
        return entries;
    }

    private static String text(byte @Nullable [] pdf) throws IOException {
        try (var document = Loader.loadPDF(java.util.Objects.requireNonNull(pdf))) {
            return new PDFTextStripper().getText(document);
        }
    }

    private static byte[] pdf(String subject) {
        try (var document = new PDDocument();
                var out = new ByteArrayOutputStream()) {
            document.addPage(new PDPage());
            document.getDocumentInformation().setSubject(subject);
            document.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private UUID upload(String name, byte[] content) {
        var parts = new LinkedMultiValueMap<String, Object>();
        parts.add("file", new ByteArrayResource(content) {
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
}
