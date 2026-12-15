/**
 * Reminders: each person chooses where they go (Apprise URLs: e-mail, Telegram, Discord, Gotify, ntfy, a webhook…), how
 * many days ahead, at what time in their time zone and when not (quiet hours); a job sends what is due and keeps a
 * delivery log (ADR 0010).
 */
@NullMarked
@ApplicationModule(displayName = "Notifications")
package pl.damreboot.ownledger.notifications;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
