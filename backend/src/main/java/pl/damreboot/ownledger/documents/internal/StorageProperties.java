package pl.damreboot.ownledger.documents.internal;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Where files are kept (docs/configuration.md, "Storage"). Empty S3 values mean "not set": the compose file passes
 * every variable, set or not.
 *
 * @param type {@code filesystem} (default) or {@code s3}
 * @param path the directory of the file system store
 */
@ConfigurationProperties("ownledger.storage")
record StorageProperties(
        @DefaultValue("filesystem") Type type,
        @DefaultValue("data/blobs") Path path,
        @DefaultValue S3 s3) {

    enum Type {
        FILESYSTEM,
        S3
    }

    /**
     * @param endpoint the store's URL; empty for AWS S3 itself
     * @param pathStyle {@code https://host/bucket/key} instead of {@code https://bucket.host/key}; most self-hosted
     *     stores need it
     * @param accessKey empty: the AWS default credential chain (environment, profile, instance role)
     */
    record S3(
            @DefaultValue("") String endpoint,
            @DefaultValue("us-east-1") String region,
            @DefaultValue("") String bucket,
            @DefaultValue("") String accessKey,
            @DefaultValue("") String secretKey,
            @DefaultValue("true") boolean pathStyle) {}
}
