package pl.damreboot.ownledger.documents.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class KindsTest {

    private static final Path SET = Path.of("src/test/resources/extraction");
    private static final Pattern EXPECTED = Pattern.compile("-(receipt|invoice|warranty)-");

    /** Every document of the extraction design set is filed by its own text as its file name says. */
    @Test
    void filesTheExtractionSetByItsText() throws IOException {
        try (var files = Files.list(SET)) {
            var checked = files.filter(f -> f.toString().endsWith(".txt"))
                    .peek(file -> {
                        try {
                            var raw = Files.readString(file, StandardCharsets.UTF_8);
                            var text = raw.substring(0, raw.indexOf("=== expected"));
                            var name = EXPECTED.matcher(file.getFileName().toString());
                            assertThat(name.find()).as(file.toString()).isTrue();
                            var expected = Document.Kind.valueOf(name.group(1).toUpperCase(java.util.Locale.ROOT));
                            assertThat(Kinds.guess(text))
                                    .as(file.getFileName().toString())
                                    .isEqualTo(expected);
                        } catch (IOException e) {
                            throw new java.io.UncheckedIOException(e);
                        }
                    })
                    .count();
            assertThat(checked).isEqualTo(20);
        }
    }

    @Test
    void saysNothingWhenTheTextIsUnclear() {
        assertThat(Kinds.guess(null)).isNull();
        assertThat(Kinds.guess("  ")).isNull();
        assertThat(Kinds.guess("Notatki z zebrania, 12 maja")).isNull();
        assertThat(Kinds.guess("INSTRUKCJA OBSŁUGI\nWiertarka udarowa")).isEqualTo(Document.Kind.MANUAL);
    }
}
