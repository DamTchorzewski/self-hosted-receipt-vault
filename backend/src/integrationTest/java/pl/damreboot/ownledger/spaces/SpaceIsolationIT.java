package pl.damreboot.ownledger.spaces;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.LinkedMultiValueMap;
import pl.damreboot.ownledger.TestcontainersConfiguration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tenant isolation, proven for every endpoint the API has under {@code /api/spaces/{spaceId}}: the list comes from the
 * published OpenAPI contract, so a new endpoint is tested the moment it exists. For each one:
 *
 * <ul>
 *   <li>a signed-in user who is not a member gets 404 {@code space-not-found}, the same as for a space that does not
 *       exist;
 *   <li>a member with a lower role than the endpoint's {@code x-space-role} gets 403;
 *   <li>a member with the role (or a higher one) gets past the check;
 *   <li>nobody signed in gets 401.
 * </ul>
 *
 * Each case gets a fresh space, so an allowed DELETE cannot disturb the next case.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpaceIsolationIT {

    private static final List<String> ROLES = List.of("VIEWER", "EDITOR", "OWNER");

    @Autowired
    RestTestClient http;

    @Autowired
    JdbcTemplate jdbc;

    private SpaceFixtures fixtures;
    private List<Endpoint> endpoints;

    /** @param multipart the operation takes a file upload ({@code multipart/form-data}) */
    record Endpoint(HttpMethod method, String path, String role, boolean multipart) {
        @Override
        public String toString() {
            return method + " " + path + " (" + role + ")";
        }
    }

    @BeforeAll
    void readTheContract() {
        fixtures = new SpaceFixtures(jdbc);
        var body = http.get()
                .uri("/v3/api-docs")
                .exchange()
                .returnResult(String.class)
                .getResponseBody();
        JsonNode spec = JsonMapper.builder().build().readTree(body);
        endpoints = new ArrayList<>();
        for (var path : spec.get("paths").properties()) {
            if (!path.getKey().contains("{spaceId}")) {
                continue;
            }
            for (var operation : path.getValue().properties()) {
                var role = operation.getValue().path("x-space-role").asString("");
                var multipart = operation
                        .getValue()
                        .path("requestBody")
                        .path("content")
                        .has(MediaType.MULTIPART_FORM_DATA_VALUE);
                endpoints.add(new Endpoint(
                        HttpMethod.valueOf(operation.getKey().toUpperCase(java.util.Locale.ROOT)),
                        path.getKey(),
                        role,
                        multipart));
            }
        }
    }

    @Test
    void everySpaceEndpointDeclaresItsRole() {
        assertThat(endpoints).isNotEmpty();
        assertThat(endpoints)
                .as("an endpoint under {spaceId} without x-space-role does not take a SpaceContext")
                .allSatisfy(endpoint -> assertThat(endpoint.role()).isIn(ROLES));
    }

    @TestFactory
    Stream<DynamicTest> aNonMemberCannotTellTheSpaceExists() {
        return endpoints.stream()
                .map(endpoint -> DynamicTest.dynamicTest(endpoint.toString(), () -> {
                    var owner = fixtures.user("Owner");
                    var outsider = fixtures.user("Outsider");
                    fixtures.space("Outsider's own", outsider);
                    var space = fixtures.space("Private", owner);

                    var foreign = call(endpoint, space, outsider);
                    assertThat(foreign.status()).as("member of another space").isEqualTo(404);
                    assertThat(foreign.body()).contains("\"space-not-found\"");

                    var missing = call(endpoint, UUID.randomUUID(), outsider);
                    assertThat(missing.status()).isEqualTo(404);
                    assertThat(missing.body()).isEqualTo(foreign.body());
                }));
    }

    @TestFactory
    Stream<DynamicTest> eachRoleGetsExactlyWhatItMay() {
        return endpoints.stream()
                .flatMap(endpoint -> ROLES.stream()
                        .map(role -> DynamicTest.dynamicTest(endpoint + " as " + role, () -> {
                            var owner = fixtures.user("Owner");
                            var member = fixtures.user(role);
                            var space = fixtures.space("Shared", owner);
                            fixtures.member(space, member, role);
                            var response = call(endpoint, space, member);
                            var allowed = ROLES.indexOf(role) >= ROLES.indexOf(endpoint.role());
                            if (allowed) {
                                assertThat(response.status())
                                        .as(response.body())
                                        .isNotIn(401, 403);
                                assertThat(response.body()).doesNotContain("\"space-not-found\"");
                            } else {
                                assertThat(response.status())
                                        .as(response.body())
                                        .isEqualTo(403);
                                assertThat(response.body()).contains("\"role-too-low\"");
                            }
                        })));
    }

    @TestFactory
    Stream<DynamicTest> nobodySignedInGets401() {
        return endpoints.stream()
                .map(endpoint -> DynamicTest.dynamicTest(endpoint.toString(), () -> {
                    var owner = fixtures.user("Owner");
                    var space = fixtures.space("Private", owner);
                    var request = http.method(endpoint.method()).uri(expand(endpoint.path(), space));
                    var status = (endpoint.method().equals(HttpMethod.GET)
                                    ? request
                                    : request.contentType(MediaType.APPLICATION_JSON)
                                            .body("{}"))
                            .exchange()
                            .returnResult(String.class)
                            .getStatus()
                            .value();
                    // A write without a session also lacks the XSRF token: 403 before 401 is just as closed.
                    assertThat(status).isIn(401, 403);
                }));
    }

    @Test
    void aWrongTokenIsRefusedNotTreatedAsAnonymous() {
        var status = http.get()
                .uri("/api/me")
                .header("Authorization", "Bearer olt_not-a-token")
                .exchange()
                .returnResult(String.class)
                .getStatus()
                .value();
        assertThat(status).isEqualTo(401);
    }

    private record Response(int status, String body) {}

    private Response call(Endpoint endpoint, UUID space, SpaceFixtures.Caller caller) {
        var request = http.method(endpoint.method())
                .uri(expand(endpoint.path(), space))
                .header("Authorization", caller.bearer());
        RestTestClient.RequestHeadersSpec<?> spec;
        if (endpoint.method().equals(HttpMethod.GET) || endpoint.method().equals(HttpMethod.DELETE)) {
            spec = request;
        } else if (endpoint.multipart()) {
            // A file that is not a document: an allowed caller gets past the role check to the 415.
            var parts = new LinkedMultiValueMap<String, Object>();
            parts.add("file", new ByteArrayResource("not a document".getBytes(StandardCharsets.UTF_8)) {
                @Override
                public String getFilename() {
                    return "note.txt";
                }
            });
            spec = request.contentType(MediaType.MULTIPART_FORM_DATA).body(parts);
        } else {
            spec = request.contentType(MediaType.APPLICATION_JSON).body("{}");
        }
        var result = spec.exchange().returnResult(String.class);
        var body = result.getResponseBody();
        return new Response(result.getStatus().value(), body != null ? body : "");
    }

    /** {spaceId} is the space under test; any other id is a random one (its own 404 is not a space check). */
    private static String expand(String path, UUID space) {
        return path.replace("{spaceId}", space.toString())
                .replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
    }
}
