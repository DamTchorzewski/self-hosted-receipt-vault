package pl.damreboot.ownledger.documents.internal;

import java.sql.Array;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Gives documents read before lemmas were kept (V10) their Polish dictionary forms, once, at start-up, in batches. It
 * runs across spaces on purpose: it only fills a search column from each document's own words.
 */
@Component
class LemmaBackfill {

    private static final Logger LOG = LoggerFactory.getLogger(LemmaBackfill.class);
    private static final int BATCH = 100;

    private final NamedParameterJdbcTemplate jdbc;

    LemmaBackfill(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Words(
            UUID id,
            String title,
            List<String> tags,
            @Nullable String content) {}

    @EventListener(ApplicationReadyEvent.class)
    void run() {
        var done = 0;
        while (true) {
            var batch = jdbc.query(
                    "select id, title, tags, content from document where not lemmatized order by id limit :limit",
                    new MapSqlParameterSource("limit", BATCH),
                    (rs, n) -> new Words(
                            rs.getObject("id", UUID.class),
                            rs.getString("title"),
                            tags(rs.getArray("tags")),
                            rs.getString("content")));
            if (batch.isEmpty()) {
                break;
            }
            for (var words : batch) {
                jdbc.update(
                        "update document set lemmas = :lemmas, lemmatized = true where id = :id",
                        new MapSqlParameterSource("id", words.id())
                                .addValue(
                                        "lemmas",
                                        Lemmas.of(words.title(), String.join(" ", words.tags()), words.content())));
            }
            done += batch.size();
        }
        if (done > 0) {
            LOG.info("Kept the Polish dictionary forms of {} documents for search", done);
        }
    }

    private static List<String> tags(@Nullable Array array) throws java.sql.SQLException {
        if (array == null) {
            return List.of();
        }
        var values = (Object[]) array.getArray();
        return java.util.Arrays.stream(values).map(String::valueOf).toList();
    }
}
