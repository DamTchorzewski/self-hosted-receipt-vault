package pl.damreboot.ownledger.documents.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * The S3-compatible store against Adobe's S3Mock, an S3 API server made for tests (ADR 0003: any S3-compatible store,
 * no MinIO required).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class S3BlobStoreIT {

    private static final String BUCKET = "ownledger";

    private final GenericContainer<?> s3mock = new GenericContainer<>("adobe/s3mock:5.2.3")
            .withExposedPorts(9090)
            .waitingFor(Wait.forHttp("/").forPort(9090).forStatusCodeMatching(code -> code < 500));

    private S3Client client;
    private S3BlobStore store;

    @BeforeAll
    void start() {
        s3mock.start();
        var properties = new StorageProperties.S3(
                "http://" + s3mock.getHost() + ":" + s3mock.getMappedPort(9090),
                "us-east-1",
                BUCKET,
                "test-access-key",
                "test-secret-key",
                true);
        client = StorageConfiguration.client(properties);
        client.createBucket(b -> b.bucket(BUCKET));
        store = new S3BlobStore(client, BUCKET);
    }

    @AfterAll
    void stop() {
        client.close();
        s3mock.stop();
    }

    @Test
    void storesReadsAndDeletesByPrefix(@TempDir Path dir) throws Exception {
        var file = Files.writeString(dir.resolve("receipt.pdf"), "%PDF-1.7 receipt");
        store.put("spaces/a/documents/1/original", file, "application/pdf");
        store.put("spaces/a/documents/1/thumbnail.jpg", bytes("thumb"), "image/jpeg");
        store.put("spaces/a/documents/2/original", bytes("two"), "application/pdf");
        store.put("spaces/b/documents/3/original", bytes("other space"), "application/pdf");

        try (var in = store.open("spaces/a/documents/1/original")) {
            assertThat(in).hasContent("%PDF-1.7 receipt");
        }
        store.deleteAll("spaces/a/documents/1/");
        assertThatThrownBy(() -> store.open("spaces/a/documents/1/thumbnail.jpg"))
                .isInstanceOf(NoSuchFileException.class);

        store.deleteAll("spaces/a/");
        assertThatThrownBy(() -> store.open("spaces/a/documents/2/original")).isInstanceOf(NoSuchFileException.class);
        try (var in = store.open("spaces/b/documents/3/original")) {
            assertThat(in).hasContent("other space");
        }
    }

    @Test
    void deletesMoreThanOneBatch() throws Exception {
        for (int i = 0; i < 1005; i++) {
            store.put("spaces/many/documents/" + i + "/original", bytes("x"), "application/pdf");
        }
        store.deleteAll("spaces/many/");
        var left = client.listObjectsV2(b -> b.bucket(BUCKET).prefix("spaces/many/"))
                .keyCount();
        assertThat(left).isZero();
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
