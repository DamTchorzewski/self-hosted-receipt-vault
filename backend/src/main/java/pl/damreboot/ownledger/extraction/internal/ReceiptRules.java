package pl.damreboot.ownledger.extraction.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The first step of the extraction: patterns and keywords over the text of Polish and English receipts, invoices and
 * warranty cards. Fast, free and explainable; every field says why it was chosen. Measured against the fixtures in
 * {@code src/test/resources/extraction} ({@code ExtractionAccuracyTest}, docs/extraction.md).
 */
final class ReceiptRules {

    private static final int OLDEST_YEARS = 30;

    // --- keywords, matched on Text.plain() lines ---

    private static final List<String> TOTAL_STRONG = List.of(
            "do zaplaty",
            "amount due",
            "total due",
            "balance due",
            "grand total",
            "razem brutto",
            "wartosc brutto",
            "naleznosc");
    private static final List<String> NOT_TOTAL = List.of(
            "subtotal",
            "sub total",
            "suma ptu",
            "suma vat",
            "total vat",
            "total tax",
            "total net",
            "net total",
            "razem netto",
            "razem vat",
            "suma netto");
    private static final List<String> SUBTOTAL =
            List.of("subtotal", "sub total", "net amount", "total net", "razem netto", "wartosc netto", "suma netto");
    private static final List<String> PAID = List.of("karta", "card", "gotowka", "cash", "visa", "mastercard", "blik");
    private static final List<String> VAT_SUM = List.of(
            "suma ptu",
            "total vat",
            "vat total",
            "razem vat",
            "vat included",
            "w tym vat",
            "w tym ptu",
            "of which vat",
            "kwota vat");
    private static final List<String> NOT_VAT = List.of(
            "sprzed", "opodat", "netto", "net amount", "zwolni", "vat reg", "vat no", "vat number", "nip", "excl");
    private static final List<String> NOT_A_LINE = List.of(
            "suma",
            "razem",
            "total",
            "subtotal",
            "sub total",
            "ptu",
            "vat",
            "tax",
            "podatek",
            "rabat",
            "upust",
            "discount",
            "promocja",
            "gotowka",
            "reszta",
            "karta",
            "card",
            "cash",
            "change",
            "visa",
            "mastercard",
            "blik",
            "paid",
            "wplata",
            "zaplaty",
            "naleznosc",
            "netto",
            "brutto",
            "net amount",
            "sprzed",
            "opodat",
            "amount due",
            "balance",
            "napiwek",
            "tip",
            "wartosc",
            "data",
            "date");
    /** Whole words only: "card" must not drop "Business cards (500)". */
    private static final Pattern NOT_A_LINE_WORDS = Pattern.compile(
            "\\b(?:" + String.join("|", NOT_A_LINE).replace(" ", "\\s+") + "|sprzed\\w*|opodat\\w*|zaplat\\w*)\\b");

    private static final List<String> DISCOUNT = List.of("rabat", "upust", "discount", "promocja");
    private static final List<String> HEADING = List.of(
            "paragon",
            "faktura",
            "invoice",
            "receipt",
            "karta gwarancyjna",
            "warranty",
            "certificate",
            "gwarancj",
            "duplikat",
            "oryginal",
            "kopia",
            "rachunek",
            "table",
            "bill to",
            "nabywca",
            "buyer",
            "data",
            "date",
            "lp.",
            "www.",
            "tel",
            "e-mail",
            "nr ",
            "no.");
    private static final List<String> VENDOR_LABELS = List.of(
            "sprzedawca",
            "seller",
            "sold by",
            "issued by",
            "gwarant",
            "vendor",
            "merchant",
            "wystawca",
            "supplier",
            "dostawca");

    // --- patterns ---

    private static final Pattern NIP = Pattern.compile("\\bn[i1l]p\\b[^\\d\\n]{0,6}(?:pl)?\\s*(\\d[\\d \\-]{8,16}\\d)");
    private static final Pattern EU_VAT = Pattern.compile(
            "\\b(?:VAT|TVA|BTW|MOMS|UST-?IDNR)\\b[^A-Z0-9]{0,4}(?:(?:REG(?:ISTRATION)?|NO|NR|NUMBER|ID)\\.?[^A-Z0-9]{0,4})*"
                    + "(AT|BE|BG|CY|CZ|DE|DK|EE|EL|ES|FI|FR|GB|HR|HU|IE|IT|LT|LU|LV|MT|NL|PL|PT|RO|SE|SI|SK|XI)"
                    + "\\s?([0-9A-Z][0-9A-Z ]{6,16}[0-9A-Z])");
    private static final String TOKEN = "(?<token>(?:[A-Z]{2,4} (?=\\d))?[A-Z0-9][A-Z0-9/\\-.]*)";
    private static final Pattern INVOICE_NUMBER = Pattern.compile(
            "\\b(?:faktura(?:\\s+vat)?|invoice)\\s*(?<label>number|no\\.?|nr\\.?|#)?\\s*[:.]?\\s*" + TOKEN,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern LEADING_NUMBER =
            Pattern.compile("^(?:nr|no\\.?|number)\\s*[:.]?\\s*" + TOKEN, Pattern.CASE_INSENSITIVE);
    private static final Pattern RECEIPT_NUMBER = Pattern.compile(
            "\\b(?:receipt|ticket|trans(?:action)?|paragon(?:\\s+fiskalny)?|rachunek|bon)\\s*"
                    + "(?:number|no\\.?|nr\\.?|#)?\\s*[:.]?\\s*" + TOKEN,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ANY_NR = Pattern.compile(
            "\\bnr\\b(?!\\.?\\s*(?:wydr|seryjny|konta|rachunku|kasy|tel))\\s*[:.]?\\s*" + TOKEN,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SERIAL = Pattern.compile(
            "(?:numer seryjny|nr seryjny|serial(?:\\s+no\\.?|\\s+number)?|s/n)\\s*[:.]?\\s*([A-Z0-9][A-Z0-9\\-/.]{3,})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PRODUCT =
            Pattern.compile("^(?:produkt|product|nazwa produktu|towar|item)\\s*:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern WARRANTY_PERIOD = Pattern.compile(
            "(\\d{1,3})\\s*-?\\s*(miesi\\w*|mies\\.?|m-c\\w*|months?|mo\\b|lat[a]?\\b|rok\\w*|years?|yrs?)");
    private static final Pattern RATE = Pattern.compile("(\\d{1,2}(?:[.,]\\d{1,2})?)\\s?%");
    private static final Pattern POSTCODE = Pattern.compile(
            "\\b\\d{2}-\\d{3}\\b|\\b[A-Z]{1,2}\\d[A-Z\\d]? \\d[A-Z]{2}\\b|\\b\\d{3} \\d{2}\\b|\\b\\d{5}\\b");
    private static final Pattern STREET_PREFIX =
            Pattern.compile("^(?:ul|al|os|pl)\\.|\\b(?:ul|al)\\.\\s", Pattern.CASE_INSENSITIVE);
    private static final Pattern STREET = Pattern.compile(
            "\\b(?:street|st|road|rd|ave|avenue|lane|rue|strasse|straße|gatan|rynek|plac)\\b",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern ISO_DATE = Pattern.compile("(?<!\\d)(\\d{4})-(\\d{1,2})-(\\d{1,2})(?!\\d)");
    private static final Pattern NUMERIC_DATE =
            Pattern.compile("(?<![\\d/.-])(\\d{1,2})([./-])(\\d{1,2})\\2(\\d{4})(?!\\d)");
    private static final Pattern DAY_MONTH_YEAR =
            Pattern.compile("(?<!\\d)(\\d{1,2})\\.?\\s+([a-z]{3,12})\\.?,?\\s+(\\d{4})");
    private static final Pattern MONTH_DAY_YEAR = Pattern.compile("\\b([a-z]{3,12})\\.?\\s+(\\d{1,2}),?\\s+(\\d{4})");
    private static final Pattern NUMBER_LABEL_BEFORE =
            Pattern.compile("(?:\\bnr|\\bno\\.?|number|#|faktura|invoice)\\s*[:.]?\\s*$");

    private static final Map<String, Integer> MONTHS = months();

    private static final Pattern COLON = Pattern.compile(":");
    private static final Pattern WORD_END = Pattern.compile("[\\s:#]");
    private static final Pattern LABEL_END = Pattern.compile("[:\\d]");
    private static final Pattern AMOUNT_START = Pattern.compile("\\s*[\\d$£€:]");

    private static final Map<String, String> CURRENCY_CODES = Map.of(
            "pln", "PLN", "eur", "EUR", "gbp", "GBP", "usd", "USD", "sek", "SEK", "nok", "NOK", "dkk", "DKK", "czk",
            "CZK", "chf", "CHF", "huf", "HUF");
    private static final Pattern CURRENCY =
            Pattern.compile("\\b(pln|eur|gbp|usd|sek|nok|dkk|czk|chf|huf)\\b|(?<![a-z])(zl)(?![a-z])|([£€$])");

    // --- line patterns, on the line as printed ---

    private static final String NAME = "(?<name>.*?\\p{L}.*?)";
    private static final String QTY = "(?<qty>\\d{1,4}(?:[.,]\\d{1,3})?)";
    private static final String UNIT = "(?:\\s*(?:szt|kpl|pcs|pc|l|kg|m|h|godz|op)\\.?)?";
    private static final String CUR = "(?:\\s*(?:zł|zl|pln|eur|gbp|usd|sek|€|£|\\$))?";
    private static final String TAX_LETTER = "(?:\\s*[A-G])?";
    private static final String INDEX = "(?:\\d{1,3}\\.?\\s+)?";
    private static final List<Pattern> LINE_PATTERNS = List.of(
            line("^" + INDEX + NAME + "\\s+" + QTY + UNIT + "\\s*[x×*@]\\s*(?<price>" + Text.AMOUNT + ")" + CUR
                    + "(?:\\s+(?<amount>" + Text.AMOUNT + ")" + CUR + ")?" + TAX_LETTER + "$"),
            line("^" + INDEX + NAME + "\\s+" + QTY + UNIT + "\\s+(?<price>" + Text.AMOUNT + ")" + CUR + "\\s+(?<amount>"
                    + Text.AMOUNT + ")" + CUR + TAX_LETTER + "$"),
            line("^" + NAME + "\\s{2,}(?<qty>\\d{1,3})\\s{2,}(?<amount>" + Text.AMOUNT + ")" + CUR + TAX_LETTER + "$"),
            line("^(?<qty>\\d{1,3})\\s+" + NAME + "\\s{2,}(?<amount>" + Text.AMOUNT + ")" + CUR + "$"),
            line("^" + NAME + "\\s{2,}(?<amount>" + Text.AMOUNT + ")" + CUR + TAX_LETTER + "$"));

    private final List<String> lines;
    private final List<String> plain;
    private final LocalDate today;

    private ReceiptRules(String text, LocalDate today) {
        this.lines = text.lines()
                .map(line -> line.replace('\t', ' ').replace(' ', ' ').strip())
                .toList();
        this.plain = lines.stream().map(Text::plain).toList();
        this.today = today;
    }

    /** Reads what the rules can from a document's text; {@code today} bounds the dates that make sense. */
    static Fields read(String text, LocalDate today) {
        return new ReceiptRules(text, today).read();
    }

    private Fields read() {
        var taxId = taxId();
        var currency = currency();
        var total = total();
        var lines = lines(total);
        var totalFinding = total == null ? null : totalFinding(total, lines.matchesTotal());
        return new Fields(
                vendor(taxId == null ? -1 : taxId.line()),
                taxId == null ? null : taxId.finding(),
                number(),
                date(),
                totalFinding,
                currency == null && total != null ? polishCurrency() : currency,
                vat(total),
                warranty(),
                product(lines.found()),
                serial(),
                lines.result());
    }

    // --- tax id ---

    private record TaxId(Finding finding, int line) {}

    private @Nullable TaxId taxId() {
        for (int i = 0; i < lines.size(); i++) {
            var nip = NIP.matcher(plain.get(i));
            if (nip.find()) {
                var digits = nip.group(1).replaceAll("\\D", "");
                if (digits.length() == 10) {
                    var finding = nipValid(digits)
                            ? Finding.high(digits, "A Polish tax id (NIP) with a valid checksum.")
                            : Finding.low(digits, "Its checksum does not match: a digit may be misread.");
                    return new TaxId(finding, i);
                }
            }
            var vat = EU_VAT.matcher(lines.get(i).toUpperCase(Locale.ROOT));
            if (vat.find()) {
                var number = vat.group(2).replace(" ", "");
                if (Text.digits(number) >= 6) {
                    if (vat.group(1).equals("PL") && number.length() == 10) {
                        return new TaxId(
                                nipValid(number)
                                        ? Finding.high(number, "A Polish tax id (NIP) with a valid checksum.")
                                        : Finding.low(number, "Its checksum does not match: a digit may be misread."),
                                i);
                    }
                    return new TaxId(Finding.check(vat.group(1) + number, "An EU VAT number; not checked."), i);
                }
            }
        }
        return null;
    }

    static boolean nipValid(String digits) {
        if (!digits.matches("\\d{10}")) {
            return false;
        }
        int[] weights = {6, 5, 7, 2, 3, 4, 5, 6, 7};
        int sum = 0;
        for (int i = 0; i < 9; i++) {
            sum += (digits.charAt(i) - '0') * weights[i];
        }
        return sum % 11 == digits.charAt(9) - '0';
    }

    // --- vendor ---

    private @Nullable Finding vendor(int taxIdLine) {
        for (int i = 0; i < lines.size(); i++) {
            for (var label : VENDOR_LABELS) {
                if (plain.get(i).startsWith(label)) {
                    var rest = lines.get(i)
                            .substring(Math.min(label.length(), lines.get(i).length()));
                    rest = rest.replaceFirst("^[^\\p{L}\\p{N}]*", "").strip();
                    if (rest.isEmpty() && i + 1 < lines.size()) {
                        rest = lines.get(i + 1).strip();
                    }
                    if (Text.letters(rest) >= 3) {
                        return Finding.high(name(rest), "Next to “" + head(lines.get(i), COLON) + "”.");
                    }
                }
            }
        }
        if (taxIdLine > 0) {
            for (int i = taxIdLine - 1; i >= 0; i--) {
                if (couldBeName(i)) {
                    return Finding.check(name(lines.get(i)), "The name above the tax id.");
                }
            }
        }
        for (int i = 0; i < lines.size(); i++) {
            if (couldBeName(i)) {
                return Finding.check(name(lines.get(i)), "The first line of the document.");
            }
        }
        return null;
    }

    private boolean couldBeName(int i) {
        var line = lines.get(i);
        var words = plain.get(i);
        return Text.letters(line) >= 3
                && !isAddress(line)
                && HEADING.stream().noneMatch(words::startsWith)
                && !Text.containsAny(words, "paragon", "faktura", "invoice", "karta gwarancyjna", "certificate")
                && Text.amounts(line).isEmpty();
    }

    /** A street, a postcode or "45 Mill Road, Leeds"; a line with prices is never an address. */
    private static boolean isAddress(String line) {
        if (STREET_PREFIX.matcher(line).find()) {
            return true;
        }
        if (Text.digits(line) == 0 || !Text.amounts(line).isEmpty()) {
            return false;
        }
        return STREET.matcher(line).find()
                || POSTCODE.matcher(line).find()
                || (line.contains(",") && line.matches("^\\d+\\s+\\p{L}.*"));
    }

    private static String name(String text) {
        return text.replaceAll("[,;]+$", "").replaceAll("\\s{2,}", " ").strip();
    }

    // --- number ---

    private @Nullable Finding number() {
        var invoice = Text.containsAny(String.join("\n", plain), "faktura", "invoice");
        for (int i = 0; i < lines.size(); i++) {
            var token = token(INVOICE_NUMBER.matcher(lines.get(i)));
            if (token != null) {
                return Finding.high(token, "Next to “" + firstWord(lines.get(i)) + "”.");
            }
        }
        for (int i = 0; i < lines.size(); i++) {
            var token = token(LEADING_NUMBER.matcher(lines.get(i)));
            if (token != null) {
                return invoice
                        ? Finding.high(token, "The number of the invoice.")
                        : Finding.check(token, "Next to “Nr”.");
            }
        }
        for (var pattern : List.of(RECEIPT_NUMBER, ANY_NR)) {
            for (int i = 0; i < lines.size(); i++) {
                var token = token(pattern.matcher(lines.get(i)));
                if (token != null) {
                    return Finding.check(token, "Next to “" + firstWord(lines.get(i)) + "”.");
                }
            }
        }
        return null;
    }

    private @Nullable String token(Matcher matcher) {
        while (matcher.find()) {
            var token = matcher.group("token").replaceAll("[.\\-/]+$", "");
            int digits = Text.digits(token);
            // "Faktura nr 12/06/2026" is a number that looks like a date; without "nr" it is the date.
            var labelled = group(matcher, "label") != null
                    || matcher.pattern() == LEADING_NUMBER
                    || matcher.pattern() == ANY_NR;
            if (digits >= 2 && Text.letters(token) <= digits && (labelled || dateIn(Text.plain(token)) == null)) {
                return token;
            }
        }
        return null;
    }

    private static String firstWord(String line) {
        var word = head(line.strip(), WORD_END);
        return word.isEmpty() ? line.strip() : word;
    }

    // --- date ---

    private record DateFound(LocalDate date, boolean ambiguous) {}

    private @Nullable Finding date() {
        Finding labelled = null;
        int labelledRank = Integer.MAX_VALUE;
        var unlabelled = new ArrayList<DateFound>();
        for (int i = 0; i < lines.size(); i++) {
            var words = plain.get(i);
            if (Text.containsAny(words, "due date", "termin", "waznosc", "wazny do", "expir", "valid until")) {
                continue;
            }
            var found = dateIn(words);
            if (found == null) {
                continue;
            }
            int rank = Text.containsAny(words, "data sprzedazy", "date of purchase", "purchase date", "data zakupu")
                    ? 0
                    : Text.containsAny(words, "invoice date", "data wystawienia", "date", "data") ? 1 : -1;
            if (rank >= 0 && rank < labelledRank) {
                labelledRank = rank;
                var label = head(lines.get(i), LABEL_END);
                labelled = found.ambiguous()
                        ? Finding.check(found.date().toString(), "The day and the month could be the other way round.")
                        : Finding.high(found.date().toString(), "Next to “" + label + "”.");
            } else if (rank < 0) {
                unlabelled.add(found);
            }
        }
        if (labelled != null) {
            return labelled;
        }
        if (unlabelled.isEmpty()) {
            return null;
        }
        var first = unlabelled.getFirst();
        if (first.ambiguous()) {
            return Finding.check(first.date().toString(), "The day and the month could be the other way round.");
        }
        var distinct = unlabelled.stream().map(DateFound::date).distinct().count();
        return distinct == 1
                ? Finding.high(first.date().toString(), "The only date on the document.")
                : Finding.check(first.date().toString(), "The first of several dates on the document.");
    }

    /** The first sensible date in a plain line, skipping one that follows a number label ("Faktura nr 12/06/2026"). */
    private @Nullable DateFound dateIn(String words) {
        var candidates = new ArrayList<Map.Entry<Integer, DateFound>>();
        var iso = ISO_DATE.matcher(words);
        while (iso.find()) {
            add(candidates, words, iso.start(), number(iso, 1), number(iso, 2), number(iso, 3), false);
        }
        var numeric = NUMERIC_DATE.matcher(words);
        while (numeric.find()) {
            int first = number(numeric, 1);
            int second = number(numeric, 3);
            int year = number(numeric, 4);
            boolean slash = numeric.group(2).equals("/");
            if (slash && first <= 12 && second > 12) {
                add(candidates, words, numeric.start(), year, first, second, false);
            } else {
                add(candidates, words, numeric.start(), year, second, first, slash && first <= 12 && first != second);
            }
        }
        var dayMonth = DAY_MONTH_YEAR.matcher(words);
        while (dayMonth.find()) {
            var month = MONTHS.get(dayMonth.group(2));
            if (month != null) {
                add(candidates, words, dayMonth.start(), number(dayMonth, 3), month, number(dayMonth, 1), false);
            }
        }
        var monthDay = MONTH_DAY_YEAR.matcher(words);
        while (monthDay.find()) {
            var month = MONTHS.get(monthDay.group(1));
            if (month != null) {
                add(candidates, words, monthDay.start(), number(monthDay, 3), month, number(monthDay, 2), false);
            }
        }
        return candidates.stream()
                .min(Comparator.comparing(Map.Entry::getKey))
                .map(Map.Entry::getValue)
                .orElse(null);
    }

    private void add(
            List<Map.Entry<Integer, DateFound>> candidates,
            String words,
            int start,
            int year,
            int month,
            int day,
            boolean ambiguous) {
        if (NUMBER_LABEL_BEFORE.matcher(words.substring(0, start)).find()) {
            return;
        }
        try {
            var date = LocalDate.of(year, month, day);
            if (!date.isAfter(today.plusDays(1)) && date.isAfter(today.minusYears(OLDEST_YEARS))) {
                candidates.add(Map.entry(start, new DateFound(date, ambiguous)));
            }
        } catch (DateTimeException notADate) {
            // 31.02 or a month 13: not a date
        }
    }

    private static int number(Matcher matcher, int group) {
        return Integer.parseInt(matcher.group(group));
    }

    // --- currency ---

    private @Nullable Finding currency() {
        var total = totalLine();
        if (total >= 0) {
            var code = currencyIn(plain.get(total), lines.get(total));
            if (code != null) {
                return Finding.high(code, "Printed next to the total.");
            }
        }
        var counts = new java.util.HashMap<String, Integer>();
        for (int i = 0; i < lines.size(); i++) {
            var code = currencyIn(plain.get(i), lines.get(i));
            if (code != null) {
                counts.merge(code, 1, Integer::sum);
            }
        }
        return counts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(e -> Finding.check(e.getKey(), "Printed on the document, not next to the total."))
                .orElse(null);
    }

    private static @Nullable String currencyIn(String words, String line) {
        var matcher = CURRENCY.matcher(words);
        while (matcher.find()) {
            if (matcher.group(1) != null) {
                return CURRENCY_CODES.get(matcher.group(1));
            }
            if (matcher.group(2) != null && line.toLowerCase(Locale.ROOT).contains("zł")) {
                return "PLN";
            }
            if (matcher.group(3) != null) {
                return switch (matcher.group(3)) {
                    case "£" -> "GBP";
                    case "€" -> "EUR";
                    default -> "USD";
                };
            }
        }
        return null;
    }

    private @Nullable Finding polishCurrency() {
        var all = String.join("\n", plain);
        return Text.containsAny(all, "paragon fiskalny", "nip", "ptu", "faktura")
                ? Finding.check("PLN", "No currency is printed; a Polish document is in złoty.")
                : null;
    }

    // --- total ---

    private record Total(BigDecimal amount, int line) {}

    private int totalLine() {
        var total = total();
        return total == null ? -1 : total.line();
    }

    private @Nullable Total total() {
        Total best = null;
        int bestRank = Integer.MAX_VALUE;
        for (int i = 0; i < lines.size(); i++) {
            var words = plain.get(i);
            if (Text.containsAny(words, NOT_TOTAL.toArray(String[]::new))) {
                continue;
            }
            int rank = Text.containsAny(words, TOTAL_STRONG.toArray(String[]::new))
                    ? 0
                    : (words.matches(".*\\b(suma|total|razem)\\b.*") ? 1 : -1);
            var amount = Text.lastAmount(lines.get(i));
            if (rank >= 0 && amount != null && amount.value().signum() > 0 && rank < bestRank) {
                best = new Total(amount.value(), i);
                bestRank = rank;
            }
        }
        return best;
    }

    private Finding totalFinding(Total total, boolean linesMatch) {
        var value = Text.format(total.amount());
        if (linesMatch) {
            return Finding.high(value, "The lines add up to this total.");
        }
        for (int i = 0; i < lines.size(); i++) {
            var paid = Text.lastAmount(lines.get(i));
            if (i != total.line()
                    && paid != null
                    && Text.containsAny(plain.get(i), PAID.toArray(String[]::new))
                    && Text.same(paid.value(), total.amount())) {
                return Finding.high(value, "The same amount was paid.");
            }
        }
        return Finding.check(value, "Next to “" + firstWords(lines.get(total.line())) + "”.");
    }

    private static String firstWords(String line) {
        var cut = head(line, AMOUNT_START);
        return cut.isEmpty() ? line.strip() : cut;
    }

    private @Nullable BigDecimal subtotal() {
        for (int i = 0; i < lines.size(); i++) {
            if (Text.containsAny(plain.get(i), SUBTOTAL.toArray(String[]::new))) {
                var amount = Text.lastAmount(lines.get(i));
                if (amount != null) {
                    return amount.value();
                }
            }
        }
        return null;
    }

    // --- VAT ---

    private @Nullable Finding vat(@Nullable Total total) {
        for (int i = 0; i < lines.size(); i++) {
            if (Text.containsAny(plain.get(i), VAT_SUM.toArray(String[]::new))) {
                var amount = Text.lastAmount(lines.get(i));
                if (amount != null && (total == null || amount.value().compareTo(total.amount()) < 0)) {
                    return Finding.high(Text.format(amount.value()), "Next to “" + firstWords(lines.get(i)) + "”.");
                }
            }
        }
        var sum = BigDecimal.ZERO;
        var consistent = true;
        var found = 0;
        var subtotal = subtotal();
        for (int i = 0; i < lines.size(); i++) {
            var words = plain.get(i);
            if (!words.matches(".*\\b(vat|ptu|tax|podatek)\\b.*")
                    || Text.containsAny(words, NOT_VAT.toArray(String[]::new))) {
                continue;
            }
            var amount = Text.lastAmount(lines.get(i));
            if (amount == null || (total != null && amount.value().compareTo(total.amount()) >= 0)) {
                continue;
            }
            sum = sum.add(amount.value());
            found++;
            var rate = RATE.matcher(words);
            consistent &= rate.find()
                    && fits(amount.value(), new BigDecimal(rate.group(1).replace(',', '.')), total, subtotal);
        }
        if (found == 0) {
            return null;
        }
        return consistent
                ? Finding.high(Text.format(sum), "It matches the rate printed next to it.")
                : Finding.check(Text.format(sum), "Found next to “VAT” or “PTU”; not checked against a rate.");
    }

    /** The tax at {@code rate} % of the total (gross) or of the subtotal (net) is this amount. */
    private static boolean fits(BigDecimal tax, BigDecimal rate, @Nullable Total total, @Nullable BigDecimal net) {
        var hundred = new BigDecimal(100);
        if (total != null) {
            var fromGross = total.amount().multiply(rate).divide(hundred.add(rate), 2, RoundingMode.HALF_UP);
            if (Text.same(fromGross, tax)) {
                return true;
            }
        }
        if (net != null) {
            return Text.same(net.multiply(rate).divide(hundred, 2, RoundingMode.HALF_UP), tax);
        }
        return false;
    }

    // --- lines ---

    private record Bought(
            String name,
            @Nullable BigDecimal quantity,
            @Nullable BigDecimal price,
            BigDecimal amount) {}

    private record LinesFound(Lines result, List<Bought> found, boolean matchesTotal) {}

    private LinesFound lines(@Nullable Total total) {
        var bought = new ArrayList<Bought>();
        var discounts = BigDecimal.ZERO;
        for (int i = 0; i < lines.size(); i++) {
            var words = plain.get(i);
            if (Text.containsAny(words, DISCOUNT.toArray(String[]::new))) {
                var amount = Text.lastAmount(lines.get(i));
                if (amount != null) {
                    discounts = discounts.subtract(amount.value().abs());
                }
                continue;
            }
            if (NOT_A_LINE_WORDS.matcher(words).find()
                    || isAddress(lines.get(i))
                    || (total != null && i >= total.line() && !bought.isEmpty())) {
                continue;
            }
            var line = bought(lines.get(i));
            if (line != null) {
                bought.add(line);
            }
        }
        if (bought.isEmpty()) {
            return new LinesFound(Lines.none(), bought, false);
        }
        var sum = bought.stream()
                .map(Bought::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .add(discounts);
        var items = bought.stream()
                .map(b -> new Line(
                        b.name(),
                        b.quantity() == null
                                ? null
                                : b.quantity().stripTrailingZeros().toPlainString(),
                        b.price() == null ? null : Text.format(b.price()),
                        Text.format(b.amount())))
                .toList();
        if (total != null && Text.same(sum, total.amount())) {
            return new LinesFound(
                    new Lines(items, Confidence.HIGH, Source.RULES, "The lines add up to the total."), bought, true);
        }
        var subtotal = subtotal();
        if (subtotal != null && Text.same(sum, subtotal)) {
            return new LinesFound(
                    new Lines(items, Confidence.HIGH, Source.RULES, "The lines add up to the subtotal."),
                    bought,
                    false);
        }
        var reason = total == null
                ? "No total was found to check them against."
                : "They add up to " + Text.format(sum) + ", not to the total.";
        return new LinesFound(new Lines(items, Confidence.CHECK, Source.RULES, reason), bought, false);
    }

    private static @Nullable Bought bought(String line) {
        for (var pattern : LINE_PATTERNS) {
            var matcher = pattern.matcher(line);
            if (!matcher.matches()) {
                continue;
            }
            var name = name(matcher.group("name"));
            if (Text.letters(name) < 2 || name.matches(".*\\d{1,2}:\\d{2}.*")) {
                continue;
            }
            var quantity = group(matcher, "qty") == null ? null : quantity(matcher.group("qty"));
            var price = group(matcher, "price") == null ? null : Text.amount(matcher.group("price"));
            var printed = group(matcher, "amount") == null ? null : Text.amount(matcher.group("amount"));
            BigDecimal amount;
            if (printed != null) {
                amount = printed;
            } else if (price != null) {
                amount = price.multiply(quantity == null ? BigDecimal.ONE : quantity)
                        .setScale(2, RoundingMode.HALF_UP);
            } else {
                continue;
            }
            if (amount.signum() <= 0) {
                continue;
            }
            return new Bought(name, quantity, price, amount);
        }
        return null;
    }

    private static @Nullable String group(Matcher matcher, String name) {
        try {
            return matcher.group(name);
        } catch (IllegalArgumentException notInThisPattern) {
            return null;
        }
    }

    private static BigDecimal quantity(String printed) {
        return new BigDecimal(printed.replace(',', '.'));
    }

    // --- product, serial number, warranty ---

    private @Nullable Finding product(List<Bought> bought) {
        for (var line : lines) {
            var matcher = PRODUCT.matcher(line);
            if (matcher.matches()) {
                return Finding.high(name(matcher.group(1)), "Next to “" + head(line, COLON) + "”.");
            }
        }
        return bought.stream()
                .max(Comparator.comparing(Bought::amount))
                .map(b -> Finding.check(b.name(), bought.size() == 1 ? "The only line." : "The most expensive line."))
                .orElse(null);
    }

    private @Nullable Finding serial() {
        for (var line : lines) {
            var matcher = SERIAL.matcher(line);
            if (matcher.find() && Text.digits(matcher.group(1)) >= 2) {
                return Finding.high(matcher.group(1).replaceAll("[.]+$", ""), "Next to “" + head(line, COLON) + "”.");
            }
        }
        return null;
    }

    private @Nullable Finding warranty() {
        for (int i = 0; i < lines.size(); i++) {
            var words = plain.get(i);
            if (!Text.containsAny(words, "gwarancj", "warranty", "rekojmi", "guarantee")) {
                continue;
            }
            var matcher = WARRANTY_PERIOD.matcher(words);
            if (matcher.find()) {
                int count = Integer.parseInt(matcher.group(1));
                var unit = matcher.group(2);
                int months =
                        unit.startsWith("lat") || unit.startsWith("rok") || unit.startsWith("y") ? count * 12 : count;
                if (months > 0 && months <= 600) {
                    return Finding.high(
                            Integer.toString(months), "From “" + lines.get(i).strip() + "”.");
                }
            }
        }
        return null;
    }

    /** The text before the first {@code stop}, stripped. */
    private static String head(String line, Pattern stop) {
        var matcher = stop.matcher(line);
        return (matcher.find() ? line.substring(0, matcher.start()) : line).strip();
    }

    // --- tables ---

    private static Pattern line(String regex) {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    private static Map<String, Integer> months() {
        var months = new java.util.HashMap<String, Integer>();
        String[][] names = {
            {"jan", "january", "stycznia", "styczen", "sty"},
            {"feb", "february", "lutego", "luty", "lut"},
            {"mar", "march", "marca", "marzec"},
            {"apr", "april", "kwietnia", "kwiecien", "kwi"},
            {"may", "maja", "maj"},
            {"jun", "june", "czerwca", "czerwiec", "cze"},
            {"jul", "july", "lipca", "lipiec", "lip"},
            {"aug", "august", "sierpnia", "sierpien", "sie"},
            {"sep", "sept", "september", "wrzesnia", "wrzesien", "wrz"},
            {"oct", "october", "pazdziernika", "pazdziernik", "paz"},
            {"nov", "november", "listopada", "listopad", "lis"},
            {"dec", "december", "grudnia", "grudzien", "gru"}
        };
        for (int month = 0; month < names.length; month++) {
            for (var name : names[month]) {
                months.put(name, month + 1);
            }
        }
        return Map.copyOf(months);
    }
}
