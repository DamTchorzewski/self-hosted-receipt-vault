package pl.damreboot.ownledger.notifications.internal;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.jspecify.annotations.Nullable;

/**
 * When a reminder is due: {@code daysBefore} calendar days before the end, at the person's time of day in their own
 * time zone, then moved out of their quiet hours. Pure. Days are calendar days in that zone, so a reminder at 09:00
 * stays at 09:00 local time across a daylight saving change; a time that does not exist that day (02:30 when clocks go
 * forward) moves forward by the length of the gap, and a time that happens twice (when clocks go back) is the first
 * one.
 */
final class ReminderTimes {

    /** Hours when nothing is sent; {@code from} after {@code to} runs over midnight (22:00 to 07:00). */
    record QuietHours(LocalTime from, LocalTime to) {

        QuietHours {
            if (from.equals(to)) {
                throw new IllegalArgumentException("quiet hours need a start and an end that differ");
            }
        }

        boolean contains(LocalTime time) {
            return from.isBefore(to)
                    ? !time.isBefore(from) && time.isBefore(to)
                    : !time.isBefore(from) || time.isBefore(to);
        }
    }

    private ReminderTimes() {}

    static ZonedDateTime dueAt(
            LocalDate endsOn, int daysBefore, LocalTime at, ZoneId zone, @Nullable QuietHours quiet) {
        var due = ZonedDateTime.of(endsOn.minusDays(daysBefore), at, zone);
        return quiet == null ? due : outOfQuiet(due, quiet);
    }

    /** The moment itself, or the end of the quiet hours it falls in. */
    static ZonedDateTime outOfQuiet(ZonedDateTime moment, QuietHours quiet) {
        var time = moment.toLocalTime();
        if (!quiet.contains(time)) {
            return moment;
        }
        var day = time.isBefore(quiet.to())
                ? moment.toLocalDate()
                : moment.toLocalDate().plusDays(1);
        return ZonedDateTime.of(day, quiet.to(), moment.getZone());
    }
}
