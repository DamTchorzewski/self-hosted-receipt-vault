package pl.damreboot.ownledger.documents.internal;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.apache.tika.Tika;
import org.springframework.stereotype.Component;

/**
 * What a file is, from its bytes (Tika's magic numbers), never from the name or the type the browser sent: the type is
 * stored and sent back as Content-Type, so only these few can be trusted to render harmlessly.
 */
@Component
class FileTypes {

    static final String PDF = "application/pdf";
    static final Set<String> IMAGES = Set.of("image/jpeg", "image/png", "image/tiff", "image/webp");

    private final Tika tika = new Tika();

    String detect(Path file) throws IOException {
        try (var in = new BufferedInputStream(Files.newInputStream(file))) {
            return tika.detect(in);
        }
    }

    static boolean supported(String type) {
        return PDF.equals(type) || IMAGES.contains(type);
    }
}
