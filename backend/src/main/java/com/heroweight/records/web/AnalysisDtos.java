package com.heroweight.records.web;

import com.heroweight.records.Measure;
import com.heroweight.records.analysis.Compared;
import com.heroweight.records.analysis.ExerciseAnalysis;
import com.heroweight.records.analysis.Metric;
import com.heroweight.records.analysis.MuscleWork;
import com.heroweight.records.analysis.Period;
import com.heroweight.records.analysis.TrainingAnalysis;
import com.heroweight.records.analysis.Trend;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.FinishedWorkouts.DoneSet;
import com.heroweight.training.Muscle;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** The response bodies of the analysis endpoints. What is missing from one was not measured, and is never zero. */
final class AnalysisDtos {

    private AnalysisDtos() {}

    @Schema(name = "AnalysisPeriod", description = "Some days in a row, the first and the last one included.")
    record PeriodResponse(
            @NotNull LocalDate from, @NotNull LocalDate to, @Schema(requiredMode = RequiredMode.REQUIRED) int days) {

        static PeriodResponse of(Period period) {
            return new PeriodResponse(period.from(), period.to(), period.days());
        }
    }

    @Schema(name = "AnalysisFigure", description = "One number of a period next to the same number of the baseline.")
    record FigureResponse(
            @Schema(
                            description = "SESSIONS, SETS, TRAINING_DAYS: how many. SESSIONS_PER_WEEK. VOLUME: the "
                                    + "weight of every set times its reps, in kilograms. SESSION_MINUTES: the length "
                                    + "of the session in the middle. AVERAGE_WEIGHT: the weight of an average rep of "
                                    + "the working sets, in kilograms. HEAVIEST, ONE_REP_MAX, MOST_REPS, LONGEST_HOLD: "
                                    + "the best, in kilograms, reps or seconds.")
                    @NotNull
                    Metric metric,
            @Schema(description = "Missing when the period has none: a count is 0 then, a best or an average is not.")
                    BigDecimal value,
            @Schema(description = "The same number of the baseline. Missing when that has none.") BigDecimal before,
            @Schema(description = "`value` less `before`. Missing when one of them is.") BigDecimal change,
            @Schema(
                            description = "The change in percent of `before`. Missing when there is no change to tell, "
                                    + "and when `before` is 0: nothing can be said in percent of nothing.")
                    BigDecimal percent) {

        static FigureResponse of(Compared compared) {
            return new FigureResponse(
                    compared.metric(), compared.value(), compared.before(), compared.change(), compared.percent());
        }
    }

    @Schema(name = "ExerciseAnalysis", description = "One exercise of the player in a period, next to another.")
    record ExerciseAnalysisResponse(
            @NotNull UUID exerciseId,
            @NotNull String exerciseName,
            @NotNull ExerciseKind kind,
            @NotNull PeriodResponse period,
            @NotNull PeriodResponse baseline,
            @Schema(description = "When the player first did it. A baseline from before is empty for that reason.")
                    @NotNull
                    LocalDate firstDay,
            @Schema(description = "In the order to show them in. Which there are depends on the kind.") @NotNull
                    List<FigureResponse> figures,
            @Schema(
                            description = "The highest estimated one-rep max of the period as a multiple of what the "
                                    + "player weighs today. Missing when they did not choose to tell.")
                    BigDecimal timesBodyweight,
            @NotNull TrendResponse trend,
            @Schema(description = "Missing when the player is on none now.") PlateauResponse plateau,
            @Schema(description = "When each record was set, of all time, the latest first.") @NotNull
                    List<RecordStepResponse> records) {

        static ExerciseAnalysisResponse of(ExerciseAnalysis.Result result) {
            return new ExerciseAnalysisResponse(
                    result.exerciseId(),
                    result.exerciseName(),
                    result.kind(),
                    PeriodResponse.of(result.period()),
                    PeriodResponse.of(result.baseline()),
                    result.firstDay(),
                    result.figures().stream().map(FigureResponse::of).toList(),
                    result.timesBodyweight(),
                    TrendResponse.of(result.trend()),
                    result.plateau() == null ? null : PlateauResponse.of(result.plateau()),
                    result.records().stream().map(RecordStepResponse::of).toList());
        }
    }

    @Schema(name = "ExerciseTrend", description = "Which way the exercise goes over the period. An estimate.")
    record TrendResponse(
            @Schema(description = "What it is read from.") @NotNull Measure measure,
            @Schema(description = "How many sessions of the period it rests on.", requiredMode = RequiredMode.REQUIRED)
                    int sessions,
            @Schema(description = "TOO_FEW: too few sessions, or too close together, to say. LEVEL: hardly any change.")
                    @NotNull
                    Trend.Direction direction,
            @Schema(description = "The change in 30 days, in the measure's unit. Missing with too few sessions.")
                    BigDecimal perMonth) {

        static TrendResponse of(Trend trend) {
            return new TrendResponse(trend.measure(), trend.sessions(), trend.direction(), trend.perMonth());
        }
    }

    @Schema(
            name = "ExercisePlateau",
            description = "Several sessions over some weeks have passed without a new best. A break from training "
                    + "is none.")
    record PlateauResponse(
            @NotNull Measure measure,
            @Schema(description = "The best that still stands.") @NotNull BigDecimal best,
            @Schema(description = "The day it was reached.") @NotNull LocalDate reachedOn,
            @Schema(description = "The workout it is from.") @NotNull UUID workoutId,
            @Schema(description = "How many sessions came after it.", requiredMode = RequiredMode.REQUIRED)
                    int sessions) {

        static PlateauResponse of(Trend.Plateau plateau) {
            return new PlateauResponse(
                    plateau.measure(),
                    plateau.best().value(),
                    plateau.best().day(),
                    plateau.best().workoutId(),
                    plateau.sessions());
        }
    }

    @Schema(name = "RecordStep", description = "A personal record when it was set.")
    record RecordStepResponse(
            @NotNull Measure measure,
            @NotNull BigDecimal value,
            @Schema(description = "The reps of the set. Missing for a hold.") Integer reps,
            @Schema(description = "The weight of the set, or the weight added. Missing when there was none.")
                    BigDecimal weightKg,
            @Schema(description = "The workout it is from.") @NotNull UUID workoutId,
            @NotNull Instant at,
            @Schema(description = "What it beat. Missing for the first one there was.") BigDecimal previous) {

        static RecordStepResponse of(ExerciseAnalysis.Step step) {
            return new RecordStepResponse(
                    step.mark().measure(),
                    step.mark().value(),
                    step.mark().reps(),
                    step.mark().weightKg(),
                    step.workoutId(),
                    step.at(),
                    step.previous());
        }
    }

    @Schema(name = "TrainingAnalysis", description = "All of the player's training in a period, next to another.")
    record TrainingAnalysisResponse(
            @NotNull PeriodResponse period,
            @NotNull PeriodResponse baseline,
            @Schema(description = "The day of the player's first session that counts. Missing without one.")
                    LocalDate firstDay,
            @Schema(description = "In the order to show them in.") @NotNull List<FigureResponse> figures,
            @Schema(
                            description = "How many weeks, from Monday, the period touches.",
                            requiredMode = RequiredMode.REQUIRED)
                    int weeks,
            @Schema(description = "In how many of them there was a session.", requiredMode = RequiredMode.REQUIRED)
                    int weeksTrained,
            @Schema(description = "The sessions of the period, the earliest first.") @NotNull
                    List<SessionResponse> sessions,
            @Schema(description = "The exercises of the period, the one done most often first.") @NotNull
                    List<FrequencyResponse> exercises,
            @Schema(description = "Every muscle there is, also one that was not trained.") @NotNull
                    List<MuscleResponse> muscles) {

        static TrainingAnalysisResponse of(TrainingAnalysis.Result result) {
            return new TrainingAnalysisResponse(
                    PeriodResponse.of(result.period()),
                    PeriodResponse.of(result.baseline()),
                    result.firstDay(),
                    result.figures().stream().map(FigureResponse::of).toList(),
                    result.weeks(),
                    result.weeksTrained(),
                    result.sessions().stream().map(SessionResponse::of).toList(),
                    result.exercises().stream().map(FrequencyResponse::of).toList(),
                    result.muscles().stream().map(MuscleResponse::of).toList());
        }
    }

    @Schema(name = "AnalysedSession")
    record SessionResponse(
            @NotNull UUID workoutId,
            @NotNull Instant at,
            @Schema(description = "The day it counts for, in the player's time zone.") @NotNull LocalDate day,
            @Schema(requiredMode = RequiredMode.REQUIRED) int sets,
            @Schema(description = "How long it took.", requiredMode = RequiredMode.REQUIRED) long minutes) {

        static SessionResponse of(TrainingAnalysis.Session session) {
            return new SessionResponse(
                    session.workoutId(), session.at(), session.day(), session.sets(), session.minutes());
        }
    }

    @Schema(name = "ExerciseFrequency", description = "How often one exercise was done.")
    record FrequencyResponse(
            @NotNull UUID exerciseId,
            @NotNull String exerciseName,
            @Schema(requiredMode = RequiredMode.REQUIRED) int sessions,
            @Schema(description = "In the baseline.", requiredMode = RequiredMode.REQUIRED) int sessionsBefore,
            @Schema(requiredMode = RequiredMode.REQUIRED) int sets) {

        static FrequencyResponse of(TrainingAnalysis.Frequency frequency) {
            return new FrequencyResponse(
                    frequency.exerciseId(),
                    frequency.exerciseName(),
                    frequency.sessions(),
                    frequency.sessionsBefore(),
                    frequency.sets());
        }
    }

    @Schema(
            name = "MuscleAnalysis",
            description = "How much one muscle was trained. A set is a direct set for each muscle its exercise is done "
                    + "for, and an indirect set for each that works along. The two are never added up.")
    record MuscleResponse(
            @NotNull Muscle muscle,
            @Schema(requiredMode = RequiredMode.REQUIRED) int directSets,
            @Schema(requiredMode = RequiredMode.REQUIRED) int indirectSets,
            @Schema(description = "Sessions with a direct set of it.", requiredMode = RequiredMode.REQUIRED)
                    int sessions,
            @Schema(description = "In the baseline.", requiredMode = RequiredMode.REQUIRED) int directSetsBefore,
            @Schema(description = "In the baseline.", requiredMode = RequiredMode.REQUIRED) int indirectSetsBefore,
            @Schema(description = "In the baseline.", requiredMode = RequiredMode.REQUIRED) int sessionsBefore,
            @Schema(description = "What the sets of the period were of, the direct ones first.") @NotNull
                    List<ContributionResponse> exercises) {

        static MuscleResponse of(TrainingAnalysis.MuscleCompared compared) {
            MuscleWork now = compared.now();
            MuscleWork before = compared.before();
            return new MuscleResponse(
                    now.muscle(),
                    now.directSets(),
                    now.indirectSets(),
                    now.sessions(),
                    before.directSets(),
                    before.indirectSets(),
                    before.sessions(),
                    now.exercises().stream().map(ContributionResponse::of).toList());
        }
    }

    @Schema(name = "MuscleContribution", description = "How many sets of one exercise trained a muscle.")
    record ContributionResponse(
            @NotNull UUID exerciseId,
            @NotNull String exerciseName,
            @Schema(
                            description = "The exercise is done for the muscle. If not, the muscle works along.",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean direct,
            @Schema(requiredMode = RequiredMode.REQUIRED) int sets) {

        static ContributionResponse of(MuscleWork.Contribution contribution) {
            return new ContributionResponse(
                    contribution.exerciseId(),
                    contribution.exerciseName(),
                    contribution.direct(),
                    contribution.sets());
        }
    }

    @Schema(name = "MuscleSets", description = "Every set of a period that trained one muscle.")
    record MuscleSetsResponse(
            @NotNull Muscle muscle,
            @NotNull PeriodResponse period,
            @Schema(requiredMode = RequiredMode.REQUIRED) int directSets,
            @Schema(requiredMode = RequiredMode.REQUIRED) int indirectSets,
            @Schema(description = "The latest first.") @NotNull List<MuscleSessionResponse> sessions) {

        static MuscleSetsResponse of(TrainingAnalysis.OfMuscle result) {
            return new MuscleSetsResponse(
                    result.work().muscle(),
                    PeriodResponse.of(result.period()),
                    result.work().directSets(),
                    result.work().indirectSets(),
                    result.sessions().stream().map(MuscleSessionResponse::of).toList());
        }
    }

    @Schema(name = "MuscleSession", description = "The sets of one session that trained the muscle.")
    record MuscleSessionResponse(
            @NotNull UUID workoutId, @NotNull Instant at, @NotNull List<MuscleExerciseResponse> exercises) {

        static MuscleSessionResponse of(TrainingAnalysis.SessionSets session) {
            return new MuscleSessionResponse(
                    session.workoutId(),
                    session.at(),
                    session.exercises().stream().map(MuscleExerciseResponse::of).toList());
        }
    }

    @Schema(name = "MuscleExercise")
    record MuscleExerciseResponse(
            @NotNull UUID exerciseId,
            @NotNull String exerciseName,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean direct,
            @Schema(description = "In the order they were done.") @NotNull List<MuscleSetResponse> sets) {

        static MuscleExerciseResponse of(TrainingAnalysis.ExerciseSets exercise) {
            return new MuscleExerciseResponse(
                    exercise.exerciseId(),
                    exercise.exerciseName(),
                    exercise.direct(),
                    exercise.sets().stream().map(MuscleSetResponse::of).toList());
        }
    }

    @Schema(name = "MuscleSet", description = "One set. What it has depends on the kind of exercise.")
    record MuscleSetResponse(
            Integer reps,
            @Schema(description = "The weight lifted, or the weight added.") BigDecimal weightKg,
            Integer seconds) {

        static MuscleSetResponse of(DoneSet set) {
            return new MuscleSetResponse(set.reps(), set.weightKg(), set.seconds());
        }
    }
}
