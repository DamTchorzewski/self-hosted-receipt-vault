package pl.damreboot.ownledger.items.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.shared.SpaceId;

/** Everything about a space's items that a claim or a sale needs, for the exports module. */
public interface ItemRecords {

    /** The items of a space among {@code itemIds}, in that order; missing ones are left out. */
    List<ItemRecord> records(SpaceId spaceId, Collection<UUID> itemIds);

    /**
     * An item with its purchase, what it has cost and is worth today, and its expenses (newest first).
     *
     * @param category the kind of item, as the API names it (e.g. {@code ELECTRONICS})
     */
    record ItemRecord(
            UUID id,
            String name,
            String category,
            LocalDate purchasedOn,
            BigDecimal price,
            String currency,
            @Nullable UUID documentId,
            @Nullable String serialNumber,
            @Nullable String notes,
            BigDecimal paid,
            BigDecimal value,
            BigDecimal perYear,
            @Nullable LocalDate disposedOn,
            @Nullable BigDecimal salePrice,
            List<Spent> expenses) {}

    /** One expense: when, what kind ({@code SERVICE}, {@code UPGRADE}…), how much, and its document. */
    record Spent(
            LocalDate spentOn,
            String category,
            BigDecimal amount,
            String description,
            @Nullable UUID documentId) {}
}
