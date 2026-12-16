package pl.damreboot.ownledger.extraction.internal;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The local LLM when {@code OLLAMA_URL} is set; otherwise only the rules run (ADR 0008). */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AiProperties.class)
class AiConfiguration {

    @Bean
    AiReader aiReader(AiProperties properties) {
        return properties.enabled() ? new OllamaReader(properties) : new NoAi();
    }
}
