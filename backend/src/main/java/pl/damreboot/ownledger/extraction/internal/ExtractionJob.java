package pl.damreboot.ownledger.extraction.internal;

import com.github.kagkarlsson.scheduler.SchedulerClient;
import com.github.kagkarlsson.scheduler.task.FailureHandler;
import com.github.kagkarlsson.scheduler.task.helper.OneTimeTask;
import com.github.kagkarlsson.scheduler.task.helper.Tasks;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import pl.damreboot.ownledger.documents.api.DocumentRead;
import pl.damreboot.ownledger.shared.SpaceId;

/**
 * Reading the details is a job in PostgreSQL (db-scheduler, ADR 0002) started when a document's text is known; the
 * instance id is the document id, its data the space id, with {@code |again} when a member asked for it (which replaces
 * confirmed details).
 */
@Configuration(proxyBeanMethods = false)
class ExtractionJob {

    static final String TASK = "extract-document";
    static final int ATTEMPTS = 3;
    static final String BEAN = "extractDocumentTask";
    private static final String AGAIN = "|again";

    @Bean(BEAN)
    OneTimeTask<String> extractDocumentTask(ExtractionService extraction) {
        return Tasks.oneTime(TASK, String.class)
                .onFailure(new FailureHandler.ExponentialBackoffFailureHandler<>(Duration.ofSeconds(30)))
                .execute((instance, context) -> {
                    var data = instance.getData();
                    var again = data.endsWith(AGAIN);
                    var space = again ? data.substring(0, data.length() - AGAIN.length()) : data;
                    extraction.extract(
                            SpaceId.of(space),
                            UUID.fromString(instance.getId()),
                            again,
                            context.getExecution().consecutiveFailures + 1);
                });
    }

    /** Starts the job; joins the caller's transaction (the starter's DataSource is transaction aware). */
    @Component
    static class Starter {

        private final SchedulerClient scheduler;
        private final OneTimeTask<String> task;
        private final Clock clock;

        Starter(SchedulerClient scheduler, @Qualifier(BEAN) OneTimeTask<String> task, Clock clock) {
            this.scheduler = scheduler;
            this.task = task;
            this.clock = clock;
        }

        @ApplicationModuleListener
        void on(DocumentRead read) {
            schedule(read.spaceId(), read.documentId(), false);
        }

        void schedule(SpaceId spaceId, UUID documentId, boolean again) {
            scheduler.scheduleIfNotExists(
                    task.instance(documentId.toString(), spaceId + (again ? AGAIN : "")), clock.instant());
        }
    }
}
