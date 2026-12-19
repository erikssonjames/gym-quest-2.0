package com.heroweight.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class WordingTests {

    @Test
    void aWordOnTheListIsFoundHoweverItIsDressedUp() {
        assertThat(Wording.isRefused("retard")).isTrue();
        assertThat(Wording.isRefused("You RETARD!")).isTrue();
        assertThat(Wording.isRefused("what a r3t4rd")).isTrue();
        assertThat(Wording.isRefused("rétard")).isTrue();
        assertThat(Wording.isRefused("two retards")).isTrue();
        assertThat(Wording.isRefused("big_retard_99")).isTrue();
        assertThat(Wording.isRefused("ret@rd")).isTrue();
    }

    @Test
    void aWordThatOnlyContainsOneIsLeftAlone() {
        assertThat(Wording.isRefused("Scunthorpe United")).isFalse();
        assertThat(Wording.isRefused("a raccoon in the garden")).isFalse();
        assertThat(Wording.isRefused("Well earned. 5 sets of 8 at 100 kg!")).isFalse();
        assertThat(Wording.isRefused("Thanks @sam!")).isFalse();
        assertThat(Wording.isRefused("")).isFalse();
        assertThat(Wording.isRefused(null)).isFalse();
    }

    @Test
    void checkingRefusesWithACodeTheAppCanReactTo() {
        Wording.check("Nice lift");
        assertThatThrownBy(() -> Wording.check("retard"))
                .isInstanceOfSatisfying(ApiException.class, refused -> assertThat(refused.code()).isEqualTo("wording_refused"));
    }
}
