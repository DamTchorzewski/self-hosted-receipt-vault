package pl.damreboot.ownledger.documents.internal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Reads a stored file: its text (a PDF's own text layer, OCR for photos and for PDF pages that are scans), its page
 * count and a thumbnail (ADR 0007).
 */
@Component
class TextReader {

    /** Fewer visible characters than this on a PDF page: the page is a scan, and OCR reads it. */
    static final int SCANNED_PAGE_CHARACTERS = 16;

    /** Enough for any receipt, invoice or manual, and well inside PostgreSQL's limit for one search vector. */
    static final int MAX_TEXT = 200_000;

    private static final float OCR_DPI = 300;

    private final Ocr ocr;
    private final ReadingProperties reading;

    TextReader(Ocr ocr, ReadingProperties reading) {
        this.ocr = ocr;
        this.reading = reading;
    }

    /** The thumbnail is a JPEG made here and never changed, so the array is safe to share. */
    @SuppressWarnings("ArrayRecordComponent")
    record Result(
            Document.TextSource source,
            @Nullable String text,
            @Nullable Integer pages,
            byte @Nullable [] thumbnail,
            /* where the lines of the first page are, for marking them on the scan */
            @Nullable OcrLayout layout) {}

    Result read(Path file, String contentType) throws IOException {
        return FileTypes.PDF.equals(contentType) ? readPdf(file) : readImage(file);
    }

    private Result readImage(Path file) throws IOException {
        var orientation = Images.orientation(file);
        var image = Images.upright(Images.read(file), orientation);
        var thumbnail = Images.thumbnail(image);
        if (!ocr.available()) {
            return new Result(Document.TextSource.NONE, null, 1, thumbnail, null);
        }
        OcrLayout layout;
        if (orientation > 1) {
            // Tesseract does not follow the EXIF orientation: it gets the photo turned the right way up.
            var upright = Files.createTempFile("ownledger-ocr-", ".png");
            try {
                Images.writePng(image, upright);
                layout = ocr.read(upright);
            } finally {
                Files.deleteIfExists(upright);
            }
        } else {
            layout = ocr.read(file);
        }
        var clean = clean(layout.text());
        return clean != null
                ? new Result(Document.TextSource.OCR, clean, 1, thumbnail, layout)
                : new Result(Document.TextSource.NONE, null, 1, thumbnail, null);
    }

    private Result readPdf(Path file) throws IOException {
        try (var pdf = load(file)) {
            var pages = pdf.getNumberOfPages();
            var renderer = new PDFRenderer(pdf);
            var stripper = new PDFTextStripper();
            var text = new StringBuilder();
            var ocrPages = 0;
            OcrLayout layout = null;
            for (int page = 1; page <= pages && text.length() < MAX_TEXT; page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                var layer = stripper.getText(pdf);
                if (visible(layer) < SCANNED_PAGE_CHARACTERS && ocr.available() && ocrPages < reading.maxPages()) {
                    ocrPages++;
                    var read = ocrPage(renderer, page - 1);
                    layer = read.text();
                    if (page == 1) {
                        layout = read;
                    }
                } else if (page == 1 && visible(layer) > 0) {
                    layout = PdfLayout.firstPage(pdf);
                }
                text.append(layer).append('\n');
            }
            var thumbnail = pages > 0 ? Images.thumbnail(firstPage(renderer, pdf)) : null;
            var clean = clean(text.toString());
            var source = clean == null
                    ? Document.TextSource.NONE
                    : ocrPages > 0 ? Document.TextSource.OCR : Document.TextSource.TEXT_LAYER;
            return new Result(source, clean, pages, thumbnail, clean == null ? null : layout);
        }
    }

    private static PDDocument load(Path file) throws IOException {
        try {
            return Loader.loadPDF(file.toFile());
        } catch (InvalidPasswordException e) {
            throw new Unreadable("The PDF is protected with a password.", e);
        } catch (IOException e) {
            throw new Unreadable("The PDF is damaged.", e);
        }
    }

    private OcrLayout ocrPage(PDFRenderer renderer, int index) throws IOException {
        var image = renderer.renderImageWithDPI(index, OCR_DPI, ImageType.GRAY);
        var png = Files.createTempFile("ownledger-ocr-", ".png");
        try {
            Images.writePng(image, png);
            return ocr.read(png);
        } finally {
            Files.deleteIfExists(png);
        }
    }

    private static java.awt.image.BufferedImage firstPage(PDFRenderer renderer, PDDocument pdf) throws IOException {
        var box = pdf.getPage(0).getMediaBox();
        var scale = Math.min(Images.THUMBNAIL_WIDTH / box.getWidth(), Images.THUMBNAIL_HEIGHT / box.getHeight());
        return renderer.renderImage(0, Math.min(scale * 2, 4f), ImageType.RGB);
    }

    private static int visible(String text) {
        return (int) text.codePoints().filter(c -> !Character.isWhitespace(c)).count();
    }

    /**
     * Without NUL (PostgreSQL text cannot hold it), trailing spaces and runs of blank lines; at most {@link #MAX_TEXT}
     * characters; null when nothing is left.
     */
    static @Nullable String clean(String text) {
        var clean = text.replace("\u0000", "")
                .replace("\r\n", "\n")
                .replaceAll("[ \\t\\x0B\\f]+\\n", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .strip();
        if (clean.isEmpty()) {
            return null;
        }
        return clean.length() > MAX_TEXT ? clean.substring(0, MAX_TEXT) : clean;
    }
}
