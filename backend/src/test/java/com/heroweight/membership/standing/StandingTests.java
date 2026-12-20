package com.heroweight.membership.standing;

import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.membership.Tier;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Who is shown Plus, and the moment it ends. */
class StandingTests {

    private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");

    @Test
    void whilePlusIsNotOnOfferOnlySomebodyWhoHasItSeesIt() {
        assertThat(Standing.without(false).shown()).isFalse();
        assertThat(Standing.at(NOW, Tier.LITE, NOW.minusSeconds(1), false).shown()).isFalse();
        assertThat(Standing.at(NOW, Tier.LITE, NOW.plusSeconds(1), false).shown()).isTrue();
    }

    @Test
    void onceItIsOnOfferEverybodySeesIt() {
        assertThat(Standing.without(true)).isEqualTo(new Standing(true, false, null, null));
        assertThat(Standing.at(NOW, Tier.MAX, NOW.minusSeconds(1), true).shown()).isTrue();
    }

    @Test
    void itLastsUntilItsEndAndNotAMomentLonger() {
        assertThat(Standing.at(NOW, Tier.PLUS, NOW.plusMillis(1), true).active()).isTrue();
        assertThat(Standing.at(NOW, Tier.PLUS, NOW, true).active()).isFalse();
    }
}
