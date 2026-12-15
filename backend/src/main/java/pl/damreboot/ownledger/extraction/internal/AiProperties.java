package pl.damreboot.ownledger.extraction.internal;

import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The optional local LLM ({@code ownledger.ai}, docs/configuration.md); without {@code url} only the rules run.
 *
 * @param url Ollama's address, e.g. {@code http://ollama:11434}; empty = off
 * @param model a model that reads text and, for {@code images}, pictures too
 * @param images send a picture of the first page with photos and scans, so a misread letter can be seen
 * @param timeout how long one document may take
 * @param maxText the longest text sent, in characters
 */
@ConfigurationProperties("ownledger.ai")
record AiProperties(
        @Nullable String url,
        @DefaultValue("qwen3-vl:4b") String model,
        @DefaultValue("true") boolean images,
        @DefaultValue("5m") Duration timeout,
        @DefaultValue("12000") int maxText) {

    boolean enabled() {
        return url != null && !url.isBlank();
    }
}
