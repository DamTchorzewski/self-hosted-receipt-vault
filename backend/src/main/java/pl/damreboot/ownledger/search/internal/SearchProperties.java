package pl.damreboot.ownledger.search.internal;

import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Semantic search (docs/configuration.md, "Semantic search"); without {@code ollamaUrl} only the word search works.
 *
 * @param ollamaUrl the local model's address, the same Ollama as the extraction ({@code OLLAMA_URL})
 * @param model an embedding model that knows Polish and English
 * @param every how often documents waiting for an embedding are looked for
 * @param batch how many documents one run embeds at most
 * @param timeout the longest one embedding may take
 * @param maxText the longest text embedded, in characters
 */
@ConfigurationProperties("ownledger.search")
record SearchProperties(
        @Nullable String ollamaUrl,
        @DefaultValue("embeddinggemma") String model,
        @DefaultValue("1m") Duration every,
        @DefaultValue("25") int batch,
        @DefaultValue("60s") Duration timeout,
        @DefaultValue("4000") int maxText) {

    boolean enabled() {
        return ollamaUrl != null && !ollamaUrl.isBlank();
    }
}
