package pl.damreboot.ownledger.spaces.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RoleTest {

    @Test
    void eachRoleIncludesTheOnesBelowIt() {
        assertThat(Role.OWNER.includes(Role.EDITOR)).isTrue();
        assertThat(Role.OWNER.includes(Role.VIEWER)).isTrue();
        assertThat(Role.EDITOR.includes(Role.VIEWER)).isTrue();
        assertThat(Role.EDITOR.includes(Role.EDITOR)).isTrue();
    }

    @Test
    void noRoleIncludesAHigherOne() {
        assertThat(Role.VIEWER.includes(Role.EDITOR)).isFalse();
        assertThat(Role.EDITOR.includes(Role.OWNER)).isFalse();
    }
}
