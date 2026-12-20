package com.heroweight.membership.web;

import com.heroweight.membership.Tier;
import com.heroweight.membership.standing.Standing;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/** Request and response bodies of the membership endpoints. */
final class MembershipDtos {

    private MembershipDtos() {}

    @Schema(name = "Membership")
    record MembershipResponse(
            @Schema(
                            requiredMode = RequiredMode.REQUIRED,
                            description =
                                    "Whether the app shows Plus to this player at all. It stays out of sight until "
                                            + "Plus is on offer, except for somebody who has it.")
                    boolean shown,
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whether the player has Plus right now.")
                    boolean active,
            @Schema(description = "Which one they have, or had. Left out for a player who never had it.")
                    Tier tier,
            @Schema(description = "When it ends, or ended. Left out for a player who never had it.")
                    Instant until) {

        static MembershipResponse of(Standing standing) {
            return new MembershipResponse(standing.shown(), standing.active(), standing.tier(), standing.until());
        }
    }

    record GrantMembershipRequest(
            @NotNull Tier tier,
            @NotNull @Schema(description = "When it ends, at most ten years ahead.") Instant until) {}
}
