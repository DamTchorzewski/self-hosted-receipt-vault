package pl.damreboot.ownledger.warranties.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.shared.SpaceId;

/**
 * The coverages of every space ending within a range of days, for the reminder job of the notifications module. It
 * reads across spaces on purpose: the job then sends each one only to the members of its own space.
 */
public interface CoverageCalendar {

    /** Coverages ending on a day from {@code from} to {@code to}, both included. */
    List<Due> endingBetween(LocalDate from, LocalDate to);

    /** A coverage that ends: what, of which item, when. */
    record Due(
            SpaceId spaceId,
            UUID coverageId,
            CoverageKind kind,
            String title,
            @Nullable String itemName,
            LocalDate endsOn) {}
}
