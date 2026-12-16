package pl.damreboot.ownledger.documents.internal;

import java.io.IOException;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import pl.damreboot.ownledger.spaces.api.SpaceDeleted;

/**
 * Removes files whose rows are gone, after the commit; the event publication registry keeps the request until it
 * succeeds (a failure is retried on the next start, ADR 0002).
 */
@Component
class BlobCleanup {

    private final BlobStore blobs;

    BlobCleanup(BlobStore blobs) {
        this.blobs = blobs;
    }

    @ApplicationModuleListener
    void on(DocumentDeleted event) throws IOException {
        blobs.deleteAll(event.blobPrefix());
    }

    @ApplicationModuleListener
    void on(SpaceDeleted event) throws IOException {
        blobs.deleteAll(Document.blobPrefix(event.spaceId()));
    }
}
