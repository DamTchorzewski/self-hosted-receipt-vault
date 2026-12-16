package pl.damreboot.ownledger.warranties.api;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.shared.SpaceId;

/** The warranties and other dates of a space's items, for a claim or a sale (the exports module). */
public interface ItemCoverages {

    /** The coverages of the items among {@code itemIds} in a space, by item and end date. */
    List<ItemCoverage> ofItems(SpaceId spaceId, Collection<UUID> itemIds);

    record ItemCoverage(
            UUID itemId,
            CoverageKind kind,
            String title,
            LocalDate startsOn,
            LocalDate endsOn,
            @Nullable String provider,
            @Nullable String notes,
            @Nullable UUID documentId) {}
}
