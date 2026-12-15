package pl.damreboot.ownledger.documents.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LemmasTest {

    @Test
    void findsTheDictionaryFormOfPolishWords() {
        assertThat(Lemmas.forWord("piłę")).contains("piła");
        assertThat(Lemmas.forWord("piły")).contains("piła");
        assertThat(Lemmas.forWord("gwarancji")).contains("gwarancja");
        assertThat(Lemmas.forWord("xyzzyq")).isEmpty();
    }

    @Test
    void keepsOnlyFormsThatDifferFromTheWordsEachOnce() {
        var lemmas = Lemmas.of("Paragon za piły", "narzędzia", "Dwie piły i gwarancji brak");
        assertThat(lemmas).isNotNull();
        assertThat(java.util.List.of(java.util.regex.Pattern.compile(" ").split(lemmas)))
                .contains("piła", "gwarancja", "narzędzie")
                .doesNotHaveDuplicates();
        assertThat(Lemmas.of(null, "", "123 4")).isNull();
    }

    @Test
    void searchWordsMatchAnyOfTheirForms() {
        assertThat(DocumentSearch.prefixQuery("piłę")).contains("piłę:*").contains("piła");
        assertThat(DocumentSearch.prefixQuery("xyzzyq")).isEqualTo("xyzzyq:*");
    }
}
