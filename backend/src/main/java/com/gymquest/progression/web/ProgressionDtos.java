package com.gymquest.progression.web;

import com.gymquest.training.Skill;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/** The response bodies of the progression endpoints. */
final class ProgressionDtos {

    private ProgressionDtos() {}

    @Schema(
            name = "Progression",
            description = "Where the player stands. Levels are worked out by the backend; the app shows them as "
                    + "they are and never computes one.")
    record ProgressionResponse(
            @Schema(description = "The overall level, from all XP.", requiredMode = RequiredMode.REQUIRED) int level,
            @Schema(description = "Everything the player has earned.", requiredMode = RequiredMode.REQUIRED)
                    long totalXp,
            @Schema(description = "XP earned since reaching `level`.", requiredMode = RequiredMode.REQUIRED)
                    long xpIntoLevel,
            @Schema(description = "XP between `level` and the next one.", requiredMode = RequiredMode.REQUIRED)
                    long xpForLevel,
            @NotNull RankResponse rank,
            @Schema(description = "The rank after this one. Missing at the highest rank.") RankResponse nextRank,
            @Schema(description = "The levels of all skills added up.", requiredMode = RequiredMode.REQUIRED)
                    int totalLevel,
            @Schema(description = "Every skill, in a fixed order, also the ones nothing was earned in yet.") @NotNull
                    List<SkillResponse> skills) {}

    @Schema(name = "Rank", description = "A named stretch of overall levels.")
    record RankResponse(
            @Schema(description = "A stable name, e.g. \"bronze\", for the app to pick the artwork by.") @NotNull
                    String id,
            @NotNull String name,
            @Schema(description = "The overall level the rank starts at.", requiredMode = RequiredMode.REQUIRED)
                    int level) {}

    @Schema(name = "SkillProgress", description = "The player's standing in one skill.")
    record SkillResponse(
            @NotNull Skill skill,
            @Schema(requiredMode = RequiredMode.REQUIRED) int level,
            @Schema(description = "XP earned in this skill.", requiredMode = RequiredMode.REQUIRED) long xp,
            @Schema(requiredMode = RequiredMode.REQUIRED) long xpIntoLevel,
            @Schema(requiredMode = RequiredMode.REQUIRED) long xpForLevel) {}

    @Schema(name = "WorkoutXp", description = "What one finished workout paid.")
    record WorkoutXpResponse(
            @NotNull UUID workoutId,
            @Schema(requiredMode = RequiredMode.REQUIRED) long xp,
            @Schema(description = "The same XP, split over the skills it was earned in.") @NotNull
                    List<SkillXp> skills) {}

    @Schema(name = "SkillXp")
    record SkillXp(@NotNull Skill skill, @Schema(requiredMode = RequiredMode.REQUIRED) long xp) {}
}
