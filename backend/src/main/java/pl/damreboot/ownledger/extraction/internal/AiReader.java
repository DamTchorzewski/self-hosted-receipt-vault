package pl.damreboot.ownledger.extraction.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** The second step of the extraction: a local LLM. {@link #enabled()} is false when none is configured. */
interface AiReader {

    boolean enabled();

    String model();

    /**
     * Reads a document's details.
     *
     * @param page a JPEG of the first page, or {@code null}
     * @param examples corrections the space made before, newest first
     * @throws AiUnavailable when the model does not answer or answers nonsense
     */
    AiReceipt read(String text, byte @Nullable [] page, List<Example> examples);

    /** "The document said {@code found}; the right {@code field} is {@code corrected}." */
    record Example(String field, @Nullable String found, String corrected) {}

    /** The LLM did not answer; the rules' result stands. */
    final class AiUnavailable extends RuntimeException {
        private static final long serialVersionUID = 1L;

        AiUnavailable(String message, @Nullable Throwable cause) {
            super(message, cause);
        }
    }
}
