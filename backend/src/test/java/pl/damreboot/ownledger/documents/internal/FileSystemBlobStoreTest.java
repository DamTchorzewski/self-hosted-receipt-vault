package pl.damreboot.ownledger.documents.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileSystemBlobStoreTest {

    @TempDir
    Path root;

    @Test
    void storesReadsAndDeletesByPrefix() throws Exception {
        var store = new FileSystemBlobStore(root);
        store.put("spaces/a/documents/1/original", bytes("one"), "application/pdf");
        store.put("spaces/a/documents/1/thumbnail.jpg", bytes("thumb"), "image/jpeg");
        store.put("spaces/a/documents/2/original", bytes("two"), "application/pdf");

        try (var in = store.open("spaces/a/documents/1/original")) {
            assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("one");
        }
        store.deleteAll("spaces/a/documents/1/");
        assertThatThrownBy(() -> store.open("spaces/a/documents/1/original")).isInstanceOf(NoSuchFileException.class);
        try (var other = store.open("spaces/a/documents/2/original")) {
            assertThat(other).hasContent("two");
        }
        store.deleteAll("spaces/b/");
    }

    @Test
    void storesAFileWithoutLeavingTemporaryFiles() throws Exception {
        var store = new FileSystemBlobStore(root.resolve("blobs"));
        var source = Files.writeString(root.resolve("upload.bin"), "content");
        store.put("spaces/a/documents/1/original", source, "application/pdf");
        try (var files = Files.walk(root.resolve("blobs"))) {
            assertThat(files.filter(Files::isRegularFile)
                            .map(p -> p.getFileName().toString()))
                    .containsExactly("original");
        }
    }

    @Test
    void neverLeavesTheRoot() throws Exception {
        var store = new FileSystemBlobStore(root.resolve("blobs"));
        for (var key : new String[] {"../outside", "/etc/passwd", "a//b", "a\\b", "", "spaces/../../x"}) {
            assertThatThrownBy(() -> store.put(key, bytes("x"), "text/plain"))
                    .as(key)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
