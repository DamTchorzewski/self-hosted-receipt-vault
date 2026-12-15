package pl.damreboot.ownledger.documents.internal;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pl.damreboot.ownledger.shared.SpaceId;

/**
 * Lists and full-text search of a space's documents, in SQL because they use PostgreSQL's text search. Every statement
 * starts from {@code space_id = :space}.
 *
 * <p>A query matches words by prefix, without accents ({@code "pila"} finds "piła", {@code "biedr"} finds "Biedronka"),
 * English words also by stem ({@code "batteries"} finds "battery"), and Polish words in any form through their
 * dictionary forms ({@code "piłę"} finds "piły"; {@link Lemmas}).
 */
@Component
class DocumentSearch {

    /** Marks around a matched word in a snippet: private-use characters, which never occur in real text. */
    static final String MATCH_START = "";

    static final String MATCH_END = "";

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");
    private static final int MAX_WORDS = 8;

    private final NamedParameterJdbcTemplate jdbc;

    DocumentSearch(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    record Filter(
            @Nullable String query,
            @Nullable String tag,
            Document.@Nullable Kind kind,
            Document.@Nullable Status status) {}

    record DocumentSummary(
            UUID id,
            String title,
            Document.Kind kind,
            String originalName,
            String contentType,
            long sizeBytes,
            Document.Status status,
            @Nullable Integer pageCount,
            Document.@Nullable TextSource textSource,
            boolean hasThumbnail,
            List<String> tags,
            Instant uploadedAt,
            @Nullable Instant processedAt,
            @Nullable String snippet) {}

    record DocumentPage(List<DocumentSummary> items, long total) {}

    record TagCount(String name, long count) {}

    @Transactional(readOnly = true)
    DocumentPage find(SpaceId space, Filter filter, int page, int size) {
        var params = new MapSqlParameterSource("space", space.value());
        var where = new StringBuilder("d.space_id = :space");
        var prefix = prefixQuery(filter.query());
        var searching = prefix != null;
        if (searching) {
            params.addValue("prefix", prefix).addValue("q", filter.query());
            where.append(" and d.search_vector @@ q.query");
        }
        var tag = filter.tag();
        if (tag != null) {
            params.addValue("tag", tag.strip().toLowerCase(Locale.ROOT));
            where.append(" and :tag = any(d.tags)");
        }
        var kind = filter.kind();
        if (kind != null) {
            params.addValue("kind", kind.name());
            where.append(" and d.kind = :kind");
        }
        var status = filter.status();
        if (status != null) {
            params.addValue("status", status.name());
            where.append(" and d.status = :status");
        }
        var from = searching
                ? " from document d, (select to_tsquery('simple', ownledger_unaccent(:prefix))"
                        + " || websearch_to_tsquery('english', :q) as query) q"
                : " from document d";
        var total = jdbc.queryForObject("select count(*)" + from + " where " + where, params, Long.class);
        params.addValue("limit", size).addValue("offset", (long) page * size);
        var snippet = searching
                ? "ts_headline('ownledger_simple_unaccent', coalesce(d.content, ''), q.query, 'MaxFragments=1, MaxWords=24, MinWords=10,"
                        + " StartSel=\"" + MATCH_START + "\", StopSel=\"" + MATCH_END + "\"')"
                : "null";
        var order = searching
                ? " order by ts_rank(d.search_vector, q.query) desc, d.uploaded_at desc, d.id desc"
                : " order by d.uploaded_at desc, d.id desc";
        var rows = jdbc.query(
                "select d.id, d.title, d.kind, d.original_name, d.content_type, d.size_bytes, d.status, d.page_count,"
                        + " d.text_source, d.has_thumbnail, d.tags, d.uploaded_at, d.processed_at, "
                        + snippet + " as snippet"
                        + from + " where " + where + order + " limit :limit offset :offset",
                params,
                (rs, n) -> row(rs));
        return new DocumentPage(rows, total != null ? total : 0);
    }

    @Transactional(readOnly = true)
    List<TagCount> tags(SpaceId space) {
        return jdbc.query(
                "select tag, count(*) as uses from document d, unnest(d.tags) as tag where d.space_id = :space"
                        + " group by tag order by uses desc, tag",
                new MapSqlParameterSource("space", space.value()),
                (rs, n) -> new TagCount(rs.getString("tag"), rs.getLong("uses")));
    }

    @Transactional(readOnly = true)
    long count(SpaceId space) {
        var count = jdbc.queryForObject(
                "select count(*) from document where space_id = :space",
                new MapSqlParameterSource("space", space.value()),
                Long.class);
        return count != null ? count : 0;
    }

    /**
     * {@code "Piła łańcuch!"} becomes {@code "piła:* & łańcuch:*"}: only letters and digits reach to_tsquery, so the
     * user's text never becomes query syntax. Null when the query has no words.
     */
    static @Nullable String prefixQuery(@Nullable String query) {
        if (query == null) {
            return null;
        }
        var words = new ArrayList<String>();
        var matcher = WORD.matcher(query.toLowerCase(Locale.ROOT));
        while (matcher.find() && words.size() < MAX_WORDS) {
            words.add(matcher.group());
        }
        return words.isEmpty()
                ? null
                : words.stream().map(DocumentSearch::anyForm).collect(Collectors.joining(" & "));
    }

    /**
     * A word by prefix, or any of its Polish dictionary forms: documents index the forms of their words, so "piłę"
     * finds "piły" through "piła". Forms are letters only, so they are safe inside the query.
     */
    private static String anyForm(String word) {
        if (word.length() < Lemmas.MIN_LETTERS) {
            return word + ":*";
        }
        var forms = Lemmas.forWord(word).stream()
                .filter(lemma -> !lemma.equals(word) && WORD.matcher(lemma).matches())
                .toList();
        if (forms.isEmpty()) {
            return word + ":*";
        }
        return "(" + word + ":* | " + String.join(" | ", forms) + ")";
    }

    private static DocumentSummary row(ResultSet rs) throws SQLException {
        var textSource = rs.getString("text_source");
        var pages = rs.getObject("page_count", Integer.class);
        var processed = rs.getTimestamp("processed_at");
        return new DocumentSummary(
                rs.getObject("id", UUID.class),
                rs.getString("title"),
                Document.Kind.valueOf(rs.getString("kind")),
                rs.getString("original_name"),
                rs.getString("content_type"),
                rs.getLong("size_bytes"),
                Document.Status.valueOf(rs.getString("status")),
                pages,
                textSource != null ? Document.TextSource.valueOf(textSource) : null,
                rs.getBoolean("has_thumbnail"),
                tags(rs.getArray("tags")),
                rs.getTimestamp("uploaded_at").toInstant(),
                processed != null ? processed.toInstant() : null,
                rs.getString("snippet"));
    }

    private static List<String> tags(@Nullable Array array) throws SQLException {
        if (array == null) {
            return List.of();
        }
        var values = (String[]) array.getArray();
        return List.of(values);
    }
}
