package pl.damreboot.ownledger.documents.internal;

import java.io.IOException;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/** Chooses the blob store from {@code ownledger.storage.type} (ADR 0003). */
@Configuration(proxyBeanMethods = false)
class StorageConfiguration {

    private static final Logger log = LoggerFactory.getLogger(StorageConfiguration.class);

    @Bean
    BlobStore blobStore(StorageProperties storage) throws IOException {
        return switch (storage.type()) {
            case FILESYSTEM -> {
                var store = new FileSystemBlobStore(storage.path());
                log.info("Files are kept in {}", storage.path().toAbsolutePath().normalize());
                yield store;
            }
            case S3 -> {
                var s3 = storage.s3();
                if (s3.bucket().isBlank()) {
                    throw new IllegalStateException(
                            "OWNLEDGER_STORAGE_TYPE=s3 needs OWNLEDGER_S3_BUCKET (docs/configuration.md, Storage)");
                }
                log.info("Files are kept in the S3 bucket {}", s3.bucket());
                yield new S3BlobStore(client(s3), s3.bucket());
            }
        };
    }

    static S3Client client(StorageProperties.S3 s3) {
        var builder = S3Client.builder().region(Region.of(s3.region())).forcePathStyle(s3.pathStyle());
        if (!s3.endpoint().isBlank()) {
            builder.endpointOverride(URI.create(s3.endpoint()));
        }
        if (!s3.accessKey().isBlank()) {
            builder.credentialsProvider(
                    StaticCredentialsProvider.create(AwsBasicCredentials.create(s3.accessKey(), s3.secretKey())));
        } else {
            builder.credentialsProvider(DefaultCredentialsProvider.builder().build());
        }
        return builder.build();
    }
}
