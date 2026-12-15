package pl.damreboot.ownledger.extraction.internal;

import java.util.List;

/** The bought lines with one confidence for all of them (they add up to the total, or not). */
record Lines(List<Line> items, Confidence confidence, Source source, String reason) {

    static Lines none() {
        return new Lines(List.of(), Confidence.LOW, Source.RULES, "No lines were found.");
    }
}
