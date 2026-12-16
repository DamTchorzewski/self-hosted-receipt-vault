package pl.damreboot.ownledger;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The OpenAPI contract the web app is typed against ({@code web/src/api/openapi.json}) must equal what the running API
 * publishes. {@code pnpm api:contract} rewrites the file and the TypeScript types after a change.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
class OpenApiContractIT {

    private static final Path CONTRACT = Path.of("../web/src/api/openapi.json");

    private static final ObjectMapper JSON =
            JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    @Autowired
    RestTestClient http;

    @Test
    void committedContractMatchesTheApi() throws IOException {
        var body = http.get()
                .uri("/v3/api-docs")
                .exchange()
                .expectStatus()
                .isOk()
                .returnResult(String.class)
                .getResponseBody();
        assertThat(body).isNotNull();
        var live = normalise(JSON.readTree(body));

        if (Boolean.getBoolean("ownledger.updateContract")) {
            Files.writeString(CONTRACT, JSON.writeValueAsString(live) + "\n", StandardCharsets.UTF_8);
            return;
        }
        assertThat(CONTRACT).as("run `pnpm api:contract` to create it").exists();
        var committed = JSON.readTree(Files.readString(CONTRACT, StandardCharsets.UTF_8));
        assertThat(committed)
                .as("the API changed: run `pnpm api:contract` and commit the contract with the code")
                .isEqualTo(live);
    }

    /** The server URL contains the random test port; it is not part of the contract. */
    private static JsonNode normalise(JsonNode spec) {
        if (spec instanceof tools.jackson.databind.node.ObjectNode object) {
            object.remove("servers");
        }
        return spec;
    }
}
