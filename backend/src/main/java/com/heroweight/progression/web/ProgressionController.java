package com.heroweight.progression.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.platform.ApiException;
import com.heroweight.progression.ledger.Ledger;
import com.heroweight.progression.rules.Rules;
import com.heroweight.progression.web.ProgressionDtos.ProgressionResponse;
import com.heroweight.progression.web.ProgressionDtos.RankResponse;
import com.heroweight.progression.web.ProgressionDtos.SkillResponse;
import com.heroweight.progression.web.ProgressionDtos.SkillXp;
import com.heroweight.progression.web.ProgressionDtos.WorkoutXpResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in player's XP, levels and rank, and what their workouts paid. */
@RestController
@RequestMapping("/api/v1/progression")
@Tag(name = "progression")
@SecurityRequirement(name = "accessToken")
class ProgressionController {

    /** As many workouts as a page of the history holds at most. */
    static final int MAX_WORKOUTS = 50;

    private final Ledger ledger;

    ProgressionController(Ledger ledger) {
        this.ledger = ledger;
    }

    @GetMapping
    @Operation(
            operationId = "getProgression",
            summary = "The player's levels, rank and XP",
            description = "A finished workout is paid a moment after it was stored, so its XP can be missing "
                    + "from an answer given right after the workout was sent.")
    ProgressionResponse progression(@AuthenticationPrincipal CurrentUser caller) {
        Ledger.Progress progress = ledger.progressOf(caller.userId());
        return new ProgressionResponse(
                progress.overall().level(),
                progress.totalXp(),
                progress.heldXp(),
                progress.overall().xpIntoLevel(),
                progress.overall().xpForLevel(),
                toResponse(progress.rank()),
                progress.nextRank() == null ? null : toResponse(progress.nextRank()),
                progress.ranks().stream().map(ProgressionController::toResponse).toList(),
                progress.totalLevel(),
                progress.skills().stream()
                        .map(skill -> new SkillResponse(
                                skill.skill(),
                                skill.standing().level(),
                                skill.xp(),
                                skill.standing().xpIntoLevel(),
                                skill.standing().xpForLevel()))
                        .toList());
    }

    @GetMapping("/workouts")
    @Operation(
            operationId = "listWorkoutXp",
            summary = "What finished workouts paid",
            description = "One entry per workout that was paid, or whose XP is held. A workout that has not "
                    + "been paid yet is left out: ask again a moment later. So is one whose held XP was turned "
                    + "down.")
    List<WorkoutXpResponse> workoutXp(
            @AuthenticationPrincipal CurrentUser caller,
            @Parameter(description = "The workouts to ask about, 50 at most.") @RequestParam List<UUID> workoutId) {
        if (workoutId.size() > MAX_WORKOUTS) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "too_many_workouts", "Ask about %d workouts at most.".formatted(MAX_WORKOUTS));
        }
        return ledger.workoutXp(caller.userId(), workoutId).stream()
                .map(paid -> new WorkoutXpResponse(
                        paid.workoutId(),
                        paid.xp(),
                        paid.heldXp(),
                        paid.limitedXp() > 0 ? paid.limitedXp() : null,
                        paid.bySkill().entrySet().stream()
                                .map(skill -> new SkillXp(skill.getKey(), skill.getValue()))
                                .toList()))
                .toList();
    }

    private static RankResponse toResponse(Rules.Rank rank) {
        return new RankResponse(rank.id(), rank.name(), rank.level());
    }
}
