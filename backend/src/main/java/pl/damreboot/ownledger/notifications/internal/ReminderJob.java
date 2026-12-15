package pl.damreboot.ownledger.notifications.internal;

import com.github.kagkarlsson.scheduler.task.helper.RecurringTask;
import com.github.kagkarlsson.scheduler.task.helper.Tasks;
import com.github.kagkarlsson.scheduler.task.schedule.FixedDelay;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The reminder sweep as a recurring job in PostgreSQL (db-scheduler, ADR 0002): it runs on one instance at a time and
 * survives restarts; the delivery log keeps it from sending anything twice.
 */
@Configuration(proxyBeanMethods = false)
class ReminderJob {

    static final String TASK = "send-reminders";

    @Bean
    RecurringTask<Void> sendRemindersTask(ReminderSweep sweep, NotificationProperties properties, Clock clock) {
        return Tasks.recurring(TASK, FixedDelay.of(properties.every()))
                .execute((instance, context) -> sweep.run(clock.instant()));
    }
}
