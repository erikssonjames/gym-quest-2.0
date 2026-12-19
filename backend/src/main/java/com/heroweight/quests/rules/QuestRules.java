package com.heroweight.quests.rules;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The numbers quests run on that belong to no single quest. They are data, one row of
 * {@code quest_rules} per version, and nothing in the code repeats them. A change is a new
 * version, added by a migration. What a quest asks and pays is in the quest itself.
 */
public record QuestRules(Streak streak, Claim claim) {

    /** Strict on purpose: a misspelt name in the rules must fail, not quietly count as left out. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    /** Reads rules as they are stored: one JSON document. */
    public static QuestRules fromJson(String json) {
        return JSON.readValue(json, QuestRules.class);
    }

    /**
     * The streak is counted in weeks, from Monday to Sunday by the player's own calendar.
     *
     * @param daysPerWeek a week counts when the player trained on this many days of it
     */
    public record Streak(int daysPerWeek) {

        public Streak {
            if (daysPerWeek < 1 || daysPerWeek > 7) {
                throw new IllegalArgumentException("A week has between one and seven days to train on.");
            }
        }
    }

    /** @param days a finished quest can still be claimed this many days after its day or week ended */
    public record Claim(int days) {

        public Claim {
            if (days < 0) {
                throw new IllegalArgumentException("The days a claim stays open cannot be negative.");
            }
        }
    }
}
