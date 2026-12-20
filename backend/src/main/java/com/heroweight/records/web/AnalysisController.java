package com.heroweight.records.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.membership.Memberships;
import com.heroweight.records.analysis.ExerciseAnalysis;
import com.heroweight.records.analysis.Period;
import com.heroweight.records.analysis.TrainingAnalysis;
import com.heroweight.records.rules.RecordRulesInForce;
import com.heroweight.records.web.AnalysisDtos.ExerciseAnalysisResponse;
import com.heroweight.records.web.AnalysisDtos.MuscleSetsResponse;
import com.heroweight.records.web.AnalysisDtos.TrainingAnalysisResponse;
import com.heroweight.training.Muscle;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** What a player's training says when it is looked at over a period. A part of HeroWeight Plus, of every tier. */
@RestController
@RequestMapping("/api/v1/records")
@Tag(name = "records")
@SecurityRequirement(name = "accessToken")
class AnalysisController {

    private static final String PERIODS = "Days are the player's own, the first and the last included. Without "
            + "`baselineFrom` and `baselineTo` the period is compared with as many days right before it. "
            + "`period_invalid` for days that make no period. A part of HeroWeight Plus: `membership_required` "
            + "(402) without it. Only workouts that count are in it, as for a record.";

    private final ExerciseAnalysis exercises;
    private final TrainingAnalysis training;
    private final Memberships memberships;
    private final RecordRulesInForce rules;

    AnalysisController(
            ExerciseAnalysis exercises,
            TrainingAnalysis training,
            Memberships memberships,
            RecordRulesInForce rules) {
        this.exercises = exercises;
        this.training = training;
        this.memberships = memberships;
        this.rules = rules;
    }

    @GetMapping("/analysis")
    @Operation(
            operationId = "getTrainingAnalysis",
            summary = "The player's training in a period, next to another period",
            description = PERIODS)
    TrainingAnalysisResponse training(
            @AuthenticationPrincipal CurrentUser caller,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate to,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate baselineFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate baselineTo) {
        memberships.require(caller.userId());
        Period period = asked(from, to);
        return TrainingAnalysisResponse.of(
                training.of(caller.userId(), period, baseline(period, baselineFrom, baselineTo)));
    }

    @GetMapping("/analysis/muscles/{muscle}")
    @Operation(
            operationId = "getMuscleSets",
            summary = "Every set of a period that trained a muscle",
            description = "The sets behind the numbers of the training analysis, session by session, the latest "
                    + "first. `period_invalid` for days that make no period. A part of HeroWeight Plus: "
                    + "`membership_required` (402) without it.")
    MuscleSetsResponse muscle(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable Muscle muscle,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
        memberships.require(caller.userId());
        return MuscleSetsResponse.of(training.ofMuscle(caller.userId(), muscle, asked(from, to)));
    }

    @GetMapping("/exercises/{exerciseId}/analysis")
    @Operation(
            operationId = "getExerciseAnalysis",
            summary = "One exercise in a period, next to another period",
            description = PERIODS + " `exercise_not_done` when no workout that counts has the exercise.")
    ExerciseAnalysisResponse exercise(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable UUID exerciseId,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate to,
            @Parameter(description = "Left out together with `baselineTo`: as many days right before the period.")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate baselineFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate baselineTo) {
        memberships.require(caller.userId());
        Period period = asked(from, to);
        return ExerciseAnalysisResponse.of(
                exercises.of(caller.userId(), exerciseId, period, baseline(period, baselineFrom, baselineTo)));
    }

    private Period asked(LocalDate from, LocalDate to) {
        return Period.asked(from, to, rules.get().analysis().longestPeriodDays());
    }

    private Period baseline(Period period, LocalDate from, LocalDate to) {
        return Period.baseline(period, from, to, rules.get().analysis().longestPeriodDays());
    }
}
