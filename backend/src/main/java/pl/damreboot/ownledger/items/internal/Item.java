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

/** A thing a space owns, with its purchase and how it loses value. */
@Entity
@Table(name = "item")
class Item {

    /** How the value falls; the numbers it needs are on the item. */
    enum Method {
        NONE,
        STRAIGHT_LINE,
        DECLINING_BALANCE
    }

    /** Everything a member sets on an item, already checked. */
    record Details(
            String name,
            ItemCategory category,
            LocalDate purchasedOn,
            BigDecimal price,
            String currency,
            @Nullable UUID documentId,
            @Nullable String serialNumber,
            @Nullable String notes,
            Method depreciation,
            @Nullable Integer lifeMonths,
            @Nullable BigDecimal ratePercent,
            BigDecimal residual,
            @Nullable LocalDate disposedOn,
            @Nullable BigDecimal salePrice) {}

    @Id
    private UUID id;

    @Column(name = "space_id")
    private SpaceId spaceId;

    private String name;

    @Enumerated(EnumType.STRING)
    private ItemCategory category;

    @Column(name = "purchased_on")
    private LocalDate purchasedOn;

    private BigDecimal price;
    private String currency;

    @Column(name = "document_id")
    private @Nullable UUID documentId;

    @Column(name = "serial_number")
    private @Nullable String serialNumber;

    private @Nullable String notes;

    @Enumerated(EnumType.STRING)
    private Method depreciation;

    @Column(name = "life_months")
    private @Nullable Integer lifeMonths;

    @Column(name = "rate_percent")
    private @Nullable BigDecimal ratePercent;

    private BigDecimal residual;

    @Column(name = "disposed_on")
    private @Nullable LocalDate disposedOn;

    @Column(name = "sale_price")
    private @Nullable BigDecimal salePrice;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @SuppressWarnings("NullAway.Init")
    protected Item() {}

    Item(SpaceId spaceId, Details details, Instant now) {
        this.id = Ids.newId();
        this.spaceId = spaceId;
        this.createdAt = now;
        change(details, now);
    }

    final void change(Details details, Instant now) {
        this.name = details.name();
        this.category = details.category();
        this.purchasedOn = details.purchasedOn();
        this.price = details.price();
        this.currency = details.currency();
        this.documentId = details.documentId();
        this.serialNumber = details.serialNumber();
        this.notes = details.notes();
        this.depreciation = details.depreciation();
        this.lifeMonths = details.lifeMonths();
        this.ratePercent = details.ratePercent();
        this.residual = details.residual();
        this.disposedOn = details.disposedOn();
        this.salePrice = details.salePrice();
        this.updatedAt = now;
    }

    Details details() {
        return new Details(
                name,
                category,
                purchasedOn,
                price,
                currency,
                documentId,
                serialNumber,
                notes,
                depreciation,
                lifeMonths,
                ratePercent,
                residual,
                disposedOn,
                salePrice);
    }

    Depreciation depreciationMethod() {
        return switch (depreciation) {
            case NONE -> new Depreciation.None();
            case STRAIGHT_LINE -> new Depreciation.StraightLine(lifeMonths == null ? 1 : lifeMonths, residual);
            case DECLINING_BALANCE ->
                new Depreciation.DecliningBalance(ratePercent == null ? BigDecimal.ZERO : ratePercent, residual);
        };
    }

    Ownership.Owned owned() {
        return new Ownership.Owned(price, purchasedOn, depreciationMethod(), disposedOn, salePrice);
    }

    UUID id() {
        return id;
    }

    String name() {
        return name;
    }

    ItemCategory category() {
        return category;
    }

    String currency() {
        return currency;
    }

    @Nullable UUID documentId() {
        return documentId;
    }

    @Nullable LocalDate disposedOn() {
        return disposedOn;
    }

    Instant updatedAt() {
        return updatedAt;
    }
}
