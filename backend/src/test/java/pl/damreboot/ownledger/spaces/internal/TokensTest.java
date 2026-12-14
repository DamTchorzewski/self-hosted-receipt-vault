package pl.damreboot.ownledger.spaces.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TokensTest {

    @Test
    void generatesAPrefixedUrlSafeSecretOf256Bits() {
        var token = Tokens.generate("olt_");
        assertThat(token).startsWith("olt_").matches("olt_[A-Za-z0-9_-]{43}");
        assertThat(Tokens.generate("olt_")).isNotEqualTo(token);
    }

    @Test
    void storesTheSha256InHex() {
        assertThat(Tokens.hash("abc")).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }
}
