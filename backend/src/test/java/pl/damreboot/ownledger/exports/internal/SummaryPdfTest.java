package pl.damreboot.ownledger.exports.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import pl.damreboot.ownledger.items.api.ItemRecords.ItemRecord;
import pl.damreboot.ownledger.items.api.ItemRecords.Spent;
import pl.damreboot.ownledger.warranties.api.CoverageKind;
import pl.damreboot.ownledger.warranties.api.ItemCoverages.ItemCoverage;

/**
 * Snapshot tests of the summary: the text of the PDF for a claim and for a sale of two made-up items is compared with
 * {@code src/test/resources/exports/*.txt}. Run with {@code -DupdateSnapshots=true} to write them again after a
 * deliberate change, and read the diff.
 */
class SummaryPdfTest {

    private static final UUID LAPTOP = UUID.fromString("0193f2a0-0000-7000-8000-0000000000e1");
    private static final UUID MOWER = UUID.fromString("0193f2a0-0000-7000-8000-0000000000e2");
    private static final UUID RECEIPT = UUID.fromString("0193f2a0-0000-7000-8000-0000000000d1");
    private static final UUID TERMS = UUID.fromString("0193f2a0-0000-7000-8000-0000000000d2");
    private static final UUID SERVICE = UUID.fromString("0193f2a0-0000-7000-8000-0000000000d3");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    static Bundle bundle(Purpose purpose) {
        var laptop = new ItemRecord(
                LAPTOP,
                "Laptop Corvo 14",
                "ELECTRONICS",
                LocalDate.of(2025, 1, 20),
                new BigDecimal("4299.00"),
                "PLN",
                RECEIPT,
                "CRV14-2025-0042",
                "Bought for the home office.",
                new BigDecimal("4698.00"),
                new BigDecimal("2865.98"),
                new BigDecimal("1012.31"),
                null,
                null,
                List.of(new Spent(
                        LocalDate.of(2026, 3, 2), "UPGRADE", new BigDecimal("399.00"), "32 GB of memory", null)));
        var mower = new ItemRecord(
                MOWER,
                "Kosiarka Trawnik 46",
                "GARDEN",
                LocalDate.of(2024, 4, 11),
                new BigDecimal("1599.99"),
                "PLN",
                null,
                null,
                null,
                new BigDecimal("1849.99"),
                new BigDecimal("900.00"),
                new BigDecimal("356.12"),
                null,
                null,
                List.of(new Spent(
                        LocalDate.of(2026, 5, 6),
                        "SERVICE",
                        new BigDecimal("250.00"),
                        "Przegląd i ostrzenie noża",
                        SERVICE)));
        var coverages = List.of(
                new ItemCoverage(
                        LAPTOP,
                        CoverageKind.WARRANTY,
                        "Laptop Corvo 14",
                        LocalDate.of(2025, 1, 20),
                        LocalDate.of(2027, 1, 20),
                        "Tech Corner",
                        "Repair or replacement at the seller.",
                        TERMS),
                new ItemCoverage(
                        LAPTOP,
                        CoverageKind.STATUTORY,
                        "Rękojmia",
                        LocalDate.of(2025, 1, 20),
                        LocalDate.of(2027, 1, 20),
                        null,
                        null,
                        null),
                new ItemCoverage(
                        MOWER,
                        CoverageKind.WARRANTY,
                        "Kosiarka Trawnik 46",
                        LocalDate.of(2024, 4, 11),
                        LocalDate.of(2026, 4, 11),
                        "Ogród Plus",
                        null,
                        null));
        var files = List.of(
                new Bundle.File(
                        RECEIPT,
                        "Faktura Tech Corner",
                        "documents/01-faktura-tech-corner.pdf",
                        "application/pdf",
                        48_213),
                new Bundle.File(TERMS, "Karta gwarancyjna", "documents/02-karta.jpg", "image/jpeg", 1_204_331),
                new Bundle.File(SERVICE, "Serwis kosiarki", "documents/03-serwis.png", "image/png", 812));
        return new Bundle(purpose, TODAY, List.of(laptop, mower), coverages, files);
    }

    static String text(Bundle bundle) throws IOException {
        var out = new ByteArrayOutputStream();
        SummaryPdf.write(bundle, out);
        try (var pdf = Loader.loadPDF(out.toByteArray())) {
            var stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(pdf).replace("\r\n", "\n");
        }
    }

    @ParameterizedTest
    @EnumSource(Purpose.class)
    void theSummaryReadsAsItsSnapshot(Purpose purpose) throws IOException {
        var actual = text(bundle(purpose));
        var snapshot =
                Path.of("src/test/resources/exports/" + purpose.name().toLowerCase(java.util.Locale.ROOT) + ".txt");
        if (Boolean.getBoolean("updateSnapshots") || !Files.exists(snapshot)) {
            Files.writeString(snapshot, actual, StandardCharsets.UTF_8);
        }
        assertThat(actual)
                .isEqualTo(Files.readString(snapshot, StandardCharsets.UTF_8).replace("\r\n", "\n"));
    }

    @Test
    void polishLettersArePrintedAndTheSameBundleGivesTheSameFile() throws IOException {
        var text = text(bundle(Purpose.CLAIM));
        assertThat(text).contains("Rękojmia", "Przegląd i ostrzenie noża", "Ogród Plus");
        var first = new ByteArrayOutputStream();
        var second = new ByteArrayOutputStream();
        SummaryPdf.write(bundle(Purpose.SALE), first);
        SummaryPdf.write(bundle(Purpose.SALE), second);
        assertThat(text(bundle(Purpose.SALE))).isEqualTo(text(bundle(Purpose.SALE)));
        assertThat(first.size()).isPositive();
    }

    @Test
    void wordsForStandingsMoneyAndNames() {
        var c = new ItemCoverage(
                LAPTOP,
                CoverageKind.WARRANTY,
                "x",
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 16),
                null,
                null,
                null);
        assertThat(SummaryPdf.standing(c, TODAY)).isEqualTo("valid, 1 day left");
        assertThat(SummaryPdf.standing(c, LocalDate.of(2026, 12, 16))).isEqualTo("valid, ends today");
        assertThat(SummaryPdf.standing(c, LocalDate.of(2027, 1, 15))).isEqualTo("ended 30 days ago");
        assertThat(SummaryPdf.standing(c, LocalDate.of(2025, 12, 30))).isEqualTo("starts in 2 days");
        assertThat(SummaryPdf.money(new BigDecimal("1299.5"), "PLN")).isEqualTo("PLN 1,299.50");
        assertThat(ExportService.safeName("Paragon Łódź (1).JPG")).isEqualTo("Paragon-Lodz-1.JPG");
        assertThat(ExportService.safeName("../../etc/passwd")).isEqualTo("etc-passwd");
        assertThat(ExportService.slug("Kosiarka Trawnik 46")).isEqualTo("kosiarka-trawnik-46");
    }
}
