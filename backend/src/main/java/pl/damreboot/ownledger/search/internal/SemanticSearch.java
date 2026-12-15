package pl.damreboot.ownledger.search.internal;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.damreboot.ownledger.documents.api.DocumentContents;
import pl.damreboot.ownledger.shared.SpaceId;

/**
 * A search by meaning in one space: the time words become a date range, the rest is embedded and compared with the
 * documents' embeddings by cosine distance. A query of time words only ("last spring") lists the documents of that
 * range, newest first.
 */
@Service
class SemanticSearch {

    static final int LIMIT = 20;
    /** Below this cosine similarity a document is not about the query at all. */
    static final double MIN_SCORE = 0.25;

    private final JdbcClient jdbc;
    private final Embedder embedder;
    private final DocumentContents documents;
    private final Clock clock;

    SemanticSearch(JdbcClient jdbc, Embedder embedder, DocumentContents documents, Clock clock) {
        this.jdbc = jdbc;
        this.embedder = embedder;
        this.documents = documents;
        this.clock = clock;
    }

    /**
     * @param available whether a model is set up; without one there are no results
     * @param when the range the query's time words named, as a person would say it
     * @param waiting documents of the space not embedded yet, so not found by meaning
     */
    record Results(boolean available, @Nullable When when, List<Hit> results, long waiting) {}

    record When(LocalDate from, LocalDate to, String label) {}

    /** A document found: its title, the start of its text, the day it is dated and how close it is (0 to 1). */
    record Hit(
            UUID id,
            String title,
            @Nullable String snippet,
            @Nullable LocalDate datedOn,
            double score) {}

    @Transactional(readOnly = true)
    Results search(SpaceId space, String query) {
        if (!embedder.enabled()) {
            return new Results(false, null, List.of(), 0);
        }
        var parsed = TimePhrases.parse(query, LocalDate.now(clock));
        var range = parsed.range();
        var when = range == null ? null : new When(range.from(), range.to(), range.label());
        var waiting = waiting(space);
        List<Row> rows;
        if (parsed.rest().isBlank()) {
            if (range == null) {
                return new Results(true, null, List.of(), waiting);
            }
            rows = jdbc.sql("""
                            SELECT document_id, dated_on, 1.0 AS score FROM document_embedding
                            WHERE space_id = :space AND dated_on BETWEEN :from AND :to
                            ORDER BY dated_on DESC, document_id LIMIT :limit""")
                    .param("space", space.value())
                    .param("from", range.from())
                    .param("to", range.to())
                    .param("limit", LIMIT)
                    .query(SemanticSearch::row)
                    .list();
        } else {
            var vector = Vectors.literal(embedder.embed(Prompts.query(embedder.model(), parsed.rest())));
            var sql = new StringBuilder("""
                    SELECT document_id, dated_on, 1 - (embedding <=> CAST(:vector AS vector)) AS score
                    FROM document_embedding
                    WHERE space_id = :space AND model = :model AND embedding IS NOT NULL""");
            if (range != null) {
                sql.append(" AND dated_on BETWEEN :from AND :to");
            }
            sql.append(" ORDER BY embedding <=> CAST(:vector AS vector), document_id LIMIT :limit");
            var statement = jdbc.sql(sql.toString())
                    .param("vector", vector)
                    .param("space", space.value())
                    .param("model", embedder.model())
                    .param("limit", LIMIT);
            if (range != null) {
                statement = statement.param("from", range.from()).param("to", range.to());
            }
            rows = statement.query(SemanticSearch::row).list().stream()
                    .filter(r -> r.score() >= MIN_SCORE)
                    .toList();
        }
        var hits = rows.stream()
                .flatMap(r -> documents.text(space, r.documentId()).stream()
                        .map(t -> new Hit(
                                r.documentId(), t.title(), snippet(t.content()), r.datedOn(), round(r.score()))))
                .toList();
        return new Results(true, when, hits, waiting);
    }

    private long waiting(SpaceId space) {
        return jdbc.sql("SELECT count(*) FROM document_embedding WHERE space_id = :space AND (stale OR model IS"
                        + " DISTINCT FROM :model)")
                .param("space", space.value())
                .param("model", embedder.model())
                .query(Long.class)
                .single();
    }

    static @Nullable String snippet(@Nullable String content) {
        if (content == null || content.isBlank()) {
            return null;
        }
        var flat = content.replaceAll("\\s+", " ").strip();
        return flat.length() > 180 ? flat.substring(0, 179).strip() + "…" : flat;
    }

    private static double round(double score) {
        return Math.round(Math.max(0, Math.min(1, score)) * 1000) / 1000.0;
    }

    private static Row row(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
        return new Row(
                rs.getObject("document_id", UUID.class),
                rs.getObject("dated_on", LocalDate.class),
                rs.getDouble("score"));
    }

    private record Row(UUID documentId, @Nullable LocalDate datedOn, double score) {}
}
