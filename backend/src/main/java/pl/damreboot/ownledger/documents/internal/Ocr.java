package pl.damreboot.ownledger.documents.internal;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Text from an image with the {@code tesseract} command (ADR 0007). A separate process: a crash, a runaway page or the
 * memory it takes cannot touch the application, and the timeout ends it.
 */
@Component
class Ocr {

    private static final Logger log = LoggerFactory.getLogger(Ocr.class);

    private final ReadingProperties reading;
    private volatile @Nullable Boolean available;

    Ocr(ReadingProperties reading) {
        this.reading = reading;
    }

    /** OCR is switched on and the command answers; checked once, on first use. */
    boolean available() {
        var known = available;
        if (known != null) {
            return known;
        }
        var found = reading.ocr() && answers();
        if (reading.ocr() && !found) {
            log.warn(
                    "OCR is on, but '{} --version' does not run: photos and scans are kept without text",
                    reading.command());
        }
        available = found;
        return found;
    }

    /** The text of the image and where each line is (Tesseract's TSV output). */
    OcrLayout read(Path image) throws IOException {
        var process = start(List.of(reading.command(), image.toString(), "stdout", "-l", reading.languages(), "tsv"));
        var output = CompletableFuture.supplyAsync(() -> readAll(process.getInputStream()), Thread::startVirtualThread);
        try {
            if (!process.waitFor(reading.timeout().toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                throw new IOException("OCR took longer than " + reading.timeout());
            }
            if (process.exitValue() != 0) {
                throw new IOException("tesseract ended with exit code " + process.exitValue());
            }
            return OcrLayout.parse(output.get());
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IOException("OCR was interrupted", e);
        } catch (ExecutionException e) {
            throw new IOException("Could not read the output of tesseract", e.getCause());
        }
    }

    private boolean answers() {
        try {
            var process = start(List.of(reading.command(), "--version"));
            process.getInputStream().transferTo(java.io.OutputStream.nullOutputStream());
            return process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static Process start(List<String> command) throws IOException {
        var builder = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD);
        // One thread per page: the job queue already runs pages in parallel.
        builder.environment().put("OMP_THREAD_LIMIT", "1");
        return builder.start();
    }

    private static String readAll(InputStream in) {
        try (in) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
