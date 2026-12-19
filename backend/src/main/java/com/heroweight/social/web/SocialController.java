package com.heroweight.social.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.social.graph.Graph;
import com.heroweight.social.graph.Players;
import com.heroweight.social.report.Reports;
import com.heroweight.social.web.SocialDtos.FollowRequestResponse;
import com.heroweight.social.web.SocialDtos.PlayerCardResponse;
import com.heroweight.social.web.SocialDtos.ReportRequest;
import com.heroweight.social.web.SocialDtos.SettingsRequest;
import com.heroweight.social.web.SocialDtos.SettingsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The player's own side of the graph: privacy, the requests that wait for them, their blocks, and reporting. */
@RestController
@RequestMapping("/api/v1/social")
@Tag(name = "social")
@SecurityRequirement(name = "accessToken")
class SocialController {

    private final Graph graph;
    private final Players players;
    private final Reports reports;

    SocialController(Graph graph, Players players, Reports reports) {
        this.graph = graph;
        this.players = players;
        this.reports = reports;
    }

    @GetMapping("/settings")
    @Operation(operationId = "getSocialSettings", summary = "Who may see the player, and how many ask to")
    SettingsResponse settings(@AuthenticationPrincipal CurrentUser caller) {
        return new SettingsResponse(
                graph.isPrivate(caller.userId()),
                graph.postsMilestones(caller.userId()),
                graph.requestCount(caller.userId()));
    }

    @PutMapping("/settings")
    @Operation(
            operationId = "updateSocialSettings",
            summary = "Make the account private or public, and switch the automatic posts",
            description = "Whoever follows the account keeps following. An account that becomes public lets "
                    + "in everybody who was waiting. With the automatic posts off, nothing is posted for the "
                    + "player from then on; what is on the feed stays, and what is reached meanwhile is not "
                    + "posted later.")
    SettingsResponse update(@AuthenticationPrincipal CurrentUser caller, @Valid @RequestBody SettingsRequest request) {
        graph.setPrivate(caller.userId(), request.privateAccount());
        if (request.postsMilestones() != null) {
            graph.setPostsMilestones(caller.userId(), request.postsMilestones());
        }
        return settings(caller);
    }

    @GetMapping("/follow-requests")
    @Operation(
            operationId = "listFollowRequests",
            summary = "Who has asked to follow the player",
            description = "The latest first, 50 at most. Only a private account gets requests.")
    List<FollowRequestResponse> requests(@AuthenticationPrincipal CurrentUser caller) {
        return players.requestsTo(caller.userId()).stream()
                .map(FollowRequestResponse::of)
                .toList();
    }

    @PutMapping("/follow-requests/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "acceptFollowRequest",
            summary = "Let somebody who asked follow",
            description = "Accepting twice changes nothing. `request_not_found` when they have not asked. To "
                    + "turn a request down, remove them as a follower.")
    void accept(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID userId) {
        graph.accept(caller.userId(), userId);
    }

    @GetMapping("/blocks")
    @Operation(operationId = "listBlocks", summary = "Whom the player has blocked, the latest first")
    List<PlayerCardResponse> blocks(@AuthenticationPrincipal CurrentUser caller) {
        return players.blockedBy(caller.userId()).stream()
                .map(PlayerCardResponse::of)
                .toList();
    }

    @PutMapping("/reports/{reportId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "report",
            summary = "Report a post, a comment or a player",
            description = "The phone names the report (UUIDv7), so sending it again changes nothing, and "
                    + "neither does reporting the same thing twice. It waits for a reviewer; upheld, a post "
                    + "or a comment is removed. The reporter is told how it went, in their "
                    + "notifications. `post_not_found`, "
                    + "`comment_not_found` or `player_not_found` for something the reporter cannot see, "
                    + "`cannot_report_self`, and `too_many_reports` after 20 in a day.")
    void report(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportRequest request) {
        reports.report(
                caller.userId(), reportId, request.subject(), request.subjectId(), request.reason(), request.note());
    }
}
