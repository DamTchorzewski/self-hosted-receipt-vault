package pl.damreboot.ownledger.documents.internal;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

/**
 * Where files live (ADR 0003): the local file system by default, or an S3-compatible bucket. Keys are paths made of
 * {@code /}-separated segments, such as {@code spaces/<space>/documents/<document>/original}; a document's blobs share
 * a prefix, and so do a space's, so either can be removed at once.
 */
interface BlobStore {

    /** Stores the file under the key, replacing what was there; a reader never sees half a file. */
    void put(String key, Path file, String contentType) throws IOException;

    void put(String key, byte[] content, String contentType) throws IOException;

    /**
     * Opens the blob for reading.
     *
     * @throws java.nio.file.NoSuchFileException when there is nothing under the key
     */
    InputStream open(String key) throws IOException;

    /** Removes every blob whose key starts with the prefix (which ends with {@code /}). */
    void deleteAll(String prefix) throws IOException;
}
