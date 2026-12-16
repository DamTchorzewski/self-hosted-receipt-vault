package pl.damreboot.ownledger.items.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * What an item has cost and is worth: the money paid (purchase and expenses), the value today after depreciation (or
 * the sale price once it is gone), the cost of owning it (paid minus value) per month and per year, its value over time
 * and what was spent in each of the last twelve months. Pure: everything comes in, nothing is read.
 */
final class Ownership {

    /** A cost of the item: when, for what and how much, in the item's currency. */
    record Cost(LocalDate on, ExpenseCategory category, BigDecimal amount) {}

    /** The item as the calculation needs it. */
    record Owned(
            BigDecimal price,
            LocalDate purchasedOn,
            Depreciation depreciation,
            @Nullable LocalDate disposedOn,
            @Nullable BigDecimal salePrice) {}

    record Point(LocalDate on, BigDecimal value) {}

    record Month(YearMonth month, BigDecimal spent) {}

    record Result(
            BigDecimal purchase,
            BigDecimal upgrades,
            BigDecimal care,
            BigDecimal paid,
            Map<ExpenseCategory, BigDecimal> byCategory,
            BigDecimal value,
            BigDecimal costOfOwning,
            BigDecimal months,
            BigDecimal perMonth,
            BigDecimal perYear,
            List<Point> curve,
            List<Month> lastYear) {}

    private static final int MAX_POINTS = 121;
    private static final int OPEN_ENDED_MONTHS = 120;

    private Ownership() {}

    static Result of(Owned item, List<Cost> costs, LocalDate today) {
        var byCategory = new EnumMap<ExpenseCategory, BigDecimal>(ExpenseCategory.class);
        for (var category : ExpenseCategory.values()) {
            byCategory.put(category, BigDecimal.ZERO.setScale(2));
        }
        for (var cost : costs) {
            byCategory.merge(cost.category(), cost.amount(), BigDecimal::add);
        }
        var upgrades = byCategory.getOrDefault(ExpenseCategory.UPGRADE, BigDecimal.ZERO);
        var expenses = byCategory.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        var care = expenses.subtract(upgrades);
        var purchase = money(item.price());
        var paid = money(purchase.add(expenses));

        var end = item.disposedOn() != null && item.disposedOn().isBefore(today) ? item.disposedOn() : today;
        var months = Depreciation.monthsBetween(item.purchasedOn(), end);
        var value = item.disposedOn() != null && !item.disposedOn().isAfter(today)
                ? money(item.salePrice() == null ? BigDecimal.ZERO : item.salePrice())
                : item.depreciation().valueAfter(item.price(), months);
        var costOfOwning = money(paid.subtract(value));
        var perMonth = money(costOfOwning.divide(months.max(BigDecimal.ONE), Depreciation.MATH));
        var perYear = money(perMonth.multiply(Depreciation.TWELVE));

        return new Result(
                purchase,
                money(upgrades),
                money(care),
                paid,
                Map.copyOf(byCategory),
                value,
                costOfOwning,
                months.setScale(2, RoundingMode.HALF_EVEN),
                perMonth,
                perYear,
                curve(item, today),
                lastYear(item, costs, today));
    }

    /** The value at the purchase and then month by month to the end of its life (or ten years, or today if later). */
    static List<Point> curve(Owned item, LocalDate today) {
        var horizon = switch (item.depreciation()) {
            case Depreciation.StraightLine line -> line.lifeMonths();
            case Depreciation.DecliningBalance ignored -> OPEN_ENDED_MONTHS;
            case Depreciation.None ignored -> 0;
        };
        var lived = Depreciation.monthsBetween(item.purchasedOn(), today)
                .setScale(0, RoundingMode.CEILING)
                .intValue();
        var total = Math.max(Math.max(horizon, lived), 12);
        var step = Math.max(1, (total + MAX_POINTS - 2) / (MAX_POINTS - 1));
        var points = new ArrayList<Point>();
        for (var month = 0; month <= total; month += step) {
            points.add(new Point(
                    item.purchasedOn().plusMonths(month),
                    item.depreciation().valueAfter(item.price(), BigDecimal.valueOf(month))));
        }
        return List.copyOf(points);
    }

    /** What was paid in each of the twelve months up to this one, the purchase included. */
    static List<Month> lastYear(Owned item, List<Cost> costs, LocalDate today) {
        var current = YearMonth.from(today);
        var months = new ArrayList<Month>();
        for (var back = 11; back >= 0; back--) {
            var month = current.minusMonths(back);
            var spent = costs.stream()
                    .filter(c -> YearMonth.from(c.on()).equals(month))
                    .map(Cost::amount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (YearMonth.from(item.purchasedOn()).equals(month)) {
                spent = spent.add(item.price());
            }
            months.add(new Month(month, money(spent)));
        }
        return List.copyOf(months);
    }

    static BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_EVEN);
    }
}
