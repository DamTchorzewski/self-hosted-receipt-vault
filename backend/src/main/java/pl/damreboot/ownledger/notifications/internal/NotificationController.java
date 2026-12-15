package pl.damreboot.ownledger.notifications.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.damreboot.ownledger.spaces.api.CurrentUser;
import pl.damreboot.ownledger.warranties.api.CoverageKind;

/** The signed-in person's reminders: settings, channels and the delivery log. Nobody sees another person's. */
@RestController
@Validated
@RequestMapping("/api/me/notifications")
@Tag(name = "Notifications", description = "Where, when and what to be reminded of, and what was sent")
class NotificationController {

    private final NotificationStore store;
    private final Apprise apprise;
    private final Clock clock;

    NotificationController(NotificationStore store, Apprise apprise, Clock clock) {
        this.store = store;
        this.apprise = apprise;
        this.clock = clock;
    }

    /**
     * @param zone an IANA time zone, e.g. {@code Europe/Warsaw}
     * @param remindAt the time of day reminders are sent, in that zone
     * @param daysBefore how many days before the end, e.g. 30, 7 and 1
     * @param quietFrom with {@code quietTo}: no message in between (may run over midnight); both or neither
     * @param sending whether the server can send at all (Apprise is set up)
     */
    record SettingsView(
            boolean enabled,
            String zone,
            String remindAt,
            List<Integer> daysBefore,
            Set<CoverageKind> kinds,
            @Nullable String quietFrom,
            @Nullable String quietTo,
            boolean sending) {}

    record SettingsInput(
            boolean enabled,
            @NotBlank @Size(max = 64) String zone,
            @NotNull @Pattern(regexp = "\\d{2}:\\d{2}") String remindAt,
            @NotNull @Size(max = 6) List<@NotNull @Min(0) @Max(365) Integer> daysBefore,
            @NotNull Set<CoverageKind> kinds,
            @Nullable @Pattern(regexp = "\\d{2}:\\d{2}") String quietFrom,
            @Nullable @Pattern(regexp = "\\d{2}:\\d{2}") String quietTo) {}

    /** A channel; its URL holds tokens, so only its scheme is shown back. */
    record ChannelView(UUID id, String name, String scheme, Instant createdAt) {}

    record ChannelInput(
            @NotBlank @Size(max = 100) String name,

            @NotBlank @Size(min = 3, max = 2000) @Pattern(regexp = "[a-zA-Z][a-zA-Z0-9+.-]*://.+") String url) {}

    record TestResult(boolean sent, @Nullable String error) {}

    record DeliveryView(
            UUID id,
            String channel,
            String title,
            LocalDate endsOn,
            int daysBefore,
            Instant dueAt,
            NotificationStore.Status status,
            int attempts,
            @Nullable String error,
            @Nullable Instant sentAt) {}

    @GetMapping("/settings")
    @Operation(operationId = "getNotificationSettings", summary = "Your reminder settings (defaults until saved)")
    SettingsView settings(CurrentUser user) {
        return view(store.settings(user.id()).orElseGet(NotificationStore.Settings::defaults));
    }

    @PutMapping("/settings")
    @Operation(operationId = "saveNotificationSettings", summary = "Save your reminder settings")
    SettingsView saveSettings(CurrentUser user, @Valid @RequestBody SettingsInput input) {
        ZoneId zone;
        try {
            zone = ZoneId.of(input.zone());
        } catch (DateTimeException e) {
            throw problem("invalid-zone", "This is not a time zone name, such as Europe/Warsaw.");
        }
        ReminderTimes.QuietHours quiet = null;
        if (input.quietFrom() != null || input.quietTo() != null) {
            if (input.quietFrom() == null || input.quietTo() == null) {
                throw problem("invalid-quiet-hours", "Quiet hours need both a start and an end.");
            }
            var from = time(input.quietFrom());
            var to = time(input.quietTo());
            if (from.equals(to)) {
                throw problem("invalid-quiet-hours", "Quiet hours need a start and an end that differ.");
            }
            quiet = new ReminderTimes.QuietHours(from, to);
        }
        var kinds = input.kinds().isEmpty() ? EnumSet.noneOf(CoverageKind.class) : EnumSet.copyOf(input.kinds());
        var settings = new NotificationStore.Settings(
                input.enabled(),
                zone,
                time(input.remindAt()),
                input.daysBefore().stream().distinct().sorted((a, b) -> b - a).toList(),
                kinds,
                quiet);
        store.saveSettings(user.id(), settings, clock.instant());
        return view(settings);
    }

    @GetMapping("/channels")
    @Operation(operationId = "listChannels", summary = "Where your reminders go")
    List<ChannelView> channels(CurrentUser user) {
        return store.channels(user.id()).stream()
                .map(NotificationController::view)
                .toList();
    }

    @PostMapping("/channels")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "addChannel",
            summary = "Add a channel: an Apprise URL such as mailto://, tgram://, discord://, ntfys:// or json://")
    ChannelView addChannel(CurrentUser user, @Valid @RequestBody ChannelInput input) {
        if (store.channels(user.id()).size() >= 10) {
            throw problem("too-many-channels", "Ten channels is the most one person can have.");
        }
        return view(
                store.addChannel(user.id(), input.name().strip(), input.url().strip(), clock.instant()));
    }

    @PostMapping("/channels/{channelId}/test")
    @Operation(operationId = "testChannel", summary = "Send a test message to a channel")
    TestResult test(CurrentUser user, @PathVariable UUID channelId) {
        var channel = store.channel(user.id(), channelId).orElseThrow(NotificationController::channelNotFound);
        var result = apprise.send(
                channel.url(), "OwnLedger test", "Reminders from OwnLedger will arrive here.", Apprise.Level.INFO);
        return new TestResult(result.sent(), result.error());
    }

    @DeleteMapping("/channels/{channelId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteChannel", summary = "Remove a channel; its past deliveries stay in the log")
    void deleteChannel(CurrentUser user, @PathVariable UUID channelId) {
        if (!store.deleteChannel(user.id(), channelId)) {
            throw channelNotFound();
        }
    }

    @GetMapping("/deliveries")
    @Operation(operationId = "listDeliveries", summary = "The reminders sent to you or tried, the latest first")
    List<DeliveryView> deliveries(CurrentUser user, @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return store.deliveries(user.id(), limit).stream()
                .map(d -> new DeliveryView(
                        d.id(),
                        d.channel(),
                        d.title(),
                        d.endsOn(),
                        d.daysBefore(),
                        d.dueAt(),
                        d.status(),
                        d.attempts(),
                        d.error(),
                        d.sentAt()))
                .toList();
    }

    private SettingsView view(NotificationStore.Settings settings) {
        var quiet = settings.quiet();
        return new SettingsView(
                settings.enabled(),
                settings.zone().getId(),
                settings.remindAt().toString(),
                settings.daysBefore(),
                settings.kinds(),
                quiet == null ? null : quiet.from().toString(),
                quiet == null ? null : quiet.to().toString(),
                apprise.configured());
    }

    private static ChannelView view(NotificationStore.Channel channel) {
        var url = channel.url();
        return new ChannelView(channel.id(), channel.name(), url.substring(0, url.indexOf("://")), channel.createdAt());
    }

    private static LocalTime time(String text) {
        try {
            return LocalTime.parse(text);
        } catch (DateTimeException e) {
            throw problem("invalid-time", "A time is written as HH:MM, such as 09:00.");
        }
    }

    private static ErrorResponseException channelNotFound() {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "You have no such channel.");
        problem.setProperty("code", "channel-not-found");
        return new ErrorResponseException(HttpStatus.NOT_FOUND, problem, null);
    }

    private static ErrorResponseException problem(String code, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        problem.setProperty("code", code);
        return new ErrorResponseException(HttpStatus.BAD_REQUEST, problem, null);
    }
}
