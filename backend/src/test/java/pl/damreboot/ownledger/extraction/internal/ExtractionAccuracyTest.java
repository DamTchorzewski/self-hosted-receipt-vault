package pl.damreboot.ownledger.extraction.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Field accuracy of the rules on made-up Polish and English receipts, invoices and warranty cards, some with typical
 * OCR mistakes. Two sets: {@code extraction} was written together with the rules (a regression guard),
 * {@code extraction-holdout} was written afterwards and the rules were not tuned to it (the honest number). Writes both
 * tables to {@code build/reports/extraction-*.md} (copied into docs/extraction.md) and fails when a field drops below
 * the level it has reached, so a new rule cannot quietly break an old case.
 */
class ExtractionAccuracyTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    /** The share of cases each field must get right; raise it when the rules improve. */
    private static final Map<String, Double> REQUIRED = Map.ofEntries(
            Map.entry("vendor", 0.95),
            Map.entry("taxId", 1.0),
            Map.entry("number", 0.95),
            Map.entry("date", 1.0),
            Map.entry("total", 1.0),
            Map.entry("currency", 1.0),
            Map.entry("vat", 0.95),
            Map.entry("warrantyMonths", 1.0),
            Map.entry("product", 0.95),
            Map.entry("serialNumber", 1.0),
            Map.entry("lines", 0.95));

    /** Measured once when the set was written (2026-12-15); a regression guard, never tuned upwards by rules. */
    private static final Map<String, Double> REQUIRED_HOLDOUT = Map.ofEntries(
            Map.entry("vendor", 0.62),
            Map.entry("taxId", 0.87),
            Map.entry("number", 0.87),
            Map.entry("date", 0.75),
            Map.entry("total", 0.87),
            Map.entry("currency", 0.87),
            Map.entry("vat", 0.87),
            Map.entry("warrantyMonths", 1.0),
            Map.entry("product", 0.87),
            Map.entry("serialNumber", 1.0),
            Map.entry("lines", 1.0));

    private static final Map<String, Function<Fields, @Nullable String>> FIELDS = fields();

    @Test
    void fieldsAreReadFromTheDesignSet() throws IOException, URISyntaxException {
        measure("extraction", REQUIRED);
    }

    @Test
    void fieldsAreReadFromTheHoldoutSet() throws IOException, URISyntaxException {
        measure("extraction-holdout", REQUIRED_HOLDOUT);
    }

    private static void measure(String set, Map<String, Double> required) throws IOException, URISyntaxException {
        var right = new LinkedHashMap<String, Integer>();
        var misses = new ArrayList<String>();
        var cases = cases(set);
        for (var file : cases) {
            var content = Files.readString(file, StandardCharsets.UTF_8);
            int cut = content.indexOf("\n=== expected\n");
            var found = ReceiptRules.read(content.substring(0, cut), TODAY);
            for (var expected : content.substring(cut).strip().lines().skip(1).toList()) {
                var key = expected.substring(0, expected.indexOf(':'));
                var want = expected.substring(expected.indexOf(':') + 1).strip();
                var got = FIELDS.get(key).apply(found);
                var gotText = got == null ? "-" : got;
                if (comparable(want).equals(comparable(gotText))) {
                    right.merge(key, 1, Integer::sum);
                } else {
                    right.merge(key, 0, Integer::sum);
                    misses.add("%s %s: expected %s, got %s".formatted(file.getFileName(), key, want, gotText));
                }
            }
        }
        var report = report(right, cases.size(), misses);
        var out = Path.of("build/reports/" + set + "-accuracy.md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, report, StandardCharsets.UTF_8);
        System.out.println(report);

        for (var field : FIELDS.keySet()) {
            var share = right.getOrDefault(field, 0) / (double) cases.size();
            assertThat(share).as("%s: %s", field, misses).isGreaterThanOrEqualTo(required.get(field));
        }
    }

    private static List<Path> cases(String set) throws IOException, URISyntaxException {
        var folder = Path.of(ExtractionAccuracyTest.class.getResource("/" + set).toURI());
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(f -> f.toString().endsWith(".txt")).sorted().toList();
        }
    }

    private static String comparable(String value) {
        return Text.plain(value).replaceAll("\\s+", " ").strip();
    }

    private static String report(Map<String, Integer> right, int cases, List<String> misses) {
        var table = new StringBuilder("| Field | Right | Accuracy |\n| --- | --- | --- |\n");
        int all = 0;
        for (var field : FIELDS.keySet()) {
            int count = right.getOrDefault(field, 0);
            all += count;
            table.append("| %s | %d / %d | %.0f %% |%n".formatted(field, count, cases, 100.0 * count / cases));
        }
        table.append("| **all fields** | %d / %d | %.1f %% |%n"
                .formatted(all, cases * FIELDS.size(), 100.0 * all / (cases * FIELDS.size())));
        if (!misses.isEmpty()) {
            table.append("\nMisses:\n\n");
            misses.forEach(miss -> table.append("- ").append(miss).append('\n'));
        }
        return table.toString();
    }

    private static Map<String, Function<Fields, @Nullable String>> fields() {
        var fields = new LinkedHashMap<String, Function<Fields, @Nullable String>>();
        fields.put("vendor", f -> value(f.vendor()));
        fields.put("taxId", f -> value(f.taxId()));
        fields.put("number", f -> value(f.number()));
        fields.put("date", f -> value(f.date()));
        fields.put("total", f -> value(f.total()));
        fields.put("currency", f -> value(f.currency()));
        fields.put("vat", f -> value(f.vat()));
        fields.put("warrantyMonths", f -> value(f.warrantyMonths()));
        fields.put("product", f -> value(f.product()));
        fields.put("serialNumber", f -> value(f.serialNumber()));
        fields.put("lines", f -> Integer.toString(f.lines().items().size()));
        return fields;
    }

    private static @Nullable String value(@Nullable Finding finding) {
        return finding == null ? null : finding.value();
    }
}
