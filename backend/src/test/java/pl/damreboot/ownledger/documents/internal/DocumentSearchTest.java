package pl.damreboot.ownledger.documents.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DocumentSearchTest {

    @Test
    void turnsWordsIntoAPrefixQuery() {
        assertThat(DocumentSearch.prefixQuery("Piła  łańcuch!")).isEqualTo("(piła:* | pić) & łańcuch:*");
        assertThat(DocumentSearch.prefixQuery("XQ-2026")).isEqualTo("xq:* & 2026:*");
    }

    @Test
    void neverPassesQuerySyntaxThrough() {
        assertThat(DocumentSearch.prefixQuery("a' | !b & (c):*")).isEqualTo("a:* & b:* & c:*");
        assertThat(DocumentSearch.prefixQuery("!!! ---")).isNull();
        assertThat(DocumentSearch.prefixQuery(null)).isNull();
    }

    @Test
    void takesAtMostEightWords() {
        assertThat(DocumentSearch.prefixQuery("a b c d e f g h i j"))
                .isEqualTo("a:* & b:* & c:* & d:* & e:* & f:* & g:* & h:*");
    }
}
