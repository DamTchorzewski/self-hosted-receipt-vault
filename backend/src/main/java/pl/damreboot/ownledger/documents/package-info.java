/**
 * The files a space keeps: upload, storage behind a {@code BlobStore} port (local file system or S3-compatible),
 * thumbnails, text from PDFs and OCR (Tesseract), full-text search and tags (ADR 0003, ADR 0007).
 */
@NullMarked
@ApplicationModule(displayName = "Documents")
package pl.damreboot.ownledger.documents;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
