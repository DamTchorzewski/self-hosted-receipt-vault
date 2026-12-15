package pl.damreboot.ownledger.warranties.internal;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.warranties.api.CoverageCalendar;
import pl.damreboot.ownledger.warranties.api.CoverageKind;

/**
 * Reads across spaces for the reminder job, so it is plain SQL rather than a repository (repositories are space-scoped
 * by the ArchUnit rule); every row carries its space, and the job sends it only to that space.
 */
@Component
class CoverageCalendarAdapter implements CoverageCalendar {

    private final JdbcClient jdbc;

    CoverageCalendarAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Due> endingBetween(LocalDate from, LocalDate to) {
        return jdbc.sql("""
                        SELECT c.space_id, c.id, c.kind, c.title, i.name AS item_name, c.ends_on
                        FROM coverage c LEFT JOIN item i ON i.id = c.item_id AND i.space_id = c.space_id
                        WHERE c.ends_on BETWEEN :from AND :to
                        ORDER BY c.ends_on, c.id""")
                .param("from", from)
                .param("to", to)
                .query((rs, n) -> new Due(
                        new SpaceId(rs.getObject("space_id", java.util.UUID.class)),
                        rs.getObject("id", java.util.UUID.class),
                        CoverageKind.valueOf(rs.getString("kind")),
                        rs.getString("title"),
                        rs.getString("item_name"),
                        rs.getObject("ends_on", LocalDate.class)))
                .list();
    }
}
