package pl.damreboot.ownledger.warranties.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.shared.Ids;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.warranties.api.CoverageKind;

/** A period something is covered for, or a date something is due, with what it belongs to. */
@Entity
@Table(name = "coverage")
class Coverage {

    /** Who made it: a member, or the warranty period of a confirmed receipt. */
    enum Source {
        MANUAL,
        RECEIPT
    }

    /** Everything a member sets on a coverage, already checked. */
    record Details(
            CoverageKind kind,
            String title,
            @Nullable UUID itemId,
            @Nullable UUID documentId,
            LocalDate startsOn,
            LocalDate endsOn,
            @Nullable Integer repeatMonths,
            @Nullable String provider,
            @Nullable String notes) {}

    @Id
    private UUID id;

    @Column(name = "space_id")
    private SpaceId spaceId;

    @Enumerated(EnumType.STRING)
    private CoverageKind kind;

    private String title;

    @Column(name = "item_id")
    private @Nullable UUID itemId;

    @Column(name = "document_id")
    private @Nullable UUID documentId;

    @Column(name = "starts_on")
    private LocalDate startsOn;

    @Column(name = "ends_on")
    private LocalDate endsOn;

    @Column(name = "repeat_months")
    private @Nullable Integer repeatMonths;

    private @Nullable String provider;
    private @Nullable String notes;

    @Enumerated(EnumType.STRING)
    private Source source;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @SuppressWarnings("NullAway.Init")
    protected Coverage() {}

    Coverage(SpaceId spaceId, Details details, Source source, Instant now) {
        this.id = Ids.newId();
        this.spaceId = spaceId;
        this.source = source;
        this.createdAt = now;
        change(details, now);
    }

    final void change(Details details, Instant now) {
        this.kind = details.kind();
        this.title = details.title();
        this.itemId = details.itemId();
        this.documentId = details.documentId();
        this.startsOn = details.startsOn();
        this.endsOn = details.endsOn();
        this.repeatMonths = details.repeatMonths();
        this.provider = details.provider();
        this.notes = details.notes();
        this.updatedAt = now;
    }

    /** A member changed it: it is theirs now, and a new confirmation of its receipt leaves it alone. */
    void takeOver() {
        this.source = Source.MANUAL;
    }

    /**
     * The inspection or service was done: the next period starts where this one ended (or today, if it was done late)
     * and lasts as long as it repeats.
     */
    void done(LocalDate today, Instant now) {
        if (repeatMonths == null) {
            return;
        }
        var from = endsOn.isAfter(today) ? endsOn : today;
        this.startsOn = from;
        this.endsOn = from.plusMonths(repeatMonths);
        this.updatedAt = now;
    }

    Details details() {
        return new Details(kind, title, itemId, documentId, startsOn, endsOn, repeatMonths, provider, notes);
    }

    UUID id() {
        return id;
    }

    SpaceId spaceId() {
        return spaceId;
    }

    CoverageKind kind() {
        return kind;
    }

    String title() {
        return title;
    }

    @Nullable UUID itemId() {
        return itemId;
    }

    @Nullable UUID documentId() {
        return documentId;
    }

    LocalDate startsOn() {
        return startsOn;
    }

    LocalDate endsOn() {
        return endsOn;
    }

    @Nullable Integer repeatMonths() {
        return repeatMonths;
    }

    Source source() {
        return source;
    }
}
