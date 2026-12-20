package com.heroweight.records.web;

import com.heroweight.identity.Face;
import com.heroweight.media.VideoEvidence;
import com.heroweight.records.Division;
import com.heroweight.records.Measure;
import com.heroweight.records.leaderboard.Leaderboards;
import com.heroweight.records.leaderboard.RecordSubmission;
import com.heroweight.records.leaderboard.RecordSubmissionStatus;
import com.heroweight.records.personal.ExerciseHistory;
import com.heroweight.records.personal.Mark;
import com.heroweight.records.personal.PersonalRecords;
import com.heroweight.training.ExerciseKind;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** The request and response bodies of the record and leaderboard endpoints. */
final class RecordDtos {

    private static final String MEASURES = "WEIGHT: the heaviest weight in one set, in kilograms; for a bodyweight "
            + "exercise the most weight added. ONE_REP_MAX: what the best set says the player could lift once, in "
            + "kilograms. REPS: the most reps in one set. SECONDS: the longest hold.";

    private RecordDtos() {}

    @Schema(
            name = "ExerciseRecords",
            description = "The player's personal records in one exercise. They are worked out by the backend from "
                    + "the workouts that count; the app shows them and never works one out itself.")
    record ExerciseRecordsResponse(
            @NotNull UUID exerciseId,
            @Schema(description = "The name the exercise had when the player last did it.") @NotNull String exerciseName,
            @NotNull ExerciseKind kind,
            @Schema(description = "One per measure the player has a set for.") @NotNull
                    List<PersonalRecordResponse> records,
            @Schema(description = "The leaderboard of this exercise. Missing when it has none.") String boardId) {

        /** @param bodyweightKg what the player weighs, or null when they have not told */
        static ExerciseRecordsResponse of(PersonalRecords.OfExercise exercise, String boardId, BigDecimal bodyweightKg) {
            // A lift is something next to the lifter's own weight. Weight added to a pull-up is not.
            BigDecimal against = exercise.kind() == ExerciseKind.WEIGHTS ? bodyweightKg : null;
            return new ExerciseRecordsResponse(
                    exercise.exerciseId(),
                    exercise.exerciseName(),
                    exercise.kind(),
                    exercise.bests().stream()
                            .map(best -> PersonalRecordResponse.of(best, against))
                            .toList(),
                    boardId);
        }
    }

    @Schema(name = "ExerciseHistory", description = "How one exercise of the player has developed.")
    record ExerciseHistoryResponse(
            @NotNull UUID exerciseId,
            @Schema(description = "The name the exercise had when the player last did it.") @NotNull String exerciseName,
            @NotNull ExerciseKind kind,
            @Schema(
                            description = "The first day the charts cover, in the player's time zone. Missing with "
                                    + "HeroWeight Plus, where they cover everything.")
                    LocalDate chartsFrom,
            @Schema(
                            description = "The earliest first. Empty when all of them are from before `chartsFrom`.")
                    @NotNull
                    List<HistorySessionResponse> sessions,
            @Schema(description = "The workouts from before `chartsFrom`, the earliest first.") @NotNull
                    List<EarlierSessionResponse> earlier) {

        static ExerciseHistoryResponse of(ExerciseHistory.OfExercise history) {
            return new ExerciseHistoryResponse(
                    history.exerciseId(),
                    history.exerciseName(),
                    history.kind(),
                    history.chartsFrom(),
                    history.sessions().stream().map(HistorySessionResponse::of).toList(),
                    history.earlier().stream().map(EarlierSessionResponse::of).toList());
        }
    }

    @Schema(name = "EarlierSession", description = "A workout with the exercise from before the charts begin.")
    record EarlierSessionResponse(
            @NotNull UUID workoutId,
            @Schema(description = "When the workout counted as done.") @NotNull Instant at,
            @Schema(description = "How many sets of the exercise it had.", requiredMode = RequiredMode.REQUIRED)
                    int sets) {

        static EarlierSessionResponse of(ExerciseHistory.Earlier session) {
            return new EarlierSessionResponse(session.workoutId(), session.at(), session.sets());
        }
    }

    @Schema(name = "HistorySession", description = "What one workout had of the exercise.")
    record HistorySessionResponse(
            @NotNull UUID workoutId,
            @Schema(description = "When the workout counted as done.") @NotNull Instant at,
            @Schema(requiredMode = RequiredMode.REQUIRED) int sets,
            @Schema(description = "The weight of every set times its reps. 0 for sets without weight.") @NotNull
                    BigDecimal volumeKg,
            @Schema(
                            description = "The weight of an average rep of its working sets: sets much lighter than "
                                    + "its heaviest are left out as warm-ups. Only for a lift.")
                    BigDecimal averageWeightKg,
            @Schema(description = "Its best set by each measure it has one for.") @NotNull
                    List<HistoryMarkResponse> bests) {

        static HistorySessionResponse of(ExerciseHistory.Session session) {
            return new HistorySessionResponse(
                    session.workoutId(),
                    session.at(),
                    session.sets(),
                    session.volumeKg(),
                    session.averageWeightKg(),
                    session.marks().stream().map(HistoryMarkResponse::of).toList());
        }
    }

    @Schema(name = "HistoryMark", description = "The best set of the exercise in one workout, by one measure.")
    record HistoryMarkResponse(
            @Schema(description = MEASURES) @NotNull Measure measure,
            @Schema(description = "What the measure ranks by: kilograms, reps or seconds.") @NotNull BigDecimal value,
            @Schema(description = "The reps of the set it is from. Missing for a hold.") Integer reps,
            @Schema(description = "The weight of that set, or the weight added. Missing when there was none.")
                    BigDecimal weightKg) {

        static HistoryMarkResponse of(Mark mark) {
            return new HistoryMarkResponse(mark.measure(), mark.value(), mark.reps(), mark.weightKg());
        }
    }

    @Schema(name = "PersonalRecord", description = "The player's best set of an exercise by one measure.")
    record PersonalRecordResponse(
            @Schema(description = MEASURES) @NotNull Measure measure,
            @Schema(description = "What the measure ranks by: kilograms, reps or seconds.") @NotNull BigDecimal value,
            @Schema(description = "The reps of the set it is from. Missing for a hold.") Integer reps,
            @Schema(description = "The weight of that set, or the weight added. Missing when there was none.")
                    BigDecimal weightKg,
            @Schema(description = "How long that set was held. Missing for anything but a hold.") Integer seconds,
            @Schema(description = "The workout the set is from.") @NotNull UUID workoutId,
            @Schema(description = "When that workout counted as done.") @NotNull Instant achievedAt,
            @Schema(
                            description = "A lift's kilograms as a multiple of what the player weighs today, such "
                                    + "as 1.5. Only in the player's own list of records, for a lift, and only "
                                    + "when they chose to tell their weight.")
                    BigDecimal timesBodyweight) {

        static PersonalRecordResponse of(PersonalRecords.Best best) {
            return of(best, null);
        }

        /** @param bodyweightKg what to set a weight against, or null to leave that out */
        static PersonalRecordResponse of(PersonalRecords.Best best, BigDecimal bodyweightKg) {
            Mark mark = best.mark();
            boolean kilograms = mark.measure() == Measure.WEIGHT || mark.measure() == Measure.ONE_REP_MAX;
            return new PersonalRecordResponse(
                    mark.measure(),
                    mark.value(),
                    mark.reps(),
                    mark.weightKg(),
                    mark.seconds(),
                    best.workoutId(),
                    best.achievedAt(),
                    kilograms && bodyweightKg != null
                            ? mark.value().divide(bodyweightKg, 2, RoundingMode.HALF_UP)
                            : null);
        }
    }

    @Schema(
            name = "WorkoutRecord",
            description = "A personal record a workout set when it was done: a set that beat everything the "
                    + "player had done before it.")
    record WorkoutRecordResponse(
            @NotNull UUID exerciseId,
            @NotNull String exerciseName,
            @NotNull ExerciseKind kind,
            @Schema(description = MEASURES) @NotNull Measure measure,
            @Schema(description = "What the measure ranks by: kilograms, reps or seconds.") @NotNull BigDecimal value,
            @Schema(description = "The reps of the set. Missing for a hold.") Integer reps,
            @Schema(description = "The weight of the set, or the weight added. Missing when there was none.")
                    BigDecimal weightKg,
            @Schema(description = "How long the set was held. Missing for anything but a hold.") Integer seconds,
            @Schema(description = "The record it beat, in the same unit as `value`.") @NotNull BigDecimal previous) {

        static WorkoutRecordResponse of(PersonalRecords.Broken broken) {
            Mark mark = broken.mark();
            return new WorkoutRecordResponse(
                    mark.exerciseId(),
                    mark.exerciseName(),
                    mark.kind(),
                    mark.measure(),
                    mark.value(),
                    mark.reps(),
                    mark.weightKg(),
                    mark.seconds(),
                    broken.previous());
        }
    }

    @Schema(name = "LeaderboardOverview", description = "Every leaderboard, with where the player stands on each.")
    record OverviewResponse(
            @Schema(
                            description = "Where the player competes. Everybody is ranked on the OPEN boards; a "
                                    + "player who chose WOMEN is ranked on the women's boards as well.")
                    @NotNull
                    Division division,
            @Schema(
                            description = "A sanction leaves the player out of leaderboards: they are on none, and "
                                    + "can hand in no video. They still read every board.",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean leftOut,
            @Schema(description = "In a fixed order.") @NotNull List<BoardResponse> boards) {

        static OverviewResponse of(Leaderboards.Overview overview, UUID reader) {
            return new OverviewResponse(
                    overview.division(),
                    overview.leftOut(),
                    overview.boards().stream()
                            .map(standing -> BoardResponse.of(
                                    standing, overview.leaders().get(standing.board().getId()), reader))
                            .toList());
        }
    }

    @Schema(
            name = "LeaderboardSummary",
            description = "One leaderboard as the player stands on it: one exercise, ranked by one measure, with "
                    + "the standard a video has to meet.")
    record BoardResponse(
            @Schema(description = "A name, such as `bench-press`.") @NotNull String id,
            @NotNull UUID exerciseId,
            @Schema(description = "What it ranks by. " + MEASURES) @NotNull Measure measure,
            @Schema(description = "What the video has to show, a few sentences to show as they are.") @NotNull
                    String standard,
            @Schema(
                            description = "The player's entry: the best of their sets that a reviewer accepted and "
                                    + "whose workout still counts. Missing while they are not on the board.")
                    SubmissionResponse entry,
            @Schema(description = "The last video the player handed in for this board. Missing before the first.")
                    SubmissionResponse submission,
            @Schema(
                            description = "The player's personal record by this board's measure: the set they can "
                                    + "hand in a video of, by sending its `workoutId`. Missing when they have "
                                    + "never done the exercise.")
                    PersonalRecordResponse personalBest,
            @Schema(
                            description = "Who is first on the board in the player's division. Only in the list of "
                                    + "boards, and missing there while nobody is on the board.")
                    EntryResponse leader) {

        static BoardResponse of(Leaderboards.Standing standing) {
            return of(standing, null, null);
        }

        static BoardResponse of(Leaderboards.Standing standing, Leaderboards.Entry leader, UUID reader) {
            return new BoardResponse(
                    standing.board().getId(),
                    standing.board().getExerciseId(),
                    standing.board().getMeasure(),
                    standing.board().getStandard(),
                    standing.entry() == null ? null : SubmissionResponse.of(standing.entry()),
                    standing.last() == null ? null : SubmissionResponse.of(standing.last()),
                    standing.best() == null ? null : PersonalRecordResponse.of(standing.best()),
                    leader == null ? null : EntryResponse.of(leader, reader));
        }
    }

    @Schema(name = "Leaderboard", description = "One leaderboard in one division.")
    record TableResponse(
            @NotNull BoardResponse board,
            @NotNull Division division,
            @Schema(description = "How many players are on it.", requiredMode = RequiredMode.REQUIRED) int players,
            @Schema(description = "Its first places, the best first.") @NotNull List<EntryResponse> entries,
            @Schema(
                            description = "The player's own place, also when it is below the ones listed. Missing "
                                    + "while they are not on this board in this division.")
                    EntryResponse mine) {

        static TableResponse of(Leaderboards.Table table, UUID reader) {
            return new TableResponse(
                    BoardResponse.of(table.standing()),
                    table.division(),
                    table.players(),
                    table.top().stream().map(entry -> EntryResponse.of(entry, reader)).toList(),
                    table.mine() == null ? null : EntryResponse.of(table.mine(), reader));
        }
    }

    @Schema(name = "LeaderboardEntry", description = "One place on a leaderboard: a player's best accepted set.")
    record EntryResponse(
            @Schema(description = "1 for the first place.", requiredMode = RequiredMode.REQUIRED) int rank,
            @Schema(
                            description = "The submission the place rests on. Its video can be asked for by anybody "
                                    + "who reads the board.")
                    @NotNull
                    UUID submissionId,
            @NotNull UUID userId,
            @Schema(description = "The name the player goes by. Missing while they have not picked one.")
                    String username,
            @Schema(description = "What the player is shown by next to the name.") @NotNull Face face,
            @Schema(description = "What the board ranks by: kilograms, reps or seconds.") @NotNull BigDecimal value,
            @Schema(description = "The reps of the set. Missing for a hold.") Integer reps,
            @Schema(description = "The weight of the set, or the weight added. Missing when there was none.")
                    BigDecimal weightKg,
            @Schema(description = "How long the set was held. Missing for anything but a hold.") Integer seconds,
            @Schema(description = "When the workout it is from counted as done.") @NotNull Instant achievedAt,
            @Schema(description = "It is the reader's own.", requiredMode = RequiredMode.REQUIRED) boolean me) {

        static EntryResponse of(Leaderboards.Entry entry, UUID reader) {
            RecordSubmission set = entry.submission();
            return new EntryResponse(
                    entry.rank(),
                    set.getId(),
                    set.getUserId(),
                    entry.username(),
                    entry.face(),
                    set.getValue(),
                    set.getReps(),
                    set.getWeightKg(),
                    set.getSeconds(),
                    set.getAchievedAt(),
                    set.getUserId().equals(reader));
        }
    }

    @Schema(name = "RecordSubmission", description = "A video handed in to put one set on a leaderboard.")
    record SubmissionResponse(
            @NotNull UUID id,
            @Schema(description = "The workout the set is from.") @NotNull UUID workoutId,
            @Schema(description = "The video, to ask the media endpoints for.") @NotNull UUID videoId,
            @Schema(
                            description = "PENDING: it waits for a reviewer. APPROVED: accepted, the set is on the "
                                    + "board. REJECTED: turned down; another video can be handed in.")
                    @NotNull
                    RecordSubmissionStatus status,
            @Schema(description = "What the board ranks the set by: kilograms, reps or seconds.") @NotNull
                    BigDecimal value,
            @Schema(description = "The reps of the set. Missing for a hold.") Integer reps,
            @Schema(description = "The weight of the set, or the weight added. Missing when there was none.")
                    BigDecimal weightKg,
            @Schema(description = "How long the set was held. Missing for anything but a hold.") Integer seconds,
            @Schema(description = "When the workout it is from counted as done.") @NotNull Instant achievedAt,
            @Schema(description = "What the reviewer wrote down, a sentence to show as it is. Missing without one.")
                    String note,
            @NotNull Instant createdAt) {

        static SubmissionResponse of(RecordSubmission submission) {
            return new SubmissionResponse(
                    submission.getId(),
                    submission.getWorkoutId(),
                    submission.getVideoId(),
                    submission.getStatus(),
                    submission.getValue(),
                    submission.getReps(),
                    submission.getWeightKg(),
                    submission.getSeconds(),
                    submission.getAchievedAt(),
                    submission.getNote(),
                    submission.getCreatedAt());
        }
    }

    @Schema(
            name = "RecordVideo",
            description = "Where the video of a set on a leaderboard can be watched. The addresses work for a "
                    + "few minutes.")
    record RecordVideoResponse(
            @NotNull URI playbackUrl,
            @Schema(description = "One frame of it as a picture. Missing when there is none.") URI posterUrl,
            Integer durationMs) {

        static RecordVideoResponse of(VideoEvidence.Playback playback) {
            return new RecordVideoResponse(playback.playbackUrl(), playback.posterUrl(), playback.durationMs());
        }
    }

    @Schema(name = "SubmitRecordVideoRequest")
    record SubmitRequest(
            @Schema(
                            description = "A workout of the player's that counts. Its best set of the board's "
                                    + "exercise is what is handed in.")
                    @NotNull
                    UUID workoutId,
            @Schema(description = "A video of the player's own that was uploaded and has passed its check.") @NotNull
                    UUID videoId) {}

    @Schema(name = "DivisionRequest")
    record DivisionRequest(@NotNull Division division) {}
}
