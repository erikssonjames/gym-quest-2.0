package com.heroweight.integrity.rules;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The thresholds the plausibility rules run on. They are data, one row of {@code integrity_rules}
 * per version, and nothing in the code repeats them. A change is a new version, added by a
 * migration.
 */
public record IntegrityRules(Timing timing, Baseline baseline, LoadJump loadJump, VolumeSpike volumeSpike, Trust trust) {

    /** Strict on purpose: a misspelt name in the rules must fail, not quietly count as left out. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    /** Reads rules as they are stored: one JSON document. */
    public static IntegrityRules fromJson(String json) {
        return JSON.readValue(json, IntegrityRules.class);
    }

    /**
     * When a workout counts as logged live.
     *
     * @param minSets workouts with fewer sets are not judged by their pace
     * @param minMedianGapSeconds sets logged closer together than this, by the median gap, were typed in afterwards
     * @param onTimeHours a workout received later than this after it ended counts as logged afterwards
     * @param lateDays a workout received later than this after it ended is too late to pay
     * @param clockToleranceMinutes how far ahead of the backend a phone's clock may run before it is noted
     */
    public record Timing(
            int minSets, int minMedianGapSeconds, int onTimeHours, int lateDays, int clockToleranceMinutes) {}

    /**
     * What a player's own baseline for an exercise is: their best set of the last {@code windowDays}
     * days, as the weight it works out at for a single rep.
     *
     * @param minWorkouts an exercise has a baseline once this many earlier workouts had it
     * @param maxRepsCounted reps beyond this add nothing to what a set works out at
     */
    public record Baseline(int windowDays, int minWorkouts, int maxRepsCounted) {}

    /**
     * A set far above the player's own baseline.
     *
     * @param warnAbove flagged when it works out above this many times the baseline
     * @param holdAbove its workout is held above this many times the baseline
     * @param minJumpKg neither, unless the difference is more than this
     */
    public record LoadJump(double warnAbove, double holdAbove, double minJumpKg) {}

    /**
     * A workout that lifts far more than any of the player's workouts before.
     *
     * @param minWorkouts only once this many workouts are known
     * @param warnAbove flagged above this many times the biggest of them
     * @param minVolumeKg smaller workouts are never a spike
     */
    public record VolumeSpike(int minWorkouts, double warnAbove, double minVolumeKg) {}

    /**
     * The trust score: where a player starts, and what each assessed workout does to it. It stays
     * between 0 and 100.
     *
     * @param clean for a workout with nothing worse than a note
     * @param warning for a workout with a warning that was paid all the same
     * @param held for a workout whose XP is held and not decided yet
     * @param approved for a held workout a reviewer let through
     * @param rejected for a held workout a reviewer turned down
     * @param holdWarningsBelow below this score a warning is enough to hold the XP
     */
    public record Trust(
            int start, int clean, int warning, int held, int approved, int rejected, int holdWarningsBelow) {}
}
