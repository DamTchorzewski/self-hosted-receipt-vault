package pl.damreboot.ownledger.notifications.internal;

import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * The Apprise API sidecar (stateless mode): one call sends one message to one channel URL. Apprise answers 200 when it
 * was delivered and an error status, with a reason, when it was not.
 */
@Component
class Apprise {

    enum Level {
        INFO,
        WARNING
    }

    /** What happened: delivered, or why not, in words a person can act on. */
    record Result(boolean sent, @Nullable String error) {

        static Result ok() {
            return new Result(true, null);
        }

        static Result failed(String error) {
            return new Result(false, error.length() > 500 ? error.substring(0, 500) : error);
        }
    }

    private final @Nullable RestClient client;

    Apprise(NotificationProperties properties) {
        if (properties.enabled()) {
            var requests = new JdkClientHttpRequestFactory();
            requests.setReadTimeout(properties.timeout());
            this.client = RestClient.builder()
                    .baseUrl(java.util.Objects.requireNonNull(properties.appriseUrl()))
                    .requestFactory(requests)
                    .build();
        } else {
            this.client = null;
        }
    }

    boolean configured() {
        return client != null;
    }

    Result send(String url, String title, String body, Level level) {
        var api = client;
        if (api == null) {
            return Result.failed("Notifications are off: OWNLEDGER_APPRISE_URL is not set.");
        }
        try {
            api.post()
                    .uri("/notify/")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "urls",
                            url,
                            "title",
                            title,
                            "body",
                            body,
                            "type",
                            level.name().toLowerCase(java.util.Locale.ROOT)))
                    .retrieve()
                    .toBodilessEntity();
            return Result.ok();
        } catch (RestClientResponseException e) {
            var reason = e.getResponseBodyAsString();
            return Result.failed(
                    "Apprise answered " + e.getStatusCode().value() + (reason.isBlank() ? "" : ": " + reason.strip()));
        } catch (RestClientException e) {
            return Result.failed(
                    "Apprise could not be reached: " + e.getMostSpecificCause().getMessage());
        }
    }

    /** Whether the sidecar answers, for the header; never says where it is. */
    boolean reachable() {
        var api = client;
        if (api == null) {
            return false;
        }
        try {
            api.get().uri("/status").retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            return false;
        }
    }
}
