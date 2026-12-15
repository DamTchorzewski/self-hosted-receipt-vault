package pl.damreboot.ownledger.extraction.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.shared.Ids;
import pl.damreboot.ownledger.shared.SpaceId;

/** A value a member changed: an example for the local AI and the space's memory of shop names. */
@Entity
@Table(name = "extraction_correction")
class Correction {

    @Id
    private UUID id;

    @Column(name = "space_id")
    private SpaceId spaceId;

    @Column(name = "document_id")
    private @Nullable UUID documentId;

    private String field;
    private @Nullable String found;
    private String corrected;

    @Column(name = "tax_id")
    private @Nullable String taxId;

    @Column(name = "created_at")
    private Instant createdAt;

    @SuppressWarnings("NullAway.Init")
    protected Correction() {}

    Correction(
            SpaceId spaceId,
            UUID documentId,
            String field,
            @Nullable String found,
            String corrected,
            @Nullable String taxId,
            Instant now) {
        this.id = Ids.newId();
        this.spaceId = spaceId;
        this.documentId = documentId;
        this.field = field;
        this.found = found;
        this.corrected = corrected;
        this.taxId = taxId;
        this.createdAt = now;
    }

    String field() {
        return field;
    }

    @Nullable String found() {
        return found;
    }

    String corrected() {
        return corrected;
    }
}
