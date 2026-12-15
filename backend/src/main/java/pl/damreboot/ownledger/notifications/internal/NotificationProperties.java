package pl.damreboot.ownledger.notifications.internal;

import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Reminders (docs/configuration.md, "Notifications").
 *
 * @param appriseUrl the Apprise API (the compose sidecar is {@code http://apprise:8000}); empty, nothing is sent
 * @param every how often due reminders are looked for
 * @param timeout the longest one call to Apprise may take
 */
@ConfigurationProperties("ownledger.notifications")
record NotificationProperties(
        @Nullable String appriseUrl,
        @DefaultValue("5m") Duration every,
        @DefaultValue("30s") Duration timeout) {

    boolean enabled() {
        return appriseUrl != null && !appriseUrl.isBlank();
    }
}
