package pl.damreboot.ownledger.exports.internal;

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfDate;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import pl.damreboot.ownledger.items.api.ItemRecords.ItemRecord;
import pl.damreboot.ownledger.items.api.ItemRecords.Spent;
import pl.damreboot.ownledger.warranties.api.CoverageKind;
import pl.damreboot.ownledger.warranties.api.ItemCoverages.ItemCoverage;

/**
 * The PDF summary of a claim or a sale: a page per item with its purchase, serial number, warranties and where each
 * stands on the day of the export, its service history and (for a sale) its value today, and the files in the ZIP.
 * Liberation Sans is embedded, so Polish letters print; the creation date is the day of the export, so the same bundle
 * always gives the same text.
 */
final class SummaryPdf {

    private static final Color INK = new Color(0x22, 0x20, 0x1d);
    private static final Color MUTED = new Color(0x6b, 0x65, 0x5c);
    private static final Color BRONZE = new Color(0x8a, 0x5a, 0x2b);
    private static final Color RULE = new Color(0xd9, 0xd3, 0xc9);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final Font title;
    private final Font heading;
    private final Font body;
    private final Font bold;
    private final Font small;

    private SummaryPdf() {
        var regular = font("liberation/LiberationSans-Regular.ttf");
        var strong = font("liberation/LiberationSans-Bold.ttf");
        this.title = new Font(strong, 20, Font.NORMAL, INK);
        this.heading = new Font(strong, 13, Font.NORMAL, BRONZE);
        this.body = new Font(regular, 10, Font.NORMAL, INK);
        this.bold = new Font(strong, 10, Font.NORMAL, INK);
        this.small = new Font(regular, 8.5f, Font.NORMAL, MUTED);
    }

    /** Writes the summary of the bundle to {@code out}, which stays open. */
    static void write(Bundle bundle, OutputStream out) {
        new SummaryPdf().render(bundle, out);
    }

    private void render(Bundle bundle, OutputStream out) {
        var document = new Document(PageSize.A4, 48, 48, 54, 54);
        var writer = PdfWriter.getInstance(document, new NonClosing(out));
        writer.setCloseStream(false);
        document.addTitle(heading(bundle.purpose()));
        document.addCreator("OwnLedger");
        document.addProducer("OwnLedger");
        var calendar = new GregorianCalendar(TimeZone.getTimeZone(ZoneOffset.UTC));
        calendar.clear();
        calendar.set(
                bundle.today().getYear(),
                bundle.today().getMonthValue() - 1,
                bundle.today().getDayOfMonth());
        document.addCreationDate(new PdfDate(calendar));
        document.open();
        document.add(new Paragraph(heading(bundle.purpose()), title));
        document.add(new Paragraph(
                "Made with OwnLedger on " + DAY.format(bundle.today()) + ". " + lead(bundle.purpose()), small));
        var first = true;
        for (var item : bundle.items()) {
            if (!first) {
                document.newPage();
            }
            first = false;
            item(document, bundle, item);
        }
        files(document, bundle);
        document.close();
    }

    private void item(Document document, Bundle bundle, ItemRecord item) {
        var name = new Paragraph(item.name(), heading);
        name.setSpacingBefore(18);
        name.setSpacingAfter(6);
        document.add(name);

        var facts = table(new float[] {1.2f, 3f});
        row(facts, "Kind", words(item.category()));
        row(facts, "Bought on", DAY.format(item.purchasedOn()));
        row(facts, "Price", money(item.price(), item.currency()));
        row(facts, "Serial number", item.serialNumber() != null ? item.serialNumber() : "not recorded");
        row(facts, "Proof of purchase", fileName(bundle, item.documentId(), "not attached"));
        if (bundle.purpose() == Purpose.SALE) {
            row(facts, "Paid in all", money(item.paid(), item.currency()) + " (purchase, upgrades and care)");
            row(facts, "Value today", money(item.value(), item.currency()) + " (estimated from its depreciation)");
        }
        if (item.disposedOn() != null) {
            row(
                    facts,
                    "Sold on",
                    DAY.format(item.disposedOn())
                            + (item.salePrice() != null ? " for " + money(item.salePrice(), item.currency()) : ""));
        }
        if (item.notes() != null && !item.notes().isBlank()) {
            row(facts, "Notes", item.notes());
        }
        document.add(facts);

        coverages(document, bundle, bundle.coveragesOf(item.id()));
        expenses(document, bundle, item);
    }

    private void coverages(Document document, Bundle bundle, List<ItemCoverage> coverages) {
        document.add(section("Warranty and dates"));
        if (coverages.isEmpty()) {
            document.add(new Paragraph("No warranty or other date is recorded for this item.", body));
            return;
        }
        var table = table(new float[] {1.3f, 2.2f, 2.2f, 1.8f});
        header(table, "Kind", "Covers", "Period", "On " + DAY.format(bundle.today()));
        for (var c : coverages) {
            var what = new StringBuilder(c.title());
            if (c.provider() != null) {
                what.append("\nby ").append(c.provider());
            }
            if (c.notes() != null && !c.notes().isBlank()) {
                what.append('\n').append(c.notes());
            }
            var file = bundle.file(c.documentId());
            if (file != null) {
                what.append("\nTerms: ").append(file.path());
            }
            cells(
                    table,
                    label(c.kind()),
                    what.toString(),
                    DAY.format(c.startsOn()) + " to " + DAY.format(c.endsOn()),
                    standing(c, bundle.today()));
        }
        document.add(table);
    }

    private void expenses(Document document, Bundle bundle, ItemRecord item) {
        document.add(section(bundle.purpose() == Purpose.SALE ? "Care and upgrades" : "Service history"));
        if (item.expenses().isEmpty()) {
            document.add(new Paragraph("Nothing has been spent on it since the purchase.", body));
            return;
        }
        var table = table(new float[] {1.2f, 1.2f, 3f, 1.3f});
        header(table, "Date", "Kind", "What", "Amount");
        for (Spent e : item.expenses()) {
            var file = bundle.file(e.documentId());
            cells(
                    table,
                    DAY.format(e.spentOn()),
                    words(e.category()),
                    e.description() + (file != null ? "\n" + file.path() : ""),
                    money(e.amount(), item.currency()));
        }
        document.add(table);
    }

    private void files(Document document, Bundle bundle) {
        var title = section("Files in this export");
        title.setSpacingBefore(22);
        document.add(title);
        if (bundle.files().isEmpty()) {
            document.add(new Paragraph("No receipt or document is linked to these items.", body));
            return;
        }
        var table = table(new float[] {3f, 2.5f, 1f});
        header(table, "File", "Document", "Size");
        for (var f : bundle.files()) {
            cells(table, f.path(), f.title(), size(f.sizeBytes()));
        }
        document.add(table);
    }

    // --- words ---

    static String heading(Purpose purpose) {
        return purpose == Purpose.CLAIM ? "Warranty claim" : "Item history for a sale";
    }

    private static String lead(Purpose purpose) {
        return purpose == Purpose.CLAIM
                ? "The proof of purchase, serial numbers and warranty terms of the items below; the files are in the"
                        + " same ZIP."
                : "What the items below cost, the care they had and the warranty they still carry; the receipts are in"
                        + " the same ZIP.";
    }

    static String label(CoverageKind kind) {
        return switch (kind) {
            case WARRANTY -> "Warranty";
            case STATUTORY -> "Statutory warranty";
            case INSURANCE -> "Insurance";
            case INSPECTION -> "Inspection";
            case SERVICE -> "Service";
        };
    }

    /** Where a coverage stands on a day: not begun, so many days left, ends today, or ended so long ago. */
    static String standing(ItemCoverage coverage, LocalDate today) {
        if (today.isBefore(coverage.startsOn())) {
            return "starts in " + days(ChronoUnit.DAYS.between(today, coverage.startsOn()));
        }
        var left = ChronoUnit.DAYS.between(today, coverage.endsOn());
        if (left > 0) {
            return "valid, " + days(left) + " left";
        }
        return left == 0 ? "valid, ends today" : "ended " + days(-left) + " ago";
    }

    private static String days(long n) {
        return n == 1 ? "1 day" : n + " days";
    }

    /** {@code CONSUMER_ELECTRONICS} as "Consumer electronics". */
    static String words(String constant) {
        var lower = constant.toLowerCase(Locale.ROOT).replace('_', ' ');
        return lower.isEmpty() ? lower : Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    /** {@code PLN 1,299.00}, as the web app shows money. */
    static String money(BigDecimal amount, String currency) {
        var format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.ENGLISH));
        return currency + " " + format.format(amount.setScale(2, RoundingMode.HALF_EVEN));
    }

    static String size(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return Math.round(bytes / 1024.0) + " KB";
        }
        return String.format(Locale.ENGLISH, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private static String fileName(Bundle bundle, @Nullable UUID id, String otherwise) {
        var file = bundle.file(id);
        return file == null ? otherwise : file.title() + " (" + file.path() + ")";
    }

    // --- layout ---

    private Paragraph section(String text) {
        var paragraph = new Paragraph(text, bold);
        paragraph.setSpacingBefore(14);
        paragraph.setSpacingAfter(5);
        return paragraph;
    }

    private static PdfPTable table(float[] widths) {
        var table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        table.setHorizontalAlignment(Element.ALIGN_LEFT);
        return table;
    }

    private void row(PdfPTable table, String name, String value) {
        table.addCell(cell(name, small));
        table.addCell(cell(value, body));
    }

    private void header(PdfPTable table, String... names) {
        for (var name : names) {
            var cell = cell(name, small);
            cell.setBorder(Rectangle.BOTTOM);
            cell.setBorderColor(BRONZE);
            table.addCell(cell);
        }
    }

    private void cells(PdfPTable table, String... values) {
        for (var value : values) {
            table.addCell(cell(value, body));
        }
    }

    private static PdfPCell cell(String text, Font font) {
        var cell = new PdfPCell(new Phrase(new Chunk(text, font)));
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(RULE);
        cell.setPaddingTop(4);
        cell.setPaddingBottom(6);
        return cell;
    }

    private static BaseFont font(String resource) {
        try (var in = SummaryPdf.class.getClassLoader().getResourceAsStream(resource)) {
            var bytes = Objects.requireNonNull(in, resource).readAllBytes();
            return BaseFont.createFont(resource, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, bytes, null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The PDF writer closes its stream; the ZIP entry it writes into must stay open. */
    private static final class NonClosing extends java.io.FilterOutputStream {

        NonClosing(OutputStream out) {
            super(out);
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            out.write(b, off, len);
        }

        @Override
        public void close() throws IOException {
            out.flush();
        }
    }
}
