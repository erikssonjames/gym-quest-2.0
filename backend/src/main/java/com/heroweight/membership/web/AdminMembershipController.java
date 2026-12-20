package com.heroweight.membership.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.membership.standing.MembershipBook;
import com.heroweight.membership.web.MembershipDtos.GrantMembershipRequest;
import com.heroweight.membership.web.MembershipDtos.MembershipResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Plus given by hand: to testers, to make up for something, and for the user test. */
@RestController
@RequestMapping("/api/v1/admin/memberships/{userId}")
@Tag(name = "admin")
@SecurityRequirement(name = "accessToken")
class AdminMembershipController {

    private final MembershipBook book;

    AdminMembershipController(MembershipBook book) {
        this.book = book;
    }

    @GetMapping
    @Operation(operationId = "getPlayerMembership", summary = "Whether an account has HeroWeight Plus")
    MembershipResponse get(@PathVariable UUID userId) {
        return MembershipResponse.of(book.standingOfAccount(userId));
    }

    @PutMapping
    @Operation(
            operationId = "grantMembership",
            summary = "Give an account a tier of HeroWeight Plus until a date",
            description = "Nobody pays for it. It takes the place of what was given before, whichever that was. "
                    + "`invalid_end` for a date that has passed or is more than ten years ahead.")
    MembershipResponse grant(
            @AuthenticationPrincipal CurrentUser admin,
            @PathVariable UUID userId,
            @Valid @RequestBody GrantMembershipRequest request) {
        return MembershipResponse.of(book.grant(admin.userId(), userId, request.tier(), request.until()));
    }

    @DeleteMapping
    @Operation(
            operationId = "endMembership",
            summary = "End the HeroWeight Plus an admin gave",
            description = "It ends now. Fine for an account that has none.")
    MembershipResponse end(@AuthenticationPrincipal CurrentUser admin, @PathVariable UUID userId) {
        return MembershipResponse.of(book.end(admin.userId(), userId));
    }
}
