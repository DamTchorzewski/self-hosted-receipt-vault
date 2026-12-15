package pl.damreboot.ownledger.documents.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TextReaderTest {

    @Test
    void cleansTextForTheDatabase() {
        assertThat(TextReader.clean("  SUMA\u0000 PLN   \r\n\n\n\n\nGwarancja  \n"))
                .isEqualTo("SUMA PLN\n\nGwarancja");
    }

    @Test
    void treatsWhitespaceAsNoText() {
        assertThat(TextReader.clean(" \n\t\n")).isNull();
    }

    @Test
    void capsVeryLongText() {
        assertThat(TextReader.clean("x".repeat(TextReader.MAX_TEXT + 10))).hasSize(TextReader.MAX_TEXT);
    }
}
