package pl.damreboot.ownledger.documents.internal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import pl.damreboot.ownledger.documents.api.DocumentRead;
import pl.damreboot.ownledger.shared.SpaceId;

/**
 * The body of the {@code read-document} job: the slow part (OCR) runs outside any transaction; the result is stored in
 * a short one, unless the document was deleted meanwhile.
 */
@Component
class DocumentProcessor {

    private static final Logger log = LoggerFactory.getLogger(DocumentProcessor.class);

    private final Documents documents;
    private final BlobStore blobs;
    private final TextReader reader;
    private final TransactionTemplate transaction;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    DocumentProcessor(
            Documents documents,
            BlobStore blobs,
            TextReader reader,
            TransactionTemplate transaction,
            ApplicationEventPublisher events,
            Clock clock) {
        this.documents = documents;
        this.blobs = blobs;
        this.reader = reader;
        this.transaction = transaction;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Reads one document.
     *
     * @param attempt 1 for the first run; after {@link DocumentReading#ATTEMPTS} the document is marked failed
     */
    void read(SpaceId spaceId, UUID documentId, int attempt) {
        var found = documents.findByIdAndSpaceId(documentId, spaceId);
        if (found.isEmpty()) {
            return;
        }
        var document = found.get();
        try {
            var result = readFile(document);
            if (result.thumbnail() != null) {
                blobs.put(document.thumbnailKey(), result.thumbnail(), "image/jpeg");
            }
            update(spaceId, documentId, stored -> {
                stored.read(
                        result.source(),
                        result.text(),
                        Layouts.write(result.layout()),
                        result.pages(),
                        result.thumbnail() != null,
                        clock.instant());
                events.publishEvent(new DocumentRead(spaceId, documentId));
            });
        } catch (Unreadable e) {
            log.info("Document {} cannot be read: {}", documentId, e.reason());
            update(spaceId, documentId, stored -> stored.fail(e.reason(), clock.instant()));
        } catch (IOException | RuntimeException e) {
            if (attempt < DocumentReading.ATTEMPTS) {
                log.warn("Reading document {} failed (attempt {}), retrying later", documentId, attempt, e);
                throw e instanceof IOException io ? new UncheckedIOException(io) : (RuntimeException) e;
            }
            log.error("Reading document {} failed {} times, giving up", documentId, attempt, e);
            update(
                    spaceId,
                    documentId,
                    stored -> stored.fail("The document could not be read; try again later.", clock.instant()));
        }
    }

    private TextReader.Result readFile(Document document) throws IOException {
        var file = Files.createTempFile("ownledger-document-", ".bin");
        try {
            try (var in = blobs.open(document.originalKey())) {
                Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (NoSuchFileException e) {
                throw new Unreadable("The stored file is missing.", e);
            }
            return reader.read(file, document.contentType());
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private void update(SpaceId spaceId, UUID documentId, java.util.function.Consumer<Document> change) {
        transaction.executeWithoutResult(
                status -> documents.findByIdAndSpaceId(documentId, spaceId).ifPresent(stored -> {
                    change.accept(stored);
                    documents.save(stored);
                }));
    }
}
