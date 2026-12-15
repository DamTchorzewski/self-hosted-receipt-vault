package pl.damreboot.ownledger.search.internal;

import com.github.kagkarlsson.scheduler.task.helper.RecurringTask;
import com.github.kagkarlsson.scheduler.task.helper.Tasks;
import com.github.kagkarlsson.scheduler.task.schedule.FixedDelay;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The embedder when {@code OLLAMA_URL} is set, and the job that embeds what waits (db-scheduler, ADR 0002): one
 * instance at a time, a few documents a run, so the model never holds the server.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SearchProperties.class)
class SearchConfiguration {

    static final String TASK = "embed-documents";

    @Bean
    Embedder embedder(SearchProperties properties) {
        return properties.enabled() ? new OllamaEmbedder(properties) : new NoEmbedder();
    }

    @Bean
    RecurringTask<Void> embedDocumentsTask(EmbeddingIndex index, SearchProperties properties) {
        return Tasks.recurring(TASK, FixedDelay.of(properties.every()))
                .execute((instance, context) -> index.embedWaiting());
    }

    /** No model: nothing is embedded and the semantic search says it is off. */
    static final class NoEmbedder implements Embedder {

        @Override
        public boolean enabled() {
            return false;
        }

        @Override
        public String model() {
            return "";
        }

        @Override
        public float[] embed(String text) {
            throw new IllegalStateException("semantic search is off");
        }
    }
}
