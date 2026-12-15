package pl.damreboot.ownledger.documents.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pl.damreboot.ownledger.TestcontainersConfiguration;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.spaces.SpaceFixtures;

/** Polish words in any form, through the lemmas kept with each document, and the start-up pass for old documents. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class LemmaSearchIT {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    DocumentSearch search;

    @Autowired
    LemmaBackfill backfill;

    @Test
    void findsAnyFormOfAPolishWordAndFillsOldDocumentsAtStartUp() {
        var fixtures = new SpaceFixtures(jdbc);
        var space = fixtures.space("Home", fixtures.user("Owner"));
        var saw = insert(space, "Faktura za dwie piły", "Gwarancja obejmuje łańcuchy tnące przez 24 miesiące.");
        var other = insert(space, "Rachunek za prąd", "Energia elektryczna, okres rozliczeniowy.");

        // Rows written straight to the table are like documents from before V10: no lemmas yet.
        assertThat(ids(space, "piłę")).isEmpty();

        backfill.run();

        assertThat(jdbc.queryForObject("select lemmatized from document where id = ?", Boolean.class, saw))
                .isTrue();
        // "piłę" and "piły" share the dictionary form "piła"; "łańcuchem" and "łańcuchy" share "łańcuch".
        assertThat(ids(space, "piłę")).containsExactly(saw);
        assertThat(ids(space, "łańcuchem")).containsExactly(saw);
        assertThat(ids(space, "gwarancji")).containsExactly(saw);
        assertThat(ids(space, "energii")).containsExactly(other);
        // Prefixes still work as before.
        assertThat(ids(space, "rachun")).containsExactly(other);
        assertThat(ids(space, "piłę rachunek")).isEmpty();
    }

    private List<UUID> ids(UUID space, String query) {
        return search
                .find(new SpaceId(space), new DocumentSearch.Filter(query, null, null, null), 0, 10)
                .items()
                .stream()
                .map(DocumentSearch.DocumentSummary::id)
                .toList();
    }

    private UUID insert(UUID space, String title, String content) {
        var id = UUID.randomUUID();
        var hex = (id.toString().replace("-", "") + id.toString().replace("-", ""));
        jdbc.update(
                "insert into document (id, space_id, title, kind, original_name, content_type, size_bytes, sha256,"
                        + " status, text_source, content, uploaded_at)"
                        + " values (?, ?, ?, 'OTHER', 'a.pdf', 'application/pdf', 10, ?, 'READY', 'TEXT_LAYER', ?, ?)",
                id,
                space,
                title,
                hex,
                content,
                Timestamp.from(Instant.parse("2026-12-01T10:00:00Z")));
        return id;
    }
}
