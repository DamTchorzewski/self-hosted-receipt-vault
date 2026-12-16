package pl.damreboot.ownledger.documents.internal;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * How documents are read (docs/configuration.md, "Documents and OCR").
 *
 * @param ocr OCR with Tesseract; off, photos and scans are kept without text
 * @param languages Tesseract's language codes joined with {@code +}; each needs its traineddata installed
 * @param command the tesseract binary
 * @param timeout the longest one page may take
 * @param maxPages scanned PDF pages read with OCR, from the first; pages with a text layer are always read
 */
@ConfigurationProperties("ownledger.documents")
record ReadingProperties(
        @DefaultValue("true") boolean ocr,
        @DefaultValue("pol+eng") String languages,
        @DefaultValue("tesseract") String command,
        @DefaultValue("2m") Duration timeout,
        @DefaultValue("20") int maxPages) {}
