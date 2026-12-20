package com.heroweight.membership.standing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Who is shown Plus, and the moment it ends. */
class StandingTests {

    private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");

    @Test
    void whilePlusIsNotOnOfferOnlySomebodyWhoHasItSeesIt() {
        assertThat(Standing.at(NOW, null, false).shown()).isFalse();
        assertThat(Standing.at(NOW, NOW.minusSeconds(1), false).shown()).isFalse();
        assertThat(Standing.at(NOW, NOW.plusSeconds(1), false).shown()).isTrue();
    }

    @Test
    void onceItIsOnOfferEverybodySeesIt() {
        assertThat(Standing.at(NOW, null, true)).isEqualTo(new Standing(true, false, null));
        assertThat(Standing.at(NOW, NOW.minusSeconds(1), true).shown()).isTrue();
    }

    @Test
    void itLastsUntilItsEndAndNotAMomentLonger() {
        assertThat(Standing.at(NOW, NOW.plusMillis(1), true).active()).isTrue();
        assertThat(Standing.at(NOW, NOW, true).active()).isFalse();
    }
}
