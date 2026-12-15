package pl.damreboot.ownledger.documents.api;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.shared.SpaceId;

/** What other modules may read about a document of a space: its text, a picture of its first page, its title. */
public interface DocumentContents {

    /** The document's title and text; empty when there is no such document in the space. */
    Optional<Text> text(SpaceId spaceId, UUID documentId);

    /**
     * The first page as a JPEG no larger than {@code maxSide} pixels on its longer side (a photo turned upright, a PDF
     * page rendered), for a model that reads images; empty when there is no such document.
     */
    Optional<byte[]> firstPage(SpaceId spaceId, UUID documentId, int maxSide) throws IOException;

    /** The titles of the documents of a space among {@code documentIds}; missing ones are left out. */
    Map<UUID, String> titles(SpaceId spaceId, Collection<UUID> documentIds);

    /** The original file of a document as it was uploaded; empty when there is no such document in the space. */
    Optional<Original> original(SpaceId spaceId, UUID documentId);

    /**
     * An uploaded file.
     *
     * @param open opens the file for reading; the caller closes the stream
     */
    record Original(String title, String fileName, String contentType, long sizeBytes, Opener open) {}

    /** Opens a stored file. */
    @FunctionalInterface
    interface Opener {
        InputStream open() throws IOException;
    }

    /**
     * A document's title and text.
     *
     * @param content the text read from the document; {@code null} when it has none
     * @param fromOcr the text was read with OCR, so letters and digits may be misread
     * @param uploadedAt when it was added to the space
     */
    record Text(String title, @Nullable String content, String contentType, boolean fromOcr, Instant uploadedAt) {}
}
