package pl.damreboot.ownledger.documents.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileTypesTest {

    @TempDir
    Path dir;

    private final FileTypes types = new FileTypes();

    @Test
    void goesByTheBytesNotTheName() throws Exception {
        var html = Files.writeString(dir.resolve("receipt.pdf"), "<html><script>alert(1)</script></html>");
        assertThat(types.detect(html)).isEqualTo("text/html");
        assertThat(FileTypes.supported(types.detect(html))).isFalse();

        var pdf = Files.writeString(dir.resolve("upload.bin"), "%PDF-1.7\n%âãÏÓ\n");
        assertThat(types.detect(pdf)).isEqualTo("application/pdf");

        var png = Files.write(dir.resolve("x"), new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 0});
        assertThat(types.detect(png)).isEqualTo("image/png");
    }

    @Test
    void acceptsDocumentsAndPhotosOnly() {
        assertThat(FileTypes.supported("application/pdf")).isTrue();
        assertThat(FileTypes.supported("image/jpeg")).isTrue();
        assertThat(FileTypes.supported("image/svg+xml")).isFalse();
        assertThat(FileTypes.supported("application/octet-stream")).isFalse();
    }
}
