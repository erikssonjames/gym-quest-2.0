package com.heroweight.records.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.records.Division;
import com.heroweight.records.leaderboard.Leaderboards;
import com.heroweight.records.web.RecordDtos.BoardResponse;
import com.heroweight.records.web.RecordDtos.DivisionRequest;
import com.heroweight.records.web.RecordDtos.OverviewResponse;
import com.heroweight.records.web.RecordDtos.RecordVideoResponse;
import com.heroweight.records.web.RecordDtos.SubmitRequest;
import com.heroweight.records.web.RecordDtos.TableResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The leaderboards: reading them, choosing a division, and handing in a video of a set. */
@RestController
@RequestMapping("/api/v1/leaderboards")
@Tag(name = "records")
@SecurityRequirement(name = "accessToken")
class LeaderboardController {

    private final Leaderboards leaderboards;

    LeaderboardController(Leaderboards leaderboards) {
        this.leaderboards = leaderboards;
    }

    @GetMapping
    @Operation(
            operationId = "listLeaderboards",
            summary = "Every leaderboard, with where the player stands on each",
            description = "A set gets on a leaderboard when its player hands in a video of it and a reviewer "
                    + "accepts the video.")
    OverviewResponse overview(@AuthenticationPrincipal CurrentUser caller) {
        return OverviewResponse.of(leaderboards.overview(caller.userId()), caller.userId());
    }

    @PutMapping("/division")
    @Operation(
            operationId = "chooseDivision",
            summary = "Choose where the player competes",
            description = "Everybody is ranked on the open boards. A player who chooses WOMEN is ranked on the "
                    + "women's boards as well, with every set of theirs that was accepted. Choosing the same "
                    + "again changes nothing.")
    OverviewResponse compete(@AuthenticationPrincipal CurrentUser caller, @Valid @RequestBody DivisionRequest request) {
        leaderboards.compete(caller.userId(), request.division());
        return OverviewResponse.of(leaderboards.overview(caller.userId()), caller.userId());
    }

    @GetMapping("/{boardId}")
    @Operation(
            operationId = "getLeaderboard",
            summary = "One leaderboard in one division",
            description = "Its first places and the reader's own. A player is on it with the best of their "
                    + "accepted sets; of two that are level, the earlier one ranks higher. Players a sanction "
                    + "leaves out of leaderboards are not on it. `board_not_found` for an unknown board.")
    TableResponse table(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable String boardId,
            @Parameter(description = "Left out, the open board.") @RequestParam(defaultValue = "OPEN")
                    Division division) {
        return TableResponse.of(leaderboards.table(caller.userId(), boardId, division), caller.userId());
    }

    @GetMapping("/{boardId}/submissions/{submissionId}/video")
    @Operation(
            operationId = "getRecordVideo",
            summary = "The video a place on a leaderboard rests on",
            description = "For anybody who can read the board: the video of a set that a reviewer accepted and "
                    + "that stands on it. `video_not_found` for a video that still waits or was turned down, "
                    + "and for a set that no longer stands.")
    RecordVideoResponse video(@PathVariable String boardId, @PathVariable UUID submissionId) {
        return RecordVideoResponse.of(leaderboards.video(boardId, submissionId));
    }

    @PutMapping("/{boardId}/submissions/{submissionId}")
    @Operation(
            operationId = "submitRecordVideo",
            summary = "Hand in a video of a set, to put it on a leaderboard",
            description = "The phone names the submission (UUIDv7), so sending it again changes nothing. What "
                    + "is handed in is the best set of the board's exercise in the workout named: "
                    + "`workout_not_counted` when that workout does not count, `no_set_for_board` when it has "
                    + "no such set, `not_an_improvement` when the player is on the board with as much already. "
                    + "The video must be the player's own and have passed its check: `video_not_ready`. For a "
                    + "hold it must run at least as long as the hold: `video_too_short`. One video per board "
                    + "waits at a time: `already_submitted`. A player a sanction leaves out of leaderboards "
                    + "can hand in none: `left_out_of_leaderboards`. A reviewer decides; turned down, another "
                    + "video can be handed in. Accepted, the video can be watched by everybody who reads "
                    + "the board.")
    BoardResponse submit(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable String boardId,
            @PathVariable UUID submissionId,
            @Valid @RequestBody SubmitRequest request) {
        return BoardResponse.of(leaderboards.submit(
                caller.userId(), boardId, submissionId, request.workoutId(), request.videoId()));
    }
}
