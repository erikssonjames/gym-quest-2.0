package com.heroweight.records.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.identity.UserDirectory;
import com.heroweight.membership.Memberships;
import com.heroweight.records.leaderboard.BoardCatalog;
import com.heroweight.records.leaderboard.RecordBoard;
import com.heroweight.records.personal.ExerciseHistory;
import com.heroweight.records.personal.PersonalRecords;
import com.heroweight.records.web.RecordDtos.ExerciseHistoryResponse;
import com.heroweight.records.web.RecordDtos.ExerciseRecordsResponse;
import com.heroweight.records.web.RecordDtos.WorkoutRecordResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in player's personal records. */
@RestController
@RequestMapping("/api/v1/records")
@Tag(name = "records")
@SecurityRequirement(name = "accessToken")
class RecordController {

    private final PersonalRecords records;
    private final BoardCatalog boards;
    private final UserDirectory users;
    private final ExerciseHistory history;
    private final Memberships memberships;

    RecordController(
            PersonalRecords records,
            BoardCatalog boards,
            UserDirectory users,
            ExerciseHistory history,
            Memberships memberships) {
        this.records = records;
        this.boards = boards;
        this.users = users;
        this.history = history;
        this.memberships = memberships;
    }

    @GetMapping
    @Operation(
            operationId = "listRecords",
            summary = "The player's personal records, by exercise",
            description = "The exercise with the latest record first. A record is the best set among the "
                    + "workouts that count: one that is deleted, or whose XP is held or taken back, has none. A "
                    + "finished workout counts a moment after it was stored, so its records can be missing from "
                    + "an answer given right after the workout was sent. A lift also says how many times the "
                    + "player's own weight it is, when they chose to tell what they weigh.")
    List<ExerciseRecordsResponse> list(@AuthenticationPrincipal CurrentUser caller) {
        Map<UUID, String> boardOf =
                boards.boards().stream().collect(Collectors.toMap(RecordBoard::getExerciseId, RecordBoard::getId));
        BigDecimal bodyweightKg = users.bodyweightOf(caller.userId()).orElse(null);
        return records.of(caller.userId()).stream()
                .map(exercise ->
                        ExerciseRecordsResponse.of(exercise, boardOf.get(exercise.exerciseId()), bodyweightKg))
                .toList();
    }

    @GetMapping("/exercises/{exerciseId}/history")
    @Operation(
            operationId = "getExerciseHistory",
            summary = "How one exercise has developed, workout by workout",
            description = "The workouts are the ones that count, as for a record, the earliest first. With "
                    + "HeroWeight Plus that is all of them. Without it the charts go back to `chartsFrom`, and the "
                    + "workouts from before are only named in `earlier`, to be opened one by one. "
                    + "`exercise_not_done` when no workout that counts has the exercise.")
    ExerciseHistoryResponse history(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID exerciseId) {
        return ExerciseHistoryResponse.of(
                history.of(caller.userId(), exerciseId, memberships.isMember(caller.userId())));
    }

    @GetMapping("/workouts/{workoutId}")
    @Operation(
            operationId = "listWorkoutRecords",
            summary = "The personal records a workout set",
            description = "Its sets that beat everything the player had done before it. The first time an "
                    + "exercise is done sets no record. Empty for a workout that does not count, and for one "
                    + "that was only just sent: ask again a moment later.")
    List<WorkoutRecordResponse> ofWorkout(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID workoutId) {
        return records.brokenBy(caller.userId(), workoutId).stream()
                .map(WorkoutRecordResponse::of)
                .toList();
    }
}
