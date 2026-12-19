package com.heroweight.quests.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.quests.play.Badges;
import com.heroweight.quests.web.QuestDtos.BadgeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in player's badges. */
@RestController
@RequestMapping("/api/v1/badges")
@Tag(name = "quests")
@SecurityRequirement(name = "accessToken")
class BadgeController {

    private final Badges badges;

    BadgeController(Badges badges) {
        this.badges = badges;
    }

    @GetMapping
    @Operation(
            operationId = "listBadges",
            summary = "Every badge, with the tier the player holds and how far the next one is",
            description = "In a fixed order, also the badges the player has no tier of yet. A tier is awarded "
                    + "and paid a moment after the workout that reached it was stored.")
    List<BadgeResponse> list(@AuthenticationPrincipal CurrentUser caller) {
        return badges.standings(caller.userId()).stream().map(BadgeResponse::of).toList();
    }
}
