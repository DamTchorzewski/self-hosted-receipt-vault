package pl.damreboot.ownledger.documents.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class TitlesTest {

    @Test
    void makesATitleFromAFileName() {
        assertThat(Titles.fromFileName("IMG_2041 paragon-sklep_żuraw.JPG")).isEqualTo("IMG_2041 paragon sklep żuraw");
        assertThat(Titles.fromFileName("C:\\Users\\me\\invoice.pdf")).isEqualTo("invoice");
        assertThat(Titles.fromFileName(".pdf")).isEqualTo(".pdf");
        assertThat(Titles.fromFileName("")).isEqualTo("Untitled document");
    }

    @Test
    void keepsOnlyTheFileNameWithoutControlCharacters() {
        assertThat(Titles.safeFileName("../../etc/passwd")).isEqualTo("passwd");
        assertThat(Titles.safeFileName("a\u0000b\nc.pdf")).isEqualTo("abc.pdf");
        assertThat(Titles.safeFileName("  ")).isEqualTo("document");
    }

    @Test
    void spellsTagsOneWay() {
        assertThat(Titles.tags(List.of(" Car ", "car", "Home  Office", "", "Gwarancja")))
                .containsExactly("car", "home office", "gwarancja");
    }
}
