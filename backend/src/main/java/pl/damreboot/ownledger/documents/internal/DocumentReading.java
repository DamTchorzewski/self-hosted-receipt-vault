package pl.damreboot.ownledger.documents.internal;

import com.github.kagkarlsson.scheduler.SchedulerClient;
import com.github.kagkarlsson.scheduler.task.FailureHandler;
import com.github.kagkarlsson.scheduler.task.helper.OneTimeTask;
import com.github.kagkarlsson.scheduler.task.helper.Tasks;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pl.damreboot.ownledger.shared.SpaceId;

/**
 * Reading a document is a job in PostgreSQL (db-scheduler, ADR 0002): it is written in the same transaction as the
 * document, survives a restart and is retried with back-off (30 s, 1 min, 2 min) before the document is marked failed.
 * The instance id is the document id, its data the space id.
 */
@Configuration(proxyBeanMethods = false)
class DocumentReading {

    static final String TASK = "read-document";
    static final int ATTEMPTS = 4;
    static final String BEAN = "readDocumentTask";

    @Bean(BEAN)
    OneTimeTask<String> readDocumentTask(DocumentProcessor processor) {
        return Tasks.oneTime(TASK, String.class)
                .onFailure(new FailureHandler.ExponentialBackoffFailureHandler<>(Duration.ofSeconds(30)))
                .execute((instance, context) -> processor.read(
                        SpaceId.of(instance.getData()),
                        UUID.fromString(instance.getId()),
                        context.getExecution().consecutiveFailures + 1));
    }

    /** Puts a document in the queue; joins the caller's transaction (the starter's DataSource is transaction aware). */
    static void schedule(SchedulerClient scheduler, OneTimeTask<String> task, Document document, Clock clock) {
        scheduler.scheduleIfNotExists(
                task.instance(document.id().toString(), document.spaceId().toString()), clock.instant());
    }
}
