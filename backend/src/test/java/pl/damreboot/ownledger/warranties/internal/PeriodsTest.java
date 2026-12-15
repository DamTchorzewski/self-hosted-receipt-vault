package pl.damreboot.ownledger.warranties.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import pl.damreboot.ownledger.warranties.internal.Periods.State;

/** A two-year warranty from 15 June 2025 to 15 June 2027 (730 days), looked at on different days. */
class PeriodsTest {

    private static final LocalDate START = LocalDate.of(2025, 6, 15);
    private static final LocalDate END = LocalDate.of(2027, 6, 15);

    @Test
    void halfWayIsActiveWithHalfGone() {
        // 15 June 2026: 365 of 730 days gone, 365 left.
        var standing = Periods.on(START, END, LocalDate.of(2026, 6, 15));
        assertThat(standing.state()).isEqualTo(State.ACTIVE);
        assertThat(standing.daysLeft()).isEqualTo(365);
        assertThat(standing.progress()).isEqualTo(0.5);
    }

    @Test
    void thirtyDaysBeforeTheEndItIsEndingAndOnTheLastDayStill() {
        assertThat(Periods.on(START, END, LocalDate.of(2027, 5, 15)).state())
                .as("31 days left")
                .isEqualTo(State.ACTIVE);
        assertThat(Periods.on(START, END, LocalDate.of(2027, 5, 16)).state())
                .as("30 days left")
                .isEqualTo(State.ENDING);
        var last = Periods.on(START, END, END);
        assertThat(last.state()).isEqualTo(State.ENDING);
        assertThat(last.daysLeft()).isZero();
        assertThat(last.progress()).isEqualTo(1.0);
    }

    @Test
    void theDayAfterItIsExpiredAndBeforeItStartsUpcoming() {
        var after = Periods.on(START, END, END.plusDays(1));
        assertThat(after.state()).isEqualTo(State.EXPIRED);
        assertThat(after.daysLeft()).isEqualTo(-1);
        var before = Periods.on(START, END, START.minusDays(3));
        assertThat(before.state()).isEqualTo(State.UPCOMING);
        assertThat(before.progress()).isZero();
    }

    @Test
    void aOneDayPeriodIsWholeOnItsDay() {
        var day = LocalDate.of(2026, 1, 1);
        assertThat(Periods.on(day, day, day).progress()).isEqualTo(1.0);
        assertThat(Periods.on(day, day, day).state()).isEqualTo(State.ENDING);
    }
}
