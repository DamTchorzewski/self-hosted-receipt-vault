package pl.damreboot.ownledger.notifications.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import pl.damreboot.ownledger.system.api.Capability;
import pl.damreboot.ownledger.system.api.CapabilityStatus;
import pl.damreboot.ownledger.system.api.CapabilityStatus.State;

/** Whether reminders can be sent: the Apprise sidecar is set and answers. Checked at most once a minute. */
@Component
class NotificationsCapability implements Capability {

    private static final Duration FRESH = Duration.ofMinutes(1);

    private final Apprise apprise;
    private final Clock clock;
    private volatile @Nullable CapabilityStatus last;
    private volatile Instant checkedAt = Instant.EPOCH;

    NotificationsCapability(Apprise apprise, Clock clock) {
        this.apprise = apprise;
        this.clock = clock;
    }

    @Override
    public CapabilityStatus status() {
        if (!apprise.configured()) {
            return new CapabilityStatus(
                    "notifications", "Reminders", State.OFF, "Reminders are off: no Apprise service is set up.");
        }
        var cached = last;
        var now = clock.instant();
        if (cached != null && checkedAt.plus(FRESH).isAfter(now)) {
            return cached;
        }
        var status = apprise.reachable()
                ? new CapabilityStatus("notifications", "Reminders", State.ON, "Reminders are sent through Apprise.")
                : new CapabilityStatus(
                        "notifications",
                        "Reminders",
                        State.PROBLEM,
                        "The Apprise service does not answer: reminders wait until it does.");
        last = status;
        checkedAt = now;
        return status;
    }
}
