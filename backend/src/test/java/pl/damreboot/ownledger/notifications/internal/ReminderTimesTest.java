package pl.damreboot.ownledger.notifications.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/**
 * Reminder times across daylight saving changes. Europe/Warsaw goes from UTC+1 to UTC+2 at 02:00 on 29 March 2026 and
 * back at 03:00 on 25 October 2026; America/New_York changes on 8 March and 1 November 2026.
 */
class ReminderTimesTest {

    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");
    private static final LocalTime NINE = LocalTime.of(9, 0);

    @Test
    void nineInTheMorningStaysNineLocalTimeAcrossTheSpringChange() {
        // Ends 30 March. 1 day before = 29 March 09:00 CEST = 07:00 UTC; 2 days before = 28 March 09:00 CET = 08:00.
        var ends = LocalDate.of(2026, 3, 30);
        assertThat(ReminderTimes.dueAt(ends, 1, NINE, WARSAW, null).toInstant())
                .isEqualTo(Instant.parse("2026-03-29T07:00:00Z"));
        assertThat(ReminderTimes.dueAt(ends, 2, NINE, WARSAW, null).toInstant())
                .isEqualTo(Instant.parse("2026-03-28T08:00:00Z"));
    }

    @Test
    void sevenDaysBeforeIsSevenCalendarDaysNotSevenTimesTwentyFourHours() {
        // Ends 2 November 09:00 (CET). 7 days before = 26 October 09:00 CET = 08:00 UTC, the day after the change;
        // 8 days before = 25 October 09:00 CET (the change was at 03:00) = 08:00 UTC; 9 days = 24 Oct CEST = 07:00.
        var ends = LocalDate.of(2026, 11, 2);
        assertThat(ReminderTimes.dueAt(ends, 7, NINE, WARSAW, null).toInstant())
                .isEqualTo(Instant.parse("2026-10-26T08:00:00Z"));
        assertThat(ReminderTimes.dueAt(ends, 8, NINE, WARSAW, null).toInstant())
                .isEqualTo(Instant.parse("2026-10-25T08:00:00Z"));
        assertThat(ReminderTimes.dueAt(ends, 9, NINE, WARSAW, null).toInstant())
                .isEqualTo(Instant.parse("2026-10-24T07:00:00Z"));
    }

    @Test
    void aTimeInTheSpringGapMovesForwardByTheGap() {
        // 02:30 on 29 March does not exist in Warsaw (02:00 -> 03:00): it becomes 03:30 CEST = 01:30 UTC.
        var due = ReminderTimes.dueAt(LocalDate.of(2026, 3, 30), 1, LocalTime.of(2, 30), WARSAW, null);
        assertThat(due.toLocalTime()).isEqualTo(LocalTime.of(3, 30));
        assertThat(due.toInstant()).isEqualTo(Instant.parse("2026-03-29T01:30:00Z"));
    }

    @Test
    void aTimeThatHappensTwiceInAutumnIsTheFirst() {
        // 02:30 on 25 October happens at 00:30 UTC (CEST) and again at 01:30 UTC (CET): the first one.
        var due = ReminderTimes.dueAt(LocalDate.of(2026, 10, 26), 1, LocalTime.of(2, 30), WARSAW, null);
        assertThat(due.toInstant()).isEqualTo(Instant.parse("2026-10-25T00:30:00Z"));
    }

    @Test
    void otherZonesChangeOnTheirOwnDays() {
        // New York: 8 March 2026 09:00 EDT = 13:00 UTC; the day before, 09:00 EST = 14:00 UTC.
        var newYork = ZoneId.of("America/New_York");
        var ends = LocalDate.of(2026, 3, 9);
        assertThat(ReminderTimes.dueAt(ends, 1, NINE, newYork, null).toInstant())
                .isEqualTo(Instant.parse("2026-03-08T13:00:00Z"));
        assertThat(ReminderTimes.dueAt(ends, 2, NINE, newYork, null).toInstant())
                .isEqualTo(Instant.parse("2026-03-07T14:00:00Z"));
    }

    @Test
    void quietHoursOverMidnightMoveAnEarlyReminderToTheirEnd() {
        // Quiet 22:00-07:30; a reminder at 06:00 waits until 07:30 the same day, one at 23:00 until 07:30 next day.
        var quiet = new ReminderTimes.QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 30));
        var ends = LocalDate.of(2026, 6, 10);
        assertThat(ReminderTimes.dueAt(ends, 1, LocalTime.of(6, 0), WARSAW, quiet)
                        .toLocalDateTime())
                .isEqualTo(LocalDate.of(2026, 6, 9).atTime(7, 30));
        assertThat(ReminderTimes.dueAt(ends, 1, LocalTime.of(23, 0), WARSAW, quiet)
                        .toLocalDateTime())
                .isEqualTo(LocalDate.of(2026, 6, 10).atTime(7, 30));
        assertThat(ReminderTimes.dueAt(ends, 1, NINE, WARSAW, quiet).toLocalTime())
                .isEqualTo(NINE);
    }

    @Test
    void quietHoursWithinADayAndTheirEdges() {
        var lunch = new ReminderTimes.QuietHours(LocalTime.of(12, 0), LocalTime.of(14, 0));
        assertThat(lunch.contains(LocalTime.of(12, 0))).as("the start is quiet").isTrue();
        assertThat(lunch.contains(LocalTime.of(13, 59))).isTrue();
        assertThat(lunch.contains(LocalTime.of(14, 0))).as("the end is not").isFalse();
        assertThat(ReminderTimes.dueAt(LocalDate.of(2026, 6, 10), 0, LocalTime.of(13, 0), WARSAW, lunch)
                        .toLocalTime())
                .isEqualTo(LocalTime.of(14, 0));
        assertThatThrownBy(() -> new ReminderTimes.QuietHours(NINE, NINE)).isInstanceOf(IllegalArgumentException.class);
    }
}
