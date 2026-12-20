package com.heroweight.membership.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.membership.standing.MembershipBook;
import com.heroweight.membership.web.MembershipDtos.MembershipResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** A player's own HeroWeight Plus. It is under /me, so a banned account reaches what it pays for. */
@RestController
@RequestMapping("/api/v1/me/membership")
@Tag(name = "membership")
@SecurityRequirement(name = "accessToken")
class MembershipController {

    private final MembershipBook book;

    MembershipController(MembershipBook book) {
        this.book = book;
    }

    @GetMapping
    @Operation(
            operationId = "getMembership",
            summary = "Whether the player has HeroWeight Plus, which tier, and until when",
            description = "What only members get answers `membership_required` (402) to anybody else.")
    MembershipResponse get(@AuthenticationPrincipal CurrentUser caller) {
        return MembershipResponse.of(book.standingOf(caller.userId()));
    }
}
