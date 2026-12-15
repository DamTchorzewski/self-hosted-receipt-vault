package pl.damreboot.ownledger.items.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import pl.damreboot.ownledger.items.internal.Ownership.Cost;
import pl.damreboot.ownledger.items.internal.Ownership.Owned;

/** Worked examples, each written out by hand in its comment first. */
class OwnershipTest {

    private static BigDecimal pln(String amount) {
        return new BigDecimal(amount);
    }

    @Nested
    class Depreciating {

        @Test
        void straightLineLosesTheSameEachMonthDownToTheResidual() {
            // 6000 bought, 600 left after 36 months: (6000 - 600) / 36 = 150 a month.
            var line = new Depreciation.StraightLine(36, pln("600"));
            assertThat(line.valueAfter(pln("6000"), BigDecimal.ZERO)).isEqualByComparingTo("6000.00");
            assertThat(line.valueAfter(pln("6000"), BigDecimal.valueOf(18))).isEqualByComparingTo("3300.00");
            assertThat(line.valueAfter(pln("6000"), BigDecimal.valueOf(36))).isEqualByComparingTo("600.00");
            assertThat(line.valueAfter(pln("6000"), BigDecimal.valueOf(60))).isEqualByComparingTo("600.00");
        }

        @Test
        void decliningBalanceLosesAShareOfWhatIsLeftEachYear() {
            // 80 000, 15 % a year: 80 000 × 0.85 = 68 000, × 0.85 = 57 800; half a year: 80 000 × √0.85.
            var declining = new Depreciation.DecliningBalance(pln("15"), BigDecimal.ZERO);
            assertThat(declining.valueAfter(pln("80000"), BigDecimal.valueOf(12)))
                    .isEqualByComparingTo("68000.00");
            assertThat(declining.valueAfter(pln("80000"), BigDecimal.valueOf(24)))
                    .isEqualByComparingTo("57800.00");
            assertThat(declining.valueAfter(pln("80000"), BigDecimal.valueOf(6)))
                    .isEqualByComparingTo("73756.36");
        }

        @Test
        void decliningBalanceStopsAtTheResidual() {
            // 1000 at 50 % a year: 500, 250, 125… but never below 200.
            var declining = new Depreciation.DecliningBalance(pln("50"), pln("200"));
            assertThat(declining.valueAfter(pln("1000"), BigDecimal.valueOf(24)))
                    .isEqualByComparingTo("250.00");
            assertThat(declining.valueAfter(pln("1000"), BigDecimal.valueOf(36)))
                    .isEqualByComparingTo("200.00");
        }

        @Test
        void aResidualAboveThePriceKeepsThePrice() {
            assertThat(new Depreciation.StraightLine(12, pln("500")).valueAfter(pln("300"), BigDecimal.TEN))
                    .isEqualByComparingTo("300.00");
        }

        @Test
        void monthsAreCalendarMonthsPlusTheShareOfTheMonthBegun() {
            assertThat(Depreciation.monthsBetween(LocalDate.of(2024, 1, 15), LocalDate.of(2025, 7, 15)))
                    .isEqualByComparingTo("18");
            // 15 January to 30 January: 15 of January's 31 days.
            assertThat(Depreciation.monthsBetween(LocalDate.of(2024, 1, 15), LocalDate.of(2024, 1, 30)))
                    .isEqualByComparingTo(BigDecimal.valueOf(15).divide(BigDecimal.valueOf(31), Depreciation.MATH));
            assertThat(Depreciation.monthsBetween(LocalDate.of(2024, 3, 1), LocalDate.of(2024, 2, 1)))
                    .isZero();
        }
    }

    @Nested
    class CostOfOwning {

        private final Owned laptop = new Owned(
                pln("6000"), LocalDate.of(2024, 1, 15), new Depreciation.StraightLine(36, pln("600")), null, null);
        private final List<Cost> costs = List.of(
                new Cost(LocalDate.of(2024, 6, 2), ExpenseCategory.UPGRADE, pln("400")),
                new Cost(LocalDate.of(2025, 2, 10), ExpenseCategory.PARTS, pln("350")),
                new Cost(LocalDate.of(2025, 3, 1), ExpenseCategory.SERVICE, pln("150")));

        @Test
        void aLaptopAfterEighteenMonths() {
            // Paid 6000 + 400 + 350 + 150 = 6900; worth 3300 after 18 months; cost 3600 = 200 a month, 2400 a year.
            var result = Ownership.of(laptop, costs, LocalDate.of(2025, 7, 15));

            assertThat(result.purchase()).isEqualByComparingTo("6000");
            assertThat(result.upgrades()).isEqualByComparingTo("400");
            assertThat(result.care()).isEqualByComparingTo("500");
            assertThat(result.paid()).isEqualByComparingTo("6900");
            assertThat(result.value()).isEqualByComparingTo("3300");
            assertThat(result.costOfOwning()).isEqualByComparingTo("3600");
            assertThat(result.months()).isEqualByComparingTo("18");
            assertThat(result.perMonth()).isEqualByComparingTo("200");
            assertThat(result.perYear()).isEqualByComparingTo("2400");
            assertThat(result.byCategory().get(ExpenseCategory.PARTS)).isEqualByComparingTo("350");
            assertThat(result.byCategory().get(ExpenseCategory.INSURANCE)).isZero();
        }

        @Test
        void aSoldItemIsWorthWhatItWasSoldFor() {
            // Sold on 2025-01-15 (12 months) for 4000: cost 6000 + 400 − 4000 = 2400 = 200 a month; later costs
            // still count, the months stop at the sale.
            var sold = new Owned(
                    laptop.price(),
                    laptop.purchasedOn(),
                    laptop.depreciation(),
                    LocalDate.of(2025, 1, 15),
                    pln("4000"));
            var result = Ownership.of(sold, costs.subList(0, 1), LocalDate.of(2026, 1, 1));

            assertThat(result.value()).isEqualByComparingTo("4000");
            assertThat(result.months()).isEqualByComparingTo("12");
            assertThat(result.perMonth()).isEqualByComparingTo("200");
        }

        @Test
        void anItemThatKeepsItsValueCostsOnlyItsExpenses() {
            // A watch for 2000, serviced for 300, kept 30 months: 300 / 30 = 10 a month.
            var watch = new Owned(pln("2000"), LocalDate.of(2023, 1, 1), new Depreciation.None(), null, null);
            var result = Ownership.of(
                    watch,
                    List.of(new Cost(LocalDate.of(2024, 5, 5), ExpenseCategory.SERVICE, pln("300"))),
                    LocalDate.of(2025, 7, 1));

            assertThat(result.value()).isEqualByComparingTo("2000");
            assertThat(result.perMonth()).isEqualByComparingTo("10");
        }

        @Test
        void aFirstMonthCountsAsAWholeMonth() {
            // Bought 10 days ago for 1200 and worth 1200 − 1100 × (10/31) / 12 … the cost is divided by one month.
            var phone = new Owned(
                    pln("1200"), LocalDate.of(2026, 12, 1), new Depreciation.StraightLine(12, pln("100")), null, null);
            var result = Ownership.of(phone, List.of(), LocalDate.of(2026, 12, 11));

            assertThat(result.perMonth()).isEqualByComparingTo(result.costOfOwning());
        }
    }

    @Nested
    class OverTime {

        @Test
        void theCurveRunsToTheEndOfLifeOneMonthAtATime() {
            var laptop = new Owned(
                    pln("6000"), LocalDate.of(2024, 1, 15), new Depreciation.StraightLine(36, pln("600")), null, null);
            var curve = Ownership.curve(laptop, LocalDate.of(2025, 1, 1));

            assertThat(curve).hasSize(37);
            assertThat(curve.getFirst().value()).isEqualByComparingTo("6000");
            assertThat(curve.get(18).on()).isEqualTo(LocalDate.of(2025, 7, 15));
            assertThat(curve.get(18).value()).isEqualByComparingTo("3300");
            assertThat(curve.getLast().value()).isEqualByComparingTo("600");
        }

        @Test
        void aLongCurveIsThinnedToAboutAHundredPoints() {
            var car = new Owned(
                    pln("80000"),
                    LocalDate.of(2026, 1, 1),
                    new Depreciation.DecliningBalance(pln("15"), BigDecimal.ZERO),
                    null,
                    null);
            var curve = Ownership.curve(car, LocalDate.of(2026, 6, 1));

            assertThat(curve).hasSizeLessThanOrEqualTo(121);
            assertThat(curve.getLast().on()).isEqualTo(LocalDate.of(2036, 1, 1));
            assertThat(curve.getLast().value()).isEqualByComparingTo("15749.95"); // 80 000 × 0.85^10
        }

        @Test
        void theLastTwelveMonthsHoldThePurchaseAndTheExpenses() {
            var laptop = new Owned(
                    pln("6000"), LocalDate.of(2025, 3, 3), new Depreciation.StraightLine(36, pln("600")), null, null);
            var months = Ownership.lastYear(
                    laptop,
                    List.of(
                            new Cost(LocalDate.of(2025, 3, 20), ExpenseCategory.PARTS, pln("100")),
                            new Cost(LocalDate.of(2024, 3, 20), ExpenseCategory.PARTS, pln("999"))),
                    LocalDate.of(2025, 12, 31));

            assertThat(months).hasSize(12);
            assertThat(months.getFirst().month()).hasToString("2025-01");
            assertThat(months.get(2).spent()).isEqualByComparingTo("6100");
            assertThat(months.getLast().spent()).isZero();
        }
    }
}
