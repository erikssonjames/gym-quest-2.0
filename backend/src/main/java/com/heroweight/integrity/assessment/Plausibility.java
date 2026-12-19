package com.heroweight.integrity.assessment;

import com.heroweight.integrity.AssessedSet;
import com.heroweight.integrity.Logging;
import com.heroweight.integrity.rules.IntegrityRules;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.LoggedSet;
import com.heroweight.training.WorkoutFinished;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The plausibility rules. Given a finished workout and what is known of its player, they say how
 * the logging counts, what is unusual about it, and whether its XP has to wait for a reviewer. This
 * is arithmetic on the rules it is handed and nothing else, so it can be tested without a service.
 *
 * <p>None of the rules proves anything. A workout is typed in by its player, and the backend cannot
 * know that it happened; the rules only make the cheap lies unrewarding and bring the unlikely
 * numbers in front of a person.
 */
final class Plausibility {

    private Plausibility() {}

    /**
     * What a player did of one exercise in the workouts before this one.
     *
     * @param bestLoad their best set, as the weight it works out at for a single rep
     * @param workouts how many workouts had the exercise
     */
    record Baseline(double bestLoad, long workouts) {}

    /**
     * What is known of the player before this workout.
     *
     * @param baselines by exercise; an exercise they have not done lately is missing
     * @param biggestVolumeKg the most they lifted in one workout
     * @param workouts how many workouts that is the biggest of
     * @param trust their trust score
     */
    record History(Map<UUID, Baseline> baselines, double biggestVolumeKg, long workouts, int trust) {

        /** A player nothing is known of yet. */
        static History none(int trust) {
            return new History(Map.of(), 0, 0, trust);
        }
    }

    /** One thing a rule noted, in a sentence the player and a reviewer can both read. */
    record Finding(FlagRule rule, Severity severity, String message) {}

    /**
     * @param occurredAt when the workout counts as done
     * @param held the XP has to wait for a reviewer
     * @param sets the workout's sets, each next to the player's baseline
     * @param bestLoads the heaviest set of each exercise with a weight, for the player's history
     */
    record Result(
            Logging logging,
            Instant occurredAt,
            boolean held,
            List<Finding> findings,
            List<AssessedSet> sets,
            Map<UUID, Double> bestLoads,
            BigDecimal volumeKg) {

        /** The worst of the findings, or null when there are none. */
        Severity severity() {
            return findings.stream().map(Finding::severity).max(Severity::compareTo).orElse(null);
        }
    }

    static Result assess(IntegrityRules rules, WorkoutFinished workout, History history) {
        List<Finding> findings = new ArrayList<>();

        // When, and how: the phone's times against the one time the backend knows for itself.
        IntegrityRules.Timing timing = rules.timing();
        Instant received = workout.receivedAt() != null ? workout.receivedAt() : workout.finishedAt();
        Instant occurredAt = workout.finishedAt();
        if (occurredAt.isAfter(received.plus(Duration.ofMinutes(timing.clockToleranceMinutes())))) {
            findings.add(new Finding(
                    FlagRule.CLOCK_AHEAD,
                    Severity.INFO,
                    "The phone's clock was ahead when this session was logged. It counts for the day it arrived."));
            occurredAt = received;
        }
        Duration age = Duration.between(occurredAt, received);
        Logging logging = Logging.LIVE;
        if (age.compareTo(Duration.ofDays(timing.lateDays())) > 0) {
            logging = Logging.TOO_LATE;
            findings.add(new Finding(
                    FlagRule.TOO_LATE,
                    Severity.INFO,
                    "This session reached HeroWeight more than %d days after it ended, which is too late for it to earn XP."
                            .formatted(timing.lateDays())));
        } else if (age.compareTo(Duration.ofHours(timing.onTimeHours())) > 0) {
            logging = Logging.AFTERWARDS;
            findings.add(new Finding(
                    FlagRule.LATE,
                    Severity.INFO,
                    ("This session reached HeroWeight more than %d hours after it ended, so it counts as logged "
                                    + "afterwards and earns less.")
                            .formatted(timing.onTimeHours())));
        }
        if (logging != Logging.TOO_LATE && hurried(timing, workout.sets())) {
            logging = Logging.AFTERWARDS;
            findings.add(new Finding(
                    FlagRule.HURRIED,
                    Severity.INFO,
                    "The sets were logged faster than sets can be done, so this session counts as logged "
                            + "afterwards and earns less."));
        }

        // The sets next to the player's own baseline.
        List<AssessedSet> sets = new ArrayList<>(workout.sets().size());
        Map<UUID, LoggedSet> heaviest = new LinkedHashMap<>();
        Map<UUID, Double> bestLoads = new LinkedHashMap<>();
        for (LoggedSet set : workout.sets()) {
            Double relativeLoad = null;
            Double load = loadOf(rules.baseline(), set);
            if (load != null) {
                Baseline baseline = baselineFor(rules.baseline(), history, set.exerciseId());
                if (baseline != null) {
                    relativeLoad = load / baseline.bestLoad();
                }
                if (load > 0 && load > bestLoads.getOrDefault(set.exerciseId(), 0.0)) {
                    bestLoads.put(set.exerciseId(), load);
                    heaviest.put(set.exerciseId(), set);
                }
            }
            sets.add(new AssessedSet(
                    set.exerciseId(), set.kind(), set.skill(), set.reps(), set.durationSeconds(), relativeLoad));
        }

        IntegrityRules.LoadJump jump = rules.loadJump();
        heaviest.forEach((exerciseId, set) -> {
            Baseline baseline = baselineFor(rules.baseline(), history, exerciseId);
            if (baseline == null) {
                return;
            }
            double load = bestLoads.get(exerciseId);
            double times = load / baseline.bestLoad();
            if (times <= jump.warnAbove() || load - baseline.bestLoad() <= jump.minJumpKg()) {
                return;
            }
            findings.add(new Finding(
                    FlagRule.LOAD_JUMP,
                    times > jump.holdAbove() ? Severity.SEVERE : Severity.WARNING,
                    "%s: %s kg × %d works out at %s kg for one rep. The best of the earlier sessions works out at %s kg."
                            .formatted(
                                    Objects.requireNonNullElse(set.exerciseName(), "An exercise"),
                                    set.weightKg().stripTrailingZeros().toPlainString(),
                                    set.reps(),
                                    whole(load),
                                    whole(baseline.bestLoad()))));
        });

        BigDecimal volumeKg = workout.sets().stream()
                .filter(set -> set.reps() != null && set.weightKg() != null)
                .map(set -> set.weightKg().multiply(BigDecimal.valueOf(set.reps())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        IntegrityRules.VolumeSpike spike = rules.volumeSpike();
        double volume = volumeKg.doubleValue();
        if (history.workouts() >= spike.minWorkouts()
                && volume >= spike.minVolumeKg()
                && volume > spike.warnAbove() * history.biggestVolumeKg()) {
            findings.add(new Finding(
                    FlagRule.VOLUME_SPIKE,
                    Severity.WARNING,
                    "%s kg lifted in one session is more than %s times the biggest session before (%s kg)."
                            .formatted(
                                    whole(volume),
                                    BigDecimal.valueOf(spike.warnAbove()).stripTrailingZeros().toPlainString(),
                                    whole(history.biggestVolumeKg()))));
        }

        // A workout that pays nothing has nothing to hold.
        boolean severe = findings.stream().anyMatch(finding -> finding.severity() == Severity.SEVERE);
        boolean warned = findings.stream().anyMatch(finding -> finding.severity() == Severity.WARNING);
        boolean held = logging != Logging.TOO_LATE
                && (severe || (warned && history.trust() < rules.trust().holdWarningsBelow()));

        return new Result(logging, occurredAt, held, List.copyOf(findings), List.copyOf(sets), bestLoads, volumeKg);
    }

    /**
     * Whether the sets were typed in one after the other instead of logged as they were done. It
     * goes by the median gap, so a player who logs two or three sets together now and then is not
     * taken for one who typed in the whole workout.
     */
    private static boolean hurried(IntegrityRules.Timing timing, List<LoggedSet> sets) {
        List<Instant> times = sets.stream()
                .map(LoggedSet::performedAt)
                .filter(Objects::nonNull)
                .sorted()
                .toList();
        if (times.size() < Math.max(2, timing.minSets())) {
            return false;
        }
        List<Duration> gaps = new ArrayList<>(times.size() - 1);
        for (int i = 1; i < times.size(); i++) {
            gaps.add(Duration.between(times.get(i - 1), times.get(i)));
        }
        gaps.sort(null);
        Duration median = gaps.get((gaps.size() - 1) / 2);
        return median.compareTo(Duration.ofSeconds(timing.minMedianGapSeconds())) < 0;
    }

    /**
     * What a set works out at for a single rep (Epley's formula), which makes sets of different
     * lengths comparable. Null for a set that has no weight to compare: only exercises logged with
     * weight and reps have a baseline.
     */
    private static Double loadOf(IntegrityRules.Baseline rules, LoggedSet set) {
        if (set.kind() != ExerciseKind.WEIGHTS || set.weightKg() == null || set.reps() == null) {
            return null;
        }
        return set.weightKg().doubleValue() * (1 + Math.min(set.reps(), rules.maxRepsCounted()) / 30.0);
    }

    /** The player's baseline for an exercise, or null while they have not done it often enough. */
    private static Baseline baselineFor(IntegrityRules.Baseline rules, History history, UUID exerciseId) {
        Baseline baseline = history.baselines().get(exerciseId);
        return baseline != null && baseline.workouts() >= rules.minWorkouts() && baseline.bestLoad() > 0
                ? baseline
                : null;
    }

    private static String whole(double number) {
        return String.format(Locale.ROOT, "%,.0f", number);
    }
}
