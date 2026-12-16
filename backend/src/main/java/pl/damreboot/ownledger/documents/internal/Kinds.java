package pl.damreboot.ownledger.documents.internal;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * What kind of document a text is, from the first words on it that name one: a warranty card, an invoice, a receipt or
 * a manual, in Polish or English. Used once, when a new document is first read and nobody has filed it yet.
 */
final class Kinds {

    /** The top of the page says what it is; further down an invoice may mention a receipt and the other way round. */
    private static final int HEAD = 1_500;

    private record Rule(Document.Kind kind, Pattern words) {}

    /** The kind named first on the page wins: a receipt may promise a "limited warranty" at its foot. */
    private static final List<Rule> RULES = List.of(
            new Rule(
                    Document.Kind.WARRANTY,
                    Pattern.compile("karta gwarancyjna|certyfikat gwarancyjny|dokument gwarancyjny"
                            + "|warranty (certificate|card)|limited warranty|certificate of warranty")),
            new Rule(Document.Kind.INVOICE, Pattern.compile("\\bfaktura\\b|\\binvoice\\b|\\brachunek nr")),
            new Rule(
                    Document.Kind.MANUAL,
                    Pattern.compile("instrukcja obs[lł]ugi|user manual|owner'?s manual|instruction manual|user guide")),
            new Rule(
                    Document.Kind.RECEIPT,
                    Pattern.compile("paragon|\\breceipt\\b|\\bticket\\b|kasa fiskalna|\\bsuma pln\\b|\\btotal\\b")));

    private Kinds() {}

    /** The kind the text reads as, or null when it says nothing clear. */
    static Document.@Nullable Kind guess(@Nullable String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        var head = text.substring(0, Math.min(text.length(), HEAD)).toLowerCase(Locale.ROOT);
        Document.Kind first = null;
        var at = Integer.MAX_VALUE;
        for (var rule : RULES) {
            var matcher = rule.words().matcher(head);
            if (matcher.find() && matcher.start() < at) {
                at = matcher.start();
                first = rule.kind();
            }
        }
        return first;
    }
}
