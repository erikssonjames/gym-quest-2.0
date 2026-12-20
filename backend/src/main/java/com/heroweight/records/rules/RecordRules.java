package com.heroweight.records.rules;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The numbers records run on. They are data, one row of {@code record_rules} per version, and
 * nothing in the code repeats them. A change is a new version, added by a migration. What a
 * leaderboard asks of a video is in the board itself.
 */
public record RecordRules(Estimate estimate, Board board, Analysis analysis, Week week) {

    /** Strict on purpose: a misspelt name in the rules must fail, not quietly count as left out. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    /** Reads rules as they are stored: one JSON document. */
    public static RecordRules fromJson(String json) {
        return JSON.readValue(json, RecordRules.class);
    }

    /**
     * What a set of several reps says about the weight its player could lift once.
     *
     * @param maxReps a set of more reps than this gives no estimate
     */
    public record Estimate(int maxReps) {

        public Estimate {
            if (maxReps < 1) {
                throw new IllegalArgumentException("An estimate needs sets of at least one rep.");
            }
        }
    }

    /** @param size how many places of a leaderboard one answer lists */
    public record Board(int size) {

        public Board {
            if (size < 1) {
                throw new IllegalArgumentException("A leaderboard lists at least one place.");
            }
        }
    }

    /**
     * What the analysis of a player's training runs on ({@code docs/decisions/0052}).
     *
     * @param freeDays how many days back the charts of an exercise go without HeroWeight Plus
     * @param workingSetPercent a set below this share of the session's heaviest set of the exercise is a warm-up
     * @param trendSessions with fewer sessions than this no direction is named
     * @param trendDays with the first and last session closer together than this neither
     * @param levelPercent a change a month of less than this share of the average counts as none
     * @param plateauSessions how many sessions without a new best make a plateau
     * @param plateauDays how many days those sessions must span
     * @param longestPeriodDays the longest period that can be asked about
     */
    public record Analysis(
            int freeDays,
            int workingSetPercent,
            int trendSessions,
            int trendDays,
            double levelPercent,
            int plateauSessions,
            int plateauDays,
            int longestPeriodDays) {

        public Analysis {
            if (freeDays < 1 || longestPeriodDays < 1) {
                throw new IllegalArgumentException("A period has at least one day.");
            }
            if (workingSetPercent < 0 || workingSetPercent > 100) {
                throw new IllegalArgumentException("A share is between 0 and 100 percent.");
            }
            if (trendSessions < 2 || trendDays < 1) {
                throw new IllegalArgumentException("A direction needs two sessions on different days.");
            }
            if (levelPercent < 0 || plateauSessions < 1 || plateauDays < 0) {
                throw new IllegalArgumentException("The numbers of a trend cannot be negative.");
            }
        }
    }

    /**
     * What a week is compared with in the weekly report ({@code docs/decisions/0053}).
     *
     * @param averageWeeks an average is of this many weeks before it, and an exercise has improved when its best
     *     of this many weeks is above its best of as many before them
     * @param consistencyWeeks for how many weeks, this one included, the days trained are told
     * @param listed how many improvements, and how many plateaus, are named at most
     */
    public record Week(int averageWeeks, int consistencyWeeks, int listed) {

        public Week {
            if (averageWeeks < 1 || consistencyWeeks < 1 || listed < 1) {
                throw new IllegalArgumentException("A week is compared with at least one other.");
            }
        }
    }
}
