package pl.damreboot.ownledger.extraction.internal;

/**
 * One field's value with how it was found. Values are plain strings in one format per field: dates as
 * {@code 2026-03-03}, amounts as {@code 707.99}, currencies as ISO 4217 codes, tax ids without spaces.
 *
 * @param reason one sentence for the person checking it, e.g. "The lines add up to this total."
 */
record Finding(String value, Confidence confidence, Source source, String reason) {

    static Finding high(String value, String reason) {
        return new Finding(value, Confidence.HIGH, Source.RULES, reason);
    }

    static Finding check(String value, String reason) {
        return new Finding(value, Confidence.CHECK, Source.RULES, reason);
    }

    static Finding low(String value, String reason) {
        return new Finding(value, Confidence.LOW, Source.RULES, reason);
    }

    Finding with(Confidence confidence, String reason) {
        return new Finding(value, confidence, source, reason);
    }
}
