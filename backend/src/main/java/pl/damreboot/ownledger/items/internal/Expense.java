package pl.damreboot.ownledger.items.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.shared.Ids;
import pl.damreboot.ownledger.shared.SpaceId;

/** Money spent on an item after its purchase, in the item's currency. */
@Entity
@Table(name = "item_expense")
class Expense {

    /** What a member sets on an expense, already checked. */
    record Details(
            LocalDate spentOn,
            ExpenseCategory category,
            BigDecimal amount,
            String description,
            @Nullable UUID documentId) {}

    @Id
    private UUID id;

    @Column(name = "item_id")
    private UUID itemId;

    @Column(name = "space_id")
    private SpaceId spaceId;

    @Column(name = "spent_on")
    private LocalDate spentOn;

    @Enumerated(EnumType.STRING)
    private ExpenseCategory category;

    private BigDecimal amount;
    private String description;

    @Column(name = "document_id")
    private @Nullable UUID documentId;

    @Column(name = "created_at")
    private Instant createdAt;

    @SuppressWarnings("NullAway.Init")
    protected Expense() {}

    Expense(SpaceId spaceId, UUID itemId, Details details, Instant now) {
        this.id = Ids.newId();
        this.spaceId = spaceId;
        this.itemId = itemId;
        this.createdAt = now;
        change(details);
    }

    final void change(Details details) {
        this.spentOn = details.spentOn();
        this.category = details.category();
        this.amount = details.amount();
        this.description = details.description();
        this.documentId = details.documentId();
    }

    Ownership.Cost cost() {
        return new Ownership.Cost(spentOn, category, amount);
    }

    UUID id() {
        return id;
    }

    UUID itemId() {
        return itemId;
    }

    LocalDate spentOn() {
        return spentOn;
    }

    ExpenseCategory category() {
        return category;
    }

    BigDecimal amount() {
        return amount;
    }

    String description() {
        return description;
    }

    @Nullable UUID documentId() {
        return documentId;
    }
}
