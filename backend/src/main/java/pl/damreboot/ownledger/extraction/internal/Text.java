package pl.damreboot.ownledger.extraction.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Plain text helpers for the rules: comparable words and amounts as printed on receipts. */
final class Text {

    /** An amount as printed: {@code 649,00}, {@code 4 299,00}, {@code $329.00}, OCR's {@code 8,9O}, {@code -60,00}. */
    static final String AMOUNT = "-?[$£€]?(?:\\d{1,3}(?: \\d{3})+|\\d+)[.,][\\dOo]{2}";

    private static final Pattern AMOUNT_IN_TEXT = Pattern.compile("(?<![\\d.,])(" + AMOUNT + ")(?![.,]?\\d)(?!\\s?%)");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private Text() {}

    /** Lower case without accents ({@code "Piła"} → {@code "pila"}), for matching keywords. */
    static String plain(String text) {
        var decomposed = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return MARKS.matcher(decomposed).replaceAll("").replace('ł', 'l');
    }

    /** An amount found in a line, with where it ends. */
    record Amount(BigDecimal value, int start, int end) {}

    static List<Amount> amounts(String line) {
        var found = new ArrayList<Amount>();
        var matcher = AMOUNT_IN_TEXT.matcher(line);
        while (matcher.find()) {
            found.add(new Amount(amount(matcher.group(1)), matcher.start(1), matcher.end(1)));
        }
        return found;
    }

    static @Nullable Amount lastAmount(String line) {
        var all = amounts(line);
        return all.isEmpty() ? null : all.getLast();
    }

    /** {@code "4 299,00"} → 4299.00; {@code "8,9O"} → 8.90. */
    static BigDecimal amount(String printed) {
        var digits = printed.replaceAll("[ $£€]", "")
                .replace('O', '0')
                .replace('o', '0')
                .replace(',', '.');
        return new BigDecimal(digits).setScale(2, RoundingMode.HALF_UP);
    }

    static String format(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    static boolean same(@Nullable BigDecimal a, @Nullable BigDecimal b) {
        return a != null && b != null && a.subtract(b).abs().compareTo(new BigDecimal("0.01")) <= 0;
    }

    static boolean containsAny(String plain, String... words) {
        for (var word : words) {
            if (plain.contains(word)) {
                return true;
            }
        }
        return false;
    }

    static int letters(String text) {
        return (int) text.chars().filter(Character::isLetter).count();
    }

    static int digits(String text) {
        return (int) text.chars().filter(Character::isDigit).count();
    }
}
