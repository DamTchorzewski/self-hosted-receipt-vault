package pl.damreboot.ownledger.items.internal;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * How an item loses value: not at all, by the same amount each month down to a residual value (straight-line), or by a
 * share of what is left each year (declining balance), never below the residual value.
 */
sealed interface Depreciation {

    MathContext MATH = MathContext.DECIMAL64;
    BigDecimal TWELVE = BigDecimal.valueOf(12);

    /** The value {@code months} after the purchase, rounded to the cent. */
    BigDecimal valueAfter(BigDecimal price, BigDecimal months);

    /** Months from one date to another: whole calendar months plus the share of the month begun. */
    static BigDecimal monthsBetween(LocalDate from, LocalDate to) {
        if (!to.isAfter(from)) {
            return BigDecimal.ZERO;
        }
        var whole = ChronoUnit.MONTHS.between(from, to);
        var start = from.plusMonths(whole);
        var next = from.plusMonths(whole + 1);
        var days = ChronoUnit.DAYS.between(start, to);
        var length = ChronoUnit.DAYS.between(start, next);
        return BigDecimal.valueOf(whole).add(BigDecimal.valueOf(days).divide(BigDecimal.valueOf(length), MATH));
    }

    record None() implements Depreciation {
        @Override
        public BigDecimal valueAfter(BigDecimal price, BigDecimal months) {
            return price.setScale(2, RoundingMode.HALF_EVEN);
        }
    }

    record StraightLine(int lifeMonths, BigDecimal residual) implements Depreciation {
        @Override
        public BigDecimal valueAfter(BigDecimal price, BigDecimal months) {
            if (price.compareTo(residual) <= 0) {
                return price.setScale(2, RoundingMode.HALF_EVEN);
            }
            var used = months.min(BigDecimal.valueOf(lifeMonths));
            var lost = price.subtract(residual).multiply(used).divide(BigDecimal.valueOf(lifeMonths), MATH);
            return price.subtract(lost).setScale(2, RoundingMode.HALF_EVEN);
        }
    }

    /** Loses {@code ratePercent} (0 to 100) of what is left each year. */
    record DecliningBalance(BigDecimal ratePercent, BigDecimal residual) implements Depreciation {
        @Override
        public BigDecimal valueAfter(BigDecimal price, BigDecimal months) {
            var keep = BigDecimal.ONE.subtract(ratePercent.divide(BigDecimal.valueOf(100), MATH));
            var years = months.divide(TWELVE, MATH).doubleValue();
            var value = price.multiply(BigDecimal.valueOf(Math.pow(keep.doubleValue(), years)), MATH);
            return value.max(residual.min(price)).setScale(2, RoundingMode.HALF_EVEN);
        }
    }
}
