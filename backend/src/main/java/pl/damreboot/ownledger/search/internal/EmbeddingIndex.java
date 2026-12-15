package pl.damreboot.ownledger.search.internal;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import pl.damreboot.ownledger.documents.api.DocumentContents;
import pl.damreboot.ownledger.documents.api.DocumentRead;
import pl.damreboot.ownledger.extraction.api.ExtractionConfirmed;
import pl.damreboot.ownledger.shared.SpaceId;

/**
 * Keeps one embedding per document. A document read or confirmed is marked as waiting; the job embeds what waits, a few
 * at a time, and tries a failed one again on later runs (five attempts). A change of model marks every document as
 * waiting again. The table is read across spaces here on purpose (plain SQL, not a repository): each row carries its
 * space and a search reads only its own.
 */
@Component
class EmbeddingIndex {

    static final int ATTEMPTS = 5;
    private static final Logger LOG = LoggerFactory.getLogger(EmbeddingIndex.class);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final JdbcClient jdbc;
    private final Embedder embedder;
    private final DocumentContents documents;
    private final SearchProperties properties;
    private final Clock clock;

    EmbeddingIndex(
            JdbcClient jdbc, Embedder embedder, DocumentContents documents, SearchProperties properties, Clock clock) {
        this.jdbc = jdbc;
        this.embedder = embedder;
        this.documents = documents;
        this.properties = properties;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(DocumentRead read) {
        jdbc.sql("""
                        INSERT INTO document_embedding (document_id, space_id, stale, attempts, updated_at)
                        VALUES (:document, :space, true, 0, :now)
                        ON CONFLICT (document_id) DO UPDATE SET stale = true, attempts = 0, error = NULL,
                            updated_at = :now""")
                .param("document", read.documentId())
                .param("space", read.spaceId().value())
                .param("now", java.sql.Timestamp.from(clock.instant()))
                .update();
    }

    @ApplicationModuleListener
    void on(ExtractionConfirmed confirmed) {
        var details = confirmed.details();
        jdbc.sql("""
                        INSERT INTO document_embedding (document_id, space_id, details, bought_on, dated_on, stale,
                            attempts, updated_at)
                        VALUES (:document, :space, :details, :bought, :bought, true, 0, :now)
                        ON CONFLICT (document_id) DO UPDATE SET details = :details, bought_on = :bought,
                            dated_on = coalesce(:bought, document_embedding.dated_on), stale = true, attempts = 0,
                            error = NULL, updated_at = :now""")
                .param("document", confirmed.documentId())
                .param("space", confirmed.spaceId().value())
                .param("details", describe(details))
                .param("bought", details.date())
                .param("now", java.sql.Timestamp.from(clock.instant()))
                .update();
    }

    /** One run of the job; returns how many documents were embedded. */
    int embedWaiting() {
        if (!embedder.enabled()) {
            return 0;
        }
        jdbc.sql("UPDATE document_embedding SET stale = true, attempts = 0 WHERE NOT stale AND model IS DISTINCT FROM"
                        + " :model")
                .param("model", embedder.model())
                .update();
        var waiting = jdbc.sql("""
                        SELECT document_id, space_id, details, bought_on FROM document_embedding
                        WHERE stale AND attempts < :attempts ORDER BY updated_at, document_id LIMIT :batch""")
                .param("attempts", ATTEMPTS)
                .param("batch", properties.batch())
                .query((rs, n) -> new Waiting(
                        rs.getObject("document_id", UUID.class),
                        new SpaceId(rs.getObject("space_id", UUID.class)),
                        rs.getString("details"),
                        rs.getObject("bought_on", LocalDate.class)))
                .list();
        var done = 0;
        for (var row : waiting) {
            if (embed(row)) {
                done++;
            }
        }
        return done;
    }

    private boolean embed(Waiting row) {
        var text = documents.text(row.spaceId(), row.documentId());
        if (text.isEmpty()) {
            jdbc.sql("DELETE FROM document_embedding WHERE document_id = :id")
                    .param("id", row.documentId())
                    .update();
            return false;
        }
        var document = text.get();
        var uploaded = LocalDate.ofInstant(document.uploadedAt(), ZoneOffset.UTC);
        try {
            var input = Prompts.document(
                    embedder.model(), document.title(), body(row, document.content()), properties.maxText());
            var vector = embedder.embed(input);
            jdbc.sql("""
                            UPDATE document_embedding SET model = :model, embedding = CAST(:vector AS vector),
                                dated_on = coalesce(bought_on, :uploaded), stale = false, attempts = 0, error = NULL,
                                updated_at = :now
                            WHERE document_id = :id""")
                    .param("model", embedder.model())
                    .param("vector", Vectors.literal(vector))
                    .param("uploaded", uploaded)
                    .param("now", java.sql.Timestamp.from(clock.instant()))
                    .param("id", row.documentId())
                    .update();
            return true;
        } catch (RuntimeException e) {
            LOG.warn("Embedding of document {} failed: {}", row.documentId(), e.getMessage());
            var reason = String.valueOf(e.getMessage());
            jdbc.sql("""
                            UPDATE document_embedding SET attempts = attempts + 1, error = :error,
                                dated_on = coalesce(dated_on, :uploaded), updated_at = :now
                            WHERE document_id = :id""")
                    .param("error", reason.length() > 500 ? reason.substring(0, 500) : reason)
                    .param("uploaded", uploaded)
                    .param("now", java.sql.Timestamp.from(clock.instant()))
                    .param("id", row.documentId())
                    .update();
            return false;
        }
    }

    /** What is embedded besides the title: the confirmed details, then the text. */
    static String body(Waiting row, @Nullable String content) {
        var out = new StringBuilder();
        if (row.details() != null) {
            out.append(row.details()).append('\n');
        }
        if (row.boughtOn() != null) {
            out.append("Bought in ").append(MONTH.format(row.boughtOn())).append(".\n");
        }
        if (content != null) {
            out.append(content.replaceAll("\\s+", " ").strip());
        }
        return out.toString();
    }

    /** The confirmed details as a line of words: "Shop: Leroy Merlin. Product: Wiertarka Udar 18V." */
    static @Nullable String describe(ExtractionConfirmed.Details details) {
        var out = new StringBuilder();
        if (details.vendor() != null) {
            out.append("Shop: ").append(details.vendor()).append(". ");
        }
        if (details.product() != null) {
            out.append("Product: ").append(details.product()).append(". ");
        }
        var lines = details.lines().stream()
                .map(ExtractionConfirmed.Line::name)
                .limit(20)
                .toList();
        if (!lines.isEmpty()) {
            out.append("Lines: ").append(String.join(", ", lines)).append('.');
        }
        var text = out.toString().strip();
        if (text.isEmpty()) {
            return null;
        }
        return text.length() > 2000 ? text.substring(0, 2000) : text;
    }

    record Waiting(
            UUID documentId,
            SpaceId spaceId,
            @Nullable String details,
            @Nullable LocalDate boughtOn) {}
}
