package pl.damreboot.ownledger.extraction.internal;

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
import org.hibernate.annotations.DynamicUpdate;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.shared.SpaceId;

/** What was read from one document; its id is the document's. */
@Entity
@DynamicUpdate
@Table(name = "extraction")
class Extraction {

    enum Status {
        /** Read and waiting for a member to confirm or correct it. */
        TO_REVIEW,
        /** A member confirmed it; a new reading of the document leaves it alone. */
        CONFIRMED,
        /** Reading the details failed several times. */
        FAILED
    }

    enum Method {
        RULES,
        RULES_AND_AI
    }

    @Id
    @Column(name = "document_id")
    private UUID documentId;

    @Column(name = "space_id")
    private SpaceId spaceId;

    @Enumerated(EnumType.STRING)
    private Status status;

    @Column(name = "fields")
    private String fieldsJson;

    @Enumerated(EnumType.STRING)
    private Confidence lowest;

    private @Nullable String vendor;

    @Column(name = "bought_on")
    private @Nullable LocalDate boughtOn;

    private @Nullable BigDecimal total;
    private @Nullable String currency;

    @Enumerated(EnumType.STRING)
    private Method method;

    private @Nullable String model;
    private @Nullable String note;

    @Column(name = "extracted_at")
    private Instant extractedAt;

    @Column(name = "confirmed_at")
    private @Nullable Instant confirmedAt;

    @Column(name = "confirmed_by")
    private @Nullable UUID confirmedBy;

    @SuppressWarnings("NullAway.Init")
    protected Extraction() {}

    Extraction(SpaceId spaceId, UUID documentId, Instant now) {
        this.documentId = documentId;
        this.spaceId = spaceId;
        this.status = Status.TO_REVIEW;
        this.method = Method.RULES;
        this.extractedAt = now;
        this.fieldsJson = FieldsJson.write(Fields.empty());
        this.lowest = Confidence.LOW;
    }

    void extracted(Fields fields, Method method, @Nullable String model, @Nullable String note, Instant now) {
        store(fields);
        this.status = Status.TO_REVIEW;
        this.method = method;
        this.model = model;
        this.note = note;
        this.extractedAt = now;
        this.confirmedAt = null;
        this.confirmedBy = null;
    }

    void failed(String note, Instant now) {
        this.status = Status.FAILED;
        this.note = note;
        this.extractedAt = now;
    }

    void confirmed(Fields fields, UUID userId, Instant now) {
        store(fields);
        this.status = Status.CONFIRMED;
        this.confirmedAt = now;
        this.confirmedBy = userId;
    }

    private void store(Fields fields) {
        this.fieldsJson = FieldsJson.write(fields);
        this.lowest = fields.lowest();
        this.vendor = fields.vendor() == null ? null : fields.vendor().value();
        this.boughtOn =
                fields.date() == null ? null : LocalDate.parse(fields.date().value());
        this.total =
                fields.total() == null ? null : new BigDecimal(fields.total().value());
        this.currency = fields.currency() == null ? null : fields.currency().value();
    }

    UUID documentId() {
        return documentId;
    }

    SpaceId spaceId() {
        return spaceId;
    }

    Status status() {
        return status;
    }

    Fields fields() {
        return FieldsJson.read(fieldsJson);
    }

    Confidence lowest() {
        return lowest;
    }

    @Nullable String vendor() {
        return vendor;
    }

    @Nullable LocalDate boughtOn() {
        return boughtOn;
    }

    @Nullable BigDecimal total() {
        return total;
    }

    @Nullable String currency() {
        return currency;
    }

    Method method() {
        return method;
    }

    @Nullable String model() {
        return model;
    }

    @Nullable String note() {
        return note;
    }

    Instant extractedAt() {
        return extractedAt;
    }

    @Nullable Instant confirmedAt() {
        return confirmedAt;
    }
}
