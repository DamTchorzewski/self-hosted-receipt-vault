package pl.damreboot.ownledger.notifications.internal;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import pl.damreboot.ownledger.shared.Ids;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.warranties.api.CoverageKind;

/**
 * A person's reminder settings, channels and delivery log. These belong to a user, not to a space, so they are plain
 * SQL keyed by the user id (the ArchUnit rule on repositories is about space data); every method takes the user.
 */
@Component
class NotificationStore {

    /** What a person wants to be reminded of and when. */
    record Settings(
            boolean enabled,
            ZoneId zone,
            LocalTime remindAt,
            List<Integer> daysBefore,
            Set<CoverageKind> kinds,
            ReminderTimes.@Nullable QuietHours quiet) {

        static Settings defaults() {
            return new Settings(
                    true,
                    ZoneId.systemDefault(),
                    LocalTime.of(9, 0),
                    List.of(30, 7, 1),
                    EnumSet.allOf(CoverageKind.class),
                    null);
        }
    }

    record Channel(UUID id, UUID userId, String name, String url, Instant createdAt) {}

    enum Status {
        SENT,
        FAILED,
        /** Failed {@link ReminderSweep#ATTEMPTS} times; not tried again. */
        GAVE_UP
    }

    /** The key of one reminder to one channel: sent once, whatever happens. */
    record Key(UUID userId, UUID channelId, UUID coverageId, LocalDate endsOn, int daysBefore) {}

    record Delivery(
            UUID id,
            String channel,
            String title,
            LocalDate endsOn,
            int daysBefore,
            Instant dueAt,
            Status status,
            int attempts,
            @Nullable String error,
            @Nullable Instant sentAt,
            Instant updatedAt) {}

    private final JdbcClient jdbc;

    NotificationStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // --- settings ---

    Optional<Settings> settings(UUID userId) {
        return jdbc.sql("SELECT * FROM notification_settings WHERE user_id = :user")
                .param("user", userId)
                .query((rs, n) -> settings(rs))
                .optional();
    }

    void saveSettings(UUID userId, Settings settings, Instant now) {
        var quiet = settings.quiet();
        jdbc.sql("""
                        INSERT INTO notification_settings
                            (user_id, enabled, zone, remind_at, days_before, kinds, quiet_from, quiet_to, updated_at)
                        VALUES (:user, :enabled, :zone, :remindAt, CAST(:days AS integer[]), CAST(:kinds AS text[]),
                                :quietFrom, :quietTo, :now)
                        ON CONFLICT (user_id) DO UPDATE SET
                            enabled = excluded.enabled, zone = excluded.zone, remind_at = excluded.remind_at,
                            days_before = excluded.days_before, kinds = excluded.kinds,
                            quiet_from = excluded.quiet_from, quiet_to = excluded.quiet_to,
                            updated_at = excluded.updated_at""")
                .param("user", userId)
                .param("enabled", settings.enabled())
                .param("zone", settings.zone().getId())
                .param("remindAt", settings.remindAt())
                .param(
                        "days",
                        pgArray(settings.daysBefore().stream()
                                .map(String::valueOf)
                                .toList()))
                .param(
                        "kinds",
                        pgArray(settings.kinds().stream()
                                .map(Enum::name)
                                .sorted()
                                .toList()))
                .param("quietFrom", quiet == null ? null : quiet.from())
                .param("quietTo", quiet == null ? null : quiet.to())
                .param("now", Timestamp.from(now))
                .update();
    }

    // --- channels ---

    List<Channel> channels(UUID userId) {
        return jdbc.sql("SELECT * FROM notification_channel WHERE user_id = :user ORDER BY created_at")
                .param("user", userId)
                .query((rs, n) -> channel(rs))
                .list();
    }

    Optional<Channel> channel(UUID userId, UUID id) {
        return jdbc.sql("SELECT * FROM notification_channel WHERE user_id = :user AND id = :id")
                .param("user", userId)
                .param("id", id)
                .query((rs, n) -> channel(rs))
                .optional();
    }

    Channel addChannel(UUID userId, String name, String url, Instant now) {
        var channel = new Channel(Ids.newId(), userId, name, url, now);
        jdbc.sql("""
                        INSERT INTO notification_channel (id, user_id, name, url, created_at)
                        VALUES (:id, :user, :name, :url, :now)""")
                .param("id", channel.id())
                .param("user", userId)
                .param("name", name)
                .param("url", url)
                .param("now", Timestamp.from(now))
                .update();
        return channel;
    }

    boolean deleteChannel(UUID userId, UUID id) {
        return jdbc.sql("DELETE FROM notification_channel WHERE user_id = :user AND id = :id")
                        .param("user", userId)
                        .param("id", id)
                        .update()
                > 0;
    }

    /** The people who have at least one channel; only they can be reminded. */
    List<UUID> usersWithChannels() {
        return jdbc.sql("SELECT DISTINCT user_id FROM notification_channel")
                .query(UUID.class)
                .list();
    }

    // --- deliveries ---

    Optional<Delivery> delivery(Key key) {
        return jdbc.sql("""
                        SELECT * FROM notification_delivery
                        WHERE user_id = :user AND channel_id = :channel AND coverage_id = :coverage
                          AND ends_on = :endsOn AND days_before = :days""")
                .param("user", key.userId())
                .param("channel", key.channelId())
                .param("coverage", key.coverageId())
                .param("endsOn", key.endsOn())
                .param("days", key.daysBefore())
                .query((rs, n) -> delivery(rs))
                .optional();
    }

    /** Records an attempt: the first one inserts, later ones (retries) update. */
    void record(
            Key key,
            String channelName,
            SpaceId spaceId,
            String title,
            Instant dueAt,
            Status status,
            @Nullable String error,
            Instant now) {
        jdbc.sql("""
                        INSERT INTO notification_delivery
                            (id, user_id, channel_id, channel, space_id, coverage_id, title, ends_on, days_before,
                             due_at, status, attempts, error, sent_at, updated_at)
                        VALUES (:id, :user, :channelId, :channel, :space, :coverage, :title, :endsOn, :days,
                                :dueAt, :status, 1, :error, :sentAt, :now)
                        ON CONFLICT (user_id, channel_id, coverage_id, ends_on, days_before) DO UPDATE SET
                            status = excluded.status, attempts = notification_delivery.attempts + 1,
                            error = excluded.error, sent_at = excluded.sent_at, updated_at = excluded.updated_at,
                            title = excluded.title, channel = excluded.channel""")
                .param("id", Ids.newId())
                .param("user", key.userId())
                .param("channelId", key.channelId())
                .param("channel", channelName)
                .param("space", spaceId.value())
                .param("coverage", key.coverageId())
                .param("title", title)
                .param("endsOn", key.endsOn())
                .param("days", key.daysBefore())
                .param("dueAt", Timestamp.from(dueAt))
                .param("status", status.name())
                .param("error", error)
                .param("sentAt", status == Status.SENT ? Timestamp.from(now) : null)
                .param("now", Timestamp.from(now))
                .update();
    }

    /** Turns a failure into giving up once it has failed often enough. */
    void giveUp(Key key, Instant now) {
        jdbc.sql("""
                        UPDATE notification_delivery SET status = 'GAVE_UP', updated_at = :now
                        WHERE user_id = :user AND channel_id = :channel AND coverage_id = :coverage
                          AND ends_on = :endsOn AND days_before = :days""")
                .param("now", Timestamp.from(now))
                .param("user", key.userId())
                .param("channel", key.channelId())
                .param("coverage", key.coverageId())
                .param("endsOn", key.endsOn())
                .param("days", key.daysBefore())
                .update();
    }

    List<Delivery> deliveries(UUID userId, int limit) {
        return jdbc.sql("""
                        SELECT * FROM notification_delivery WHERE user_id = :user
                        ORDER BY updated_at DESC, id DESC LIMIT :limit""")
                .param("user", userId)
                .param("limit", limit)
                .query((rs, n) -> delivery(rs))
                .list();
    }

    // --- mapping ---

    private static Settings settings(ResultSet rs) throws SQLException {
        var quietFrom = rs.getObject("quiet_from", LocalTime.class);
        var quietTo = rs.getObject("quiet_to", LocalTime.class);
        var kinds = EnumSet.noneOf(CoverageKind.class);
        for (var kind : strings(rs.getArray("kinds"))) {
            kinds.add(CoverageKind.valueOf(kind));
        }
        return new Settings(
                rs.getBoolean("enabled"),
                ZoneId.of(rs.getString("zone")),
                rs.getObject("remind_at", LocalTime.class),
                strings(rs.getArray("days_before")).stream()
                        .map(Integer::valueOf)
                        .toList(),
                kinds,
                quietFrom == null || quietTo == null ? null : new ReminderTimes.QuietHours(quietFrom, quietTo));
    }

    private static Channel channel(ResultSet rs) throws SQLException {
        return new Channel(
                rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getString("name"),
                rs.getString("url"),
                rs.getTimestamp("created_at").toInstant());
    }

    private static Delivery delivery(ResultSet rs) throws SQLException {
        var sentAt = rs.getTimestamp("sent_at");
        return new Delivery(
                rs.getObject("id", UUID.class),
                rs.getString("channel"),
                rs.getString("title"),
                rs.getObject("ends_on", LocalDate.class),
                rs.getInt("days_before"),
                rs.getTimestamp("due_at").toInstant(),
                Status.valueOf(rs.getString("status")),
                rs.getInt("attempts"),
                rs.getString("error"),
                sentAt == null ? null : sentAt.toInstant(),
                rs.getTimestamp("updated_at").toInstant());
    }

    private static List<String> strings(Array array) throws SQLException {
        var values = (Object[]) array.getArray();
        return Arrays.stream(values).map(String::valueOf).toList();
    }

    /** A PostgreSQL array literal of plain words and numbers (no quotes or commas can occur in them). */
    private static String pgArray(List<String> values) {
        return "{" + String.join(",", values) + "}";
    }
}
