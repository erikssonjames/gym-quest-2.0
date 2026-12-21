package com.heroweight.social.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.social.feed.Feed;
import com.heroweight.social.graph.Graph;
import com.heroweight.social.graph.Players;
import com.heroweight.social.profile.Profiles;
import com.heroweight.social.web.SocialDtos.FeedPageResponse;
import com.heroweight.social.web.SocialDtos.PlayerCardResponse;
import com.heroweight.social.web.SocialDtos.PlayerPageResponse;
import com.heroweight.social.web.SocialDtos.ProfileProgressResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Other players: finding them, their pages, following them and blocking them. */
@RestController
@RequestMapping("/api/v1/players")
@Tag(name = "social")
@SecurityRequirement(name = "accessToken")
class PlayerController {

    private final Players players;
    private final Graph graph;
    private final Feed feed;
    private final Profiles profiles;

    PlayerController(Players players, Graph graph, Feed feed, Profiles profiles) {
        this.players = players;
        this.graph = graph;
        this.feed = feed;
        this.profiles = profiles;
    }

    @GetMapping
    @Operation(
            operationId = "findPlayers",
            summary = "Find players by the start of their username",
            description = "In the order of their names, 50 at most, without the reader. A player without a "
                    + "username is not found, and neither is a banned one or one on the other side of a block.")
    List<PlayerCardResponse> find(
            @AuthenticationPrincipal CurrentUser caller,
            @Parameter(description = "How the username starts: 1 to 20 letters, digits or underscores.") @RequestParam
                    String username) {
        return players.find(caller.userId(), username).stream()
                .map(PlayerCardResponse::of)
                .toList();
    }

    @GetMapping("/{userId}")
    @Operation(
            operationId = "getPlayer",
            summary = "A player's page",
            description = "Their name, level and rank, and how the reader stands to them. `player_not_found` "
                    + "for a player who is not there, who is banned, or who has blocked the reader.")
    PlayerPageResponse page(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID userId) {
        return PlayerPageResponse.of(players.page(caller.userId(), userId));
    }

    @GetMapping("/{userId}/progress")
    @Operation(
            operationId = "getPlayerProgress",
            summary = "The game side of a player's profile",
            description = "Their levels, skills, streak, badges and latest records. Everybody may see them, also "
                    + "of a private account. `player_not_found` as for the page; `account_private` for a player "
                    + "the reader has blocked.")
    ProfileProgressResponse progress(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID userId) {
        return ProfileProgressResponse.of(profiles.of(caller.userId(), userId));
    }

    @GetMapping("/{userId}/posts")
    @Operation(
            operationId = "listPlayerPosts",
            summary = "A player's posts, the newest first",
            description = "`account_private` for a private account the reader does not follow, and for a "
                    + "player the reader has blocked.")
    FeedPageResponse posts(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable UUID userId,
            @Parameter(description = "The `next` of the stretch before. Left out, the newest posts.")
                    @RequestParam(required = false)
                    UUID before) {
        return FeedPageResponse.of(feed.of(caller.userId(), userId, before));
    }

    @GetMapping("/{userId}/followers")
    @Operation(
            operationId = "listFollowers",
            summary = "Who follows a player",
            description = "The latest first, 50 at most. `account_private` when the reader may not know.")
    List<PlayerCardResponse> followers(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID userId) {
        return players.followersOf(caller.userId(), userId).stream()
                .map(PlayerCardResponse::of)
                .toList();
    }

    @GetMapping("/{userId}/following")
    @Operation(
            operationId = "listFollowing",
            summary = "Whom a player follows",
            description = "The latest first, 50 at most. `account_private` when the reader may not know.")
    List<PlayerCardResponse> following(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID userId) {
        return players.followedBy(caller.userId(), userId).stream()
                .map(PlayerCardResponse::of)
                .toList();
    }

    @PutMapping("/{userId}/follow")
    @Operation(
            operationId = "followPlayer",
            summary = "Follow a player, or ask to",
            description = "A public account is followed at once. A private one is asked: the answer says "
                    + "REQUESTED until its owner accepts. Doing it again changes nothing. "
                    + "`cannot_follow_self`; `player_not_found` also for a player on the other side of a block.")
    PlayerPageResponse follow(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID userId) {
        graph.follow(caller.userId(), userId);
        return PlayerPageResponse.of(players.page(caller.userId(), userId));
    }

    @DeleteMapping("/{userId}/follow")
    @Operation(
            operationId = "unfollowPlayer",
            summary = "Stop following a player, or take a request back",
            description = "Fine when there was nothing to end.")
    PlayerPageResponse unfollow(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID userId) {
        graph.unfollow(caller.userId(), userId);
        return PlayerPageResponse.of(players.page(caller.userId(), userId));
    }

    @DeleteMapping("/{userId}/follower")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "removeFollower",
            summary = "Remove somebody who follows the reader, or turn their request down",
            description = "They are not told. Fine when they did not follow.")
    void removeFollower(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID userId) {
        graph.removeFollower(caller.userId(), userId);
    }

    @PutMapping("/{userId}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "blockPlayer",
            summary = "Block a player",
            description = "Neither sees the other from then on: not the page, not the posts, not the comments. "
                    + "Whatever follow there was between the two ends. Doing it again changes nothing. "
                    + "`cannot_block_self`, `player_not_found`.")
    void block(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID userId) {
        graph.block(caller.userId(), userId);
    }

    @DeleteMapping("/{userId}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "unblockPlayer",
            summary = "End a block",
            description = "The follows it ended do not come back. Fine when there was none.")
    void unblock(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID userId) {
        graph.unblock(caller.userId(), userId);
    }
}
