package pl.damreboot.ownledger.documents.internal;

import com.github.kagkarlsson.scheduler.SchedulerClient;
import com.github.kagkarlsson.scheduler.task.helper.OneTimeTask;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.spaces.api.SpaceContext;

/** Uploads, edits and removal of documents; the callers have checked the role (SpaceAccessInterceptor). */
@Service
class DocumentService {

    private final Documents documents;
    private final BlobStore blobs;
    private final FileTypes types;
    private final SchedulerClient scheduler;
    private final OneTimeTask<String> readTask;
    private final TransactionTemplate transaction;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    DocumentService(
            Documents documents,
            BlobStore blobs,
            FileTypes types,
            SchedulerClient scheduler,
            @Qualifier(DocumentReading.BEAN) OneTimeTask<String> readTask,
            TransactionTemplate transaction,
            ApplicationEventPublisher events,
            Clock clock) {
        this.documents = documents;
        this.blobs = blobs;
        this.types = types;
        this.scheduler = scheduler;
        this.readTask = readTask;
        this.transaction = transaction;
        this.events = events;
        this.clock = clock;
    }

    record DocumentDetail(
            UUID id,
            String title,
            Document.Kind kind,
            String originalName,
            String contentType,
            long sizeBytes,
            String sha256,
            Document.Status status,
            @Nullable Integer pageCount,
            Document.@Nullable TextSource textSource,
            boolean hasThumbnail,
            List<String> tags,
            Instant uploadedAt,
            @Nullable Instant processedAt,
            /* the text read from the file */
            @Nullable String content,
            /* why reading failed, for people */
            @Nullable String failure,
            /* where the lines of the first page are, to mark them on the thumbnail */
            Layouts.@Nullable Layout layout) {

        static DocumentDetail of(Document d) {
            return new DocumentDetail(
                    d.id(),
                    d.title(),
                    d.kind(),
                    d.originalName(),
                    d.contentType(),
                    d.sizeBytes(),
                    d.sha256(),
                    d.status(),
                    d.pageCount(),
                    d.textSource(),
                    d.hasThumbnail(),
                    d.tags(),
                    d.uploadedAt(),
                    d.processedAt(),
                    d.content(),
                    d.failure(),
                    Layouts.read(d.layout()));
        }
    }

    record Change(
            @Nullable String title,
            Document.@Nullable Kind kind,
            @Nullable List<String> tags) {}

    /** Stores the file and queues its reading; the same file twice in a space is refused (409, with its id). */
    DocumentDetail upload(SpaceContext space, MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw Problems.emptyFile();
        }
        var temporary = Files.createTempFile("ownledger-upload-", ".bin");
        try {
            String sha256;
            try (var in = new DigestInputStream(file.getInputStream(), sha256())) {
                Files.copy(in, temporary, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                sha256 = HexFormat.of().formatHex(in.getMessageDigest().digest());
            }
            var type = types.detect(temporary);
            if (!FileTypes.supported(type)) {
                throw Problems.unsupportedType(type);
            }
            refuseDuplicate(space.spaceId(), sha256);
            var name = file.getOriginalFilename();
            var document = new Document(
                    space.spaceId(),
                    Titles.safeFileName(name != null ? name : ""),
                    type,
                    Files.size(temporary),
                    sha256,
                    space.userId(),
                    clock.instant());
            blobs.put(document.originalKey(), temporary, type);
            try {
                transaction.executeWithoutResult(status -> {
                    documents.save(document);
                    DocumentReading.schedule(scheduler, readTask, document, clock);
                });
            } catch (DataIntegrityViolationException e) {
                // The same file, uploaded at the same moment: the other upload won.
                blobs.deleteAll(document.blobPrefix());
                refuseDuplicate(space.spaceId(), sha256);
                throw e;
            }
            return DocumentDetail.of(document);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    @Transactional(readOnly = true)
    DocumentDetail get(SpaceId space, UUID id) {
        return DocumentDetail.of(load(space, id));
    }

    @Transactional
    DocumentDetail change(SpaceId space, UUID id, Change change) {
        var document = load(space, id);
        if (change.title() != null) {
            document.retitle(change.title());
        }
        if (change.kind() != null) {
            document.classify(change.kind());
        }
        if (change.tags() != null) {
            document.tag(Titles.tags(change.tags()));
        }
        return DocumentDetail.of(documents.save(document));
    }

    @Transactional
    void delete(SpaceId space, UUID id) {
        var document = load(space, id);
        documents.delete(document);
        events.publishEvent(new DocumentDeleted(document.blobPrefix()));
    }

    /** Reads the file again (after a failure, or once OCR is installed). */
    @Transactional
    DocumentDetail readAgain(SpaceId space, UUID id) {
        var document = load(space, id);
        document.readAgain();
        documents.save(document);
        DocumentReading.schedule(scheduler, readTask, document, clock);
        return DocumentDetail.of(document);
    }

    record StoredFile(String name, String contentType, long size, InputStream content) {}

    StoredFile original(SpaceId space, UUID id) throws IOException {
        var document = transaction.execute(status -> load(space, id));
        java.util.Objects.requireNonNull(document);
        return new StoredFile(
                document.originalName(),
                document.contentType(),
                document.sizeBytes(),
                blobs.open(document.originalKey()));
    }

    InputStream thumbnail(SpaceId space, UUID id) throws IOException {
        var document = transaction.execute(status -> load(space, id));
        java.util.Objects.requireNonNull(document);
        if (!document.hasThumbnail()) {
            throw Problems.documentNotFound();
        }
        return blobs.open(document.thumbnailKey());
    }

    private Document load(SpaceId space, UUID id) {
        return documents.findByIdAndSpaceId(id, space).orElseThrow(Problems::documentNotFound);
    }

    private void refuseDuplicate(SpaceId space, String sha256) {
        var existing = transaction.execute(status -> documents.findBySpaceIdAndSha256(space, sha256));
        if (existing != null && existing.isPresent()) {
            throw Problems.duplicate(existing.get().id());
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
