package pl.damreboot.ownledger.extraction.internal;

import org.jspecify.annotations.Nullable;

/** Everything read from one document; a field nobody found is {@code null}. */
record Fields(
        @Nullable Finding vendor,
        @Nullable Finding taxId,
        @Nullable Finding number,
        @Nullable Finding date,
        @Nullable Finding total,
        @Nullable Finding currency,
        @Nullable Finding vat,
        @Nullable Finding warrantyMonths,
        @Nullable Finding product,
        @Nullable Finding serialNumber,
        Lines lines) {

    static Fields empty() {
        return new Fields(null, null, null, null, null, null, null, null, null, null, Lines.none());
    }

    /** The lowest confidence of the fields that were found; what the review queue sorts by. */
    Confidence lowest() {
        var lowest = Confidence.HIGH;
        for (var finding : new @Nullable Finding[] {
            vendor, taxId, number, date, total, currency, vat, warrantyMonths, product, serialNumber
        }) {
            if (finding != null) {
                lowest = lowest.lower(finding.confidence());
            }
        }
        return lines.items().isEmpty() ? lowest : lowest.lower(lines.confidence());
    }
}
