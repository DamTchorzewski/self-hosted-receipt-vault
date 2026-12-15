package pl.damreboot.ownledger.system.api;

/**
 * Whether an optional part works; it never names hosts or keys, because anyone may read it.
 *
 * @param id stable name, e.g. {@code ocr}
 * @param label short name for people, e.g. "OCR"
 * @param detail one sentence on what it means and, for a problem, what to do
 */
public record CapabilityStatus(String id, String label, State state, String detail) {

    public enum State {
        ON,
        OFF,
        PROBLEM
    }
}
