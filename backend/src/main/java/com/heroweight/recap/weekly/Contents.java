package com.heroweight.recap.weekly;

import com.heroweight.progression.XpWeeks;
import com.heroweight.quests.RewardWeeks;
import com.heroweight.records.TrainingWeeks;
import tools.jackson.databind.json.JsonMapper;

/**
 * What a week came to, as it is stored. Numbers only, each from the module it belongs to; the records
 * a week set are the one thing that is a sentence. What only members see is in it for everybody and
 * taken out when it is read.
 *
 * <p>A report that was written once is read for years, so a field can be added here and not renamed. Where
 * old reports should have the new field too, a migration sets {@code due_at} and they are worked out again.
 */
public record Contents(TrainingWeeks.Week training, XpWeeks.Week xp, RewardWeeks.Week rewards) {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    public static Contents fromJson(String json) {
        return JSON.readValue(json, Contents.class);
    }

    public String toJson() {
        return JSON.writeValueAsString(this);
    }
}
