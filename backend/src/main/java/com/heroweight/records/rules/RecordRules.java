package com.heroweight.records.rules;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The numbers records run on. They are data, one row of {@code record_rules} per version, and
 * nothing in the code repeats them. A change is a new version, added by a migration. What a
 * leaderboard asks of a video is in the board itself.
 */
public record RecordRules(Estimate estimate, Board board) {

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
}
