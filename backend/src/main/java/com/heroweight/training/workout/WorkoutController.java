package com.heroweight.training.workout;

import com.heroweight.identity.CurrentUser;
import com.heroweight.training.workout.WorkoutDtos.LastSets;
import com.heroweight.training.workout.WorkoutDtos.SaveWorkoutRequest;
import com.heroweight.training.workout.WorkoutDtos.WorkoutPage;
import com.heroweight.training.workout.WorkoutDtos.WorkoutResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's workouts: the one being logged, and the history of finished ones. */
@RestController
@RequestMapping("/api/v1/workouts")
@Tag(name = "training")
@SecurityRequirement(name = "accessToken")
class WorkoutController {

    private final WorkoutService workouts;

    WorkoutController(WorkoutService workouts) {
        this.workouts = workouts;
    }

    @GetMapping
    @Operation(operationId = "listWorkouts", summary = "Finished workouts, newest first")
    WorkoutPage history(
            @AuthenticationPrincipal CurrentUser caller,
            @Parameter(description = "`nextCursor` of the page before. Leave out for the first page.")
                    @RequestParam(required = false)
                    String cursor,
            @Parameter(description = "How many to return, 50 at most.") @RequestParam(defaultValue = "20")
                    int limit) {
        return workouts.history(caller, cursor, limit);
    }

    @GetMapping("/last-sets")
    @Operation(
            operationId = "listLastSets",
            summary = "Every exercise the player has done, with the sets of the last time",
            description = "All exercises at once, so that the app can keep the answer and fill in the next "
                    + "session without a connection. Only finished workouts count.")
    List<LastSets> lastSets(@AuthenticationPrincipal CurrentUser caller) {
        return workouts.lastSets(caller);
    }

    @GetMapping("/{workoutId}")
    @Operation(operationId = "getWorkout", summary = "One workout with its sets")
    WorkoutResponse get(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID workoutId) {
        return workouts.get(caller, workoutId);
    }

    @PutMapping("/{workoutId}")
    @Operation(
            operationId = "saveWorkout",
            summary = "Store a workout as the phone has it",
            description = "The app sends the whole workout whenever it changed: while it is being logged, and "
                    + "once more with `finishedAt` when it is over. The ids of the workout and its sets are "
                    + "chosen by the app (UUIDv7). The same request can be sent any number of times. After a "
                    + "workout is finished, later writes are answered with the stored workout and change nothing.")
    WorkoutResponse save(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable UUID workoutId,
            @Valid @RequestBody SaveWorkoutRequest request) {
        return workouts.save(caller, workoutId, request);
    }

    @DeleteMapping("/{workoutId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteWorkout",
            summary = "Delete a workout",
            description = "Throws away a workout that is being logged, or deletes a finished one from the "
                    + "history. The XP a finished workout paid is taken back, which can lower a level. "
                    + "Succeeds when the workout is already gone.")
    void delete(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID workoutId) {
        workouts.delete(caller, workoutId);
    }
}
