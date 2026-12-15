package pl.damreboot.ownledger.documents.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.shared.Ids;
import pl.damreboot.ownledger.shared.SpaceId;

/**
 * A file a space keeps, with what was read from it. The search vector is a generated column (V3__documents.sql).
 *
 * <p>Updates write only the changed columns: the reading job and a person editing tags at the same moment touch
 * different columns and do not overwrite each other.
 */
@Entity
@DynamicUpdate
@Table(name = "document")
class Document {

    enum Kind {
        RECEIPT,
        INVOICE,
        WARRANTY,
        MANUAL,
        OTHER
    }

    enum Status {
        /** Stored; the text and thumbnail are being read. */
        PROCESSING,
        READY,
        /** Reading failed after its retries; the file is kept and can be read again. */
        FAILED
    }

    enum TextSource {
        TEXT_LAYER,
        OCR,
        NONE
    }

    @Id
    private UUID id;

    @Column(name = "space_id")
    private SpaceId spaceId;

    private String title;

    @Enumerated(EnumType.STRING)
    private Kind kind;

    @Column(name = "original_name")
    private String originalName;

    @Column(name = "content_type")
    private String contentType;

    @Column(name = "size_bytes")
    private long sizeBytes;

    private String sha256;

    @Enumerated(EnumType.STRING)
    private Status status;

    @Column(name = "page_count")
    private @Nullable Integer pageCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "text_source")
    private @Nullable TextSource textSource;

    private @Nullable String content;

    /** Where the lines of the first page are (JSON of {@link OcrLayout} without its text), or null. */
    private @Nullable String layout;

    /** The Polish dictionary forms of the words in the title, tags and text ({@link Lemmas}), for search. */
    private @Nullable String lemmas;

    /** False for documents from before lemmas were kept, until the start-up pass ({@link LemmaBackfill}). */
    private boolean lemmatized;

    @Column(name = "has_thumbnail")
    private boolean hasThumbnail;

    private @Nullable String failure;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "tags", columnDefinition = "text[]")
    private List<String> tags = new ArrayList<>();

    @Column(name = "uploaded_by")
    private @Nullable UUID uploadedBy;

    @Column(name = "uploaded_at")
    private Instant uploadedAt;

    @Column(name = "processed_at")
    private @Nullable Instant processedAt;

    @SuppressWarnings("NullAway.Init")
    protected Document() {}

    Document(
            SpaceId spaceId,
            String originalName,
            String contentType,
            long sizeBytes,
            String sha256,
            @Nullable UUID uploadedBy,
            Instant now) {
        this.id = Ids.newId();
        this.spaceId = spaceId;
        this.title = Titles.fromFileName(originalName);
        this.kind = Kind.OTHER;
        this.originalName = originalName;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.sha256 = sha256;
        this.status = Status.PROCESSING;
        this.uploadedBy = uploadedBy;
        this.uploadedAt = now;
    }

    /** Where the original file is kept; every blob of a document shares the prefix {@link #blobPrefix()}. */
    String originalKey() {
        return blobPrefix() + "original";
    }

    String thumbnailKey() {
        return blobPrefix() + "thumbnail.jpg";
    }

    String blobPrefix() {
        return blobPrefix(spaceId) + "documents/" + id + "/";
    }

    static String blobPrefix(SpaceId spaceId) {
        return "spaces/" + spaceId + "/";
    }

    void read(
            TextSource source,
            @Nullable String text,
            @Nullable String layout,
            @Nullable Integer pages,
            boolean thumbnail,
            Instant now) {
        this.textSource = source;
        this.content = text;
        this.layout = layout;
        // The first read files a document nobody has filed yet; reading it again never changes a person's choice.
        var guessed = Kinds.guess(text);
        if (processedAt == null && kind == Kind.OTHER && guessed != null) {
            this.kind = guessed;
        }
        relemmatize();
        this.pageCount = pages;
        this.hasThumbnail = thumbnail;
        this.status = Status.READY;
        this.failure = null;
        this.processedAt = now;
    }

    void fail(String reason, Instant now) {
        this.status = Status.FAILED;
        this.failure = reason;
        this.processedAt = now;
    }

    void readAgain() {
        this.status = Status.PROCESSING;
        this.failure = null;
    }

    void retitle(String title) {
        this.title = title.strip();
        relemmatize();
    }

    void classify(Kind kind) {
        this.kind = kind;
    }

    void tag(List<String> tags) {
        this.tags = new ArrayList<>(tags);
        relemmatize();
    }

    /** Called when the title, the tags or the text change, and for documents read before lemmas were kept. */
    void relemmatize() {
        this.lemmas = Lemmas.of(title, String.join(" ", tags), content);
        this.lemmatized = true;
    }

    UUID id() {
        return id;
    }

    SpaceId spaceId() {
        return spaceId;
    }

    String title() {
        return title;
    }

    Kind kind() {
        return kind;
    }

    String originalName() {
        return originalName;
    }

    String contentType() {
        return contentType;
    }

    long sizeBytes() {
        return sizeBytes;
    }

    String sha256() {
        return sha256;
    }

    Status status() {
        return status;
    }

    @Nullable Integer pageCount() {
        return pageCount;
    }

    @Nullable TextSource textSource() {
        return textSource;
    }

    @Nullable String content() {
        return content;
    }

    @Nullable String layout() {
        return layout;
    }

    @Nullable String lemmas() {
        return lemmatized ? lemmas : null;
    }

    boolean hasThumbnail() {
        return hasThumbnail;
    }

    @Nullable String failure() {
        return failure;
    }

    List<String> tags() {
        return List.copyOf(tags);
    }

    Instant uploadedAt() {
        return uploadedAt;
    }

    @Nullable Instant processedAt() {
        return processedAt;
    }
}
