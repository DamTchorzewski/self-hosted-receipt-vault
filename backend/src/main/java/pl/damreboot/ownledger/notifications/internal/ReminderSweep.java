package pl.damreboot.ownledger.notifications.internal;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.spaces.api.SpaceDirectory;
import pl.damreboot.ownledger.warranties.api.CoverageCalendar;
import pl.damreboot.ownledger.warranties.api.CoverageKind;

/**
 * Sends the reminders that are due. For every coverage ending soon, every member of its space who has a channel gets,
 * on each channel, the latest of their reminders whose time has come (30, 7 or 1 days before, at their time of day in
 * their zone, out of their quiet hours) — once. A reminder missed by more than {@link #CATCH_UP} (the server was off)
 * is skipped rather than sent late; a failed one is tried again on the next runs, outside quiet hours, up to
 * {@link #ATTEMPTS} times.
 */
@Component
class ReminderSweep {

    static final int ATTEMPTS = 3;
    static final Duration CATCH_UP = Duration.ofDays(2);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final Logger LOG = LoggerFactory.getLogger(ReminderSweep.class);

    private final NotificationStore store;
    private final CoverageCalendar calendar;
    private final SpaceDirectory spaces;
    private final Apprise apprise;

    ReminderSweep(NotificationStore store, CoverageCalendar calendar, SpaceDirectory spaces, Apprise apprise) {
        this.store = store;
        this.calendar = calendar;
        this.spaces = spaces;
        this.apprise = apprise;
    }

    /** One run at {@code now}; returns how many messages were sent. */
    int run(Instant now) {
        var people = new HashMap<UUID, Person>();
        for (var userId : store.usersWithChannels()) {
            var settings = store.settings(userId).orElseGet(NotificationStore.Settings::defaults);
            if (settings.enabled() && !settings.daysBefore().isEmpty()) {
                people.put(userId, new Person(userId, settings, store.channels(userId)));
            }
        }
        if (people.isEmpty()) {
            return 0;
        }
        var furthest = people.values().stream()
                .flatMap(p -> p.settings().daysBefore().stream())
                .max(Integer::compare)
                .orElse(0);
        // Zones run from UTC-12 to UTC+14: a day either side covers every person's "today".
        var utcToday = LocalDate.ofInstant(now, ZoneOffset.UTC);
        var due = calendar.endingBetween(utcToday.minusDays(2), utcToday.plusDays(furthest + 2L));
        var members = new HashMap<SpaceId, List<UUID>>();
        var sent = 0;
        for (var coverage : due) {
            var inSpace = members.computeIfAbsent(
                    coverage.spaceId(),
                    id -> spaces.members(id).stream()
                            .map(SpaceDirectory.Member::userId)
                            .toList());
            for (var userId : inSpace) {
                var person = people.get(userId);
                if (person != null && person.settings().kinds().contains(coverage.kind())) {
                    sent += remind(person, coverage, now);
                }
            }
        }
        return sent;
    }

    private int remind(Person person, CoverageCalendar.Due coverage, Instant now) {
        var settings = person.settings();
        var latest = settings.daysBefore().stream()
                .map(days -> Map.entry(
                        days,
                        ReminderTimes.dueAt(
                                coverage.endsOn(), days, settings.remindAt(), settings.zone(), settings.quiet())))
                .filter(e -> !e.getValue().toInstant().isAfter(now))
                .filter(e -> e.getValue().toInstant().isAfter(now.minus(CATCH_UP)))
                .max(Comparator.comparing(e -> e.getValue().toInstant()));
        if (latest.isEmpty()) {
            return 0;
        }
        var days = latest.get().getKey();
        var dueAt = latest.get().getValue();
        var quietNow = settings.quiet() != null
                && settings.quiet().contains(now.atZone(settings.zone()).toLocalTime());
        var message = message(coverage, now.atZone(settings.zone()).toLocalDate());
        var sent = 0;
        for (var channel : person.channels()) {
            var key = new NotificationStore.Key(
                    person.userId(), channel.id(), coverage.coverageId(), coverage.endsOn(), days);
            var before = store.delivery(key);
            if (before.isPresent() && before.get().status() != NotificationStore.Status.FAILED) {
                continue;
            }
            if (before.isPresent() && quietNow) {
                continue; // a retry waits for the end of the quiet hours
            }
            var result = apprise.send(channel.url(), message.title(), message.body(), message.level());
            var status = result.sent() ? NotificationStore.Status.SENT : NotificationStore.Status.FAILED;
            store.record(
                    key,
                    channel.name(),
                    coverage.spaceId(),
                    message.title(),
                    dueAt.toInstant(),
                    status,
                    result.error(),
                    now);
            if (result.sent()) {
                sent++;
            } else {
                LOG.warn("Reminder to channel {} failed: {}", channel.id(), result.error());
                if (before.map(NotificationStore.Delivery::attempts).orElse(0) + 1 >= ATTEMPTS) {
                    store.giveUp(key, now);
                }
            }
        }
        return sent;
    }

    record Message(String title, String body, Apprise.Level level) {}

    /** The words of a reminder, from the days left on the person's own date. */
    static Message message(CoverageCalendar.Due coverage, LocalDate today) {
        var left = ChronoUnit.DAYS.between(today, coverage.endsOn());
        var what = label(coverage.kind())
                + (coverage.itemName() != null && !coverage.itemName().equals(coverage.title())
                        ? ": " + coverage.title() + " (" + coverage.itemName() + ")"
                        : ": " + coverage.title());
        var due = coverage.kind() == CoverageKind.INSPECTION || coverage.kind() == CoverageKind.SERVICE;
        var when = left <= 0
                ? (due ? "is due today" : "ends today")
                : (due ? "is due" : "ends") + " in " + left + (left == 1 ? " day" : " days");
        var title = what + " " + when;
        var body = title + ", on " + DAY.format(coverage.endsOn()) + ".";
        return new Message(title, body, left <= 7 ? Apprise.Level.WARNING : Apprise.Level.INFO);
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

    private record Person(UUID userId, NotificationStore.Settings settings, List<NotificationStore.Channel> channels) {}
}
