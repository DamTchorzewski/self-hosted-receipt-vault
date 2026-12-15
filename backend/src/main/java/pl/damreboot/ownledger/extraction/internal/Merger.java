package pl.damreboot.ownledger.extraction.internal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Puts the rules' fields and the LLM's answer together, field by field: agreement makes a field High; a field only the
 * LLM found is Check; when they disagree, names (shop, product) follow the LLM and numbers follow the rules, marked
 * Check with what the other one read.
 */
final class Merger {

    private Merger() {}

    static Fields merge(Fields rules, AiReceipt ai, LocalDate today) {
        return new Fields(
                field(rules.vendor(), Values.text(ai.vendor()), true),
                field(rules.taxId(), Values.taxId(ai.taxId()), false),
                field(rules.number(), Values.text(ai.number()), false),
                field(rules.date(), Values.date(ai.date(), today), false),
                field(rules.total(), Values.amount(ai.total()), false),
                field(rules.currency(), Values.currency(ai.currency()), false),
                field(rules.vat(), Values.amount(ai.vat()), false),
                field(rules.warrantyMonths(), Values.months(ai.warrantyMonths()), false),
                field(rules.product(), Values.text(ai.product()), true),
                field(rules.serialNumber(), Values.text(ai.serialNumber()), false),
                lines(
                        rules.lines(),
                        ai.lines(),
                        rules.total() == null
                                ? Values.amount(ai.total())
                                : rules.total().value()));
    }

    private static @Nullable Finding field(@Nullable Finding rules, @Nullable String ai, boolean aiReadsNamesBetter) {
        if (ai == null) {
            return rules;
        }
        if (rules == null) {
            return new Finding(ai, Confidence.CHECK, Source.AI, "Read by the local AI.");
        }
        if (Values.same(rules.value(), ai)) {
            return rules.with(Confidence.HIGH, "The rules and the local AI read the same.");
        }
        if (rules.source() == Source.MEMORY) {
            return rules;
        }
        if (aiReadsNamesBetter && rules.confidence() != Confidence.HIGH) {
            return new Finding(
                    ai, Confidence.CHECK, Source.AI, "Read by the local AI; the rules read “" + rules.value() + "”.");
        }
        return rules.with(Confidence.CHECK, "The local AI read “" + ai + "”.");
    }

    private static Lines lines(Lines rules, @Nullable List<AiReceipt.AiLine> ai, @Nullable String total) {
        if (rules.confidence() == Confidence.HIGH || ai == null || ai.isEmpty()) {
            return rules;
        }
        var items = ai.stream()
                .map(line -> new Line(
                        Objects.requireNonNullElse(Values.text(line.name()), ""),
                        Values.quantity(line.quantity()),
                        Values.amount(line.unitPrice()),
                        Values.amount(line.amount())))
                .filter(line -> !line.name().isEmpty())
                .toList();
        if (items.isEmpty()) {
            return rules;
        }
        var sum = items.stream().map(Merger::amountOf).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total != null && Text.same(sum, new BigDecimal(total))) {
            return new Lines(items, Confidence.HIGH, Source.AI, "Read by the local AI; they add up to the total.");
        }
        return rules.items().isEmpty()
                ? new Lines(
                        items, Confidence.CHECK, Source.AI, "Read by the local AI; they do not add up to the total.")
                : rules;
    }

    private static BigDecimal amountOf(Line line) {
        if (line.amount() != null) {
            return new BigDecimal(line.amount());
        }
        if (line.unitPrice() != null) {
            var quantity = line.quantity() == null ? BigDecimal.ONE : new BigDecimal(line.quantity());
            return new BigDecimal(line.unitPrice()).multiply(quantity);
        }
        return BigDecimal.ZERO;
    }
}
