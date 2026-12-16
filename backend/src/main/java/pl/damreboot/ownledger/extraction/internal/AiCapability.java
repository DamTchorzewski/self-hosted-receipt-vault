package pl.damreboot.ownledger.extraction.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import pl.damreboot.ownledger.system.api.Capability;
import pl.damreboot.ownledger.system.api.CapabilityStatus;
import pl.damreboot.ownledger.system.api.CapabilityStatus.State;
import tools.jackson.databind.JsonNode;

/** Whether the local AI answers and has its model, asked at most every 30 seconds. */
@Component
class AiCapability implements Capability {

    private static final Duration FRESH = Duration.ofSeconds(30);

    private final AiProperties properties;
    private final Clock clock;
    private final @Nullable RestClient ollama;
    private volatile @Nullable CapabilityStatus last;
    private volatile Instant checkedAt = Instant.EPOCH;

    AiCapability(AiProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        if (properties.enabled() && properties.url() != null) {
            var requests = new JdkClientHttpRequestFactory();
            requests.setReadTimeout(Duration.ofSeconds(2));
            this.ollama = RestClient.builder()
                    .baseUrl(properties.url())
                    .requestFactory(requests)
                    .build();
        } else {
            this.ollama = null;
        }
    }

    @Override
    public CapabilityStatus status() {
        var client = ollama;
        if (client == null) {
            return new CapabilityStatus(
                    "ai", "Local AI", State.OFF, "No local AI is set up: the rules read the details of documents.");
        }
        var cached = last;
        var now = clock.instant();
        if (cached != null && checkedAt.plus(FRESH).isAfter(now)) {
            return cached;
        }
        var status = check(client);
        last = status;
        checkedAt = now;
        return status;
    }

    private CapabilityStatus check(RestClient client) {
        try {
            var tags = client.get().uri("/api/tags").retrieve().body(JsonNode.class);
            var model = properties.model();
            var pulled = tags != null
                    && tags.path("models")
                            .valueStream()
                            .anyMatch(m -> m.path("name").asString("").equals(model)
                                    || m.path("name").asString("").equals(model + ":latest"));
            return pulled
                    ? new CapabilityStatus("ai", "Local AI", State.ON, "The local AI helps to read the details.")
                    : new CapabilityStatus(
                            "ai",
                            "Local AI",
                            State.PROBLEM,
                            "The model " + model + " is not downloaded yet: run `ollama pull " + model + "`.");
        } catch (RuntimeException e) {
            return new CapabilityStatus(
                    "ai", "Local AI", State.PROBLEM, "The local AI does not answer: the rules read the details.");
        }
    }
}
