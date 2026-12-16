package pl.damreboot.ownledger.documents.internal;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Delete;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * Blobs in a bucket of any S3-compatible store (AWS S3, Backblaze B2, Garage, SeaweedFS, Cloudflare R2). An object is
 * only visible once it is complete, so a reader never sees half a file. SDK failures become {@link IOException}s, as
 * with the file system.
 */
class S3BlobStore implements BlobStore {

    private static final int DELETE_BATCH = 1000;

    private final S3Client s3;
    private final String bucket;

    S3BlobStore(S3Client s3, String bucket) {
        this.s3 = s3;
        this.bucket = bucket;
    }

    @Override
    public void put(String key, Path file, String contentType) throws IOException {
        try {
            s3.putObject(b -> b.bucket(bucket).key(key).contentType(contentType), RequestBody.fromFile(file));
        } catch (SdkException e) {
            throw new IOException("Could not store " + key + " in bucket " + bucket, e);
        }
    }

    @Override
    public void put(String key, byte[] content, String contentType) throws IOException {
        try {
            s3.putObject(b -> b.bucket(bucket).key(key).contentType(contentType), RequestBody.fromBytes(content));
        } catch (SdkException e) {
            throw new IOException("Could not store " + key + " in bucket " + bucket, e);
        }
    }

    @Override
    public InputStream open(String key) throws IOException {
        try {
            return s3.getObject(b -> b.bucket(bucket).key(key));
        } catch (NoSuchKeyException e) {
            throw new NoSuchFileException(key);
        } catch (SdkException e) {
            throw new IOException("Could not read " + key + " from bucket " + bucket, e);
        }
    }

    @Override
    public void deleteAll(String prefix) throws IOException {
        try {
            var keys = new ArrayList<ObjectIdentifier>();
            for (S3Object object : s3.listObjectsV2Paginator(
                            b -> b.bucket(bucket).prefix(prefix))
                    .contents()) {
                keys.add(ObjectIdentifier.builder().key(object.key()).build());
                if (keys.size() == DELETE_BATCH) {
                    delete(keys);
                    keys.clear();
                }
            }
            if (!keys.isEmpty()) {
                delete(keys);
            }
        } catch (SdkException e) {
            throw new IOException("Could not delete " + prefix + " from bucket " + bucket, e);
        }
    }

    private void delete(java.util.List<ObjectIdentifier> keys) {
        s3.deleteObjects(b -> b.bucket(bucket)
                .delete(Delete.builder().objects(keys).quiet(true).build()));
    }
}
