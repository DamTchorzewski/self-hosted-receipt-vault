package pl.damreboot.ownledger.extraction.internal;

/** How far a field can be trusted, shown as High / Check / Low with its reason (DESIGN.md). */
enum Confidence {
    HIGH,
    CHECK,
    LOW;

    Confidence lower(Confidence other) {
        return compareTo(other) >= 0 ? this : other;
    }
}
