package com.heroweight.progression.web;

import com.heroweight.training.Skill;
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
            @Schema(
                            description = "XP that is held until a reviewer has looked at the workouts it is for. "
                                    + "It is not part of `totalXp` or of any level. 0 when nothing is held.",
                            requiredMode = RequiredMode.REQUIRED)
                    long heldXp,
            @Schema(description = "XP earned since reaching `level`.", requiredMode = RequiredMode.REQUIRED)
                    long xpIntoLevel,
            @Schema(description = "XP between `level` and the next one.", requiredMode = RequiredMode.REQUIRED)
                    long xpForLevel,
            @NotNull RankResponse rank,
            @Schema(description = "The rank after this one. Missing at the highest rank.") RankResponse nextRank,
            @Schema(description = "Every rank there is, from the lowest up, for the app to show the way ahead.")
                    @NotNull
                    List<RankResponse> ranks,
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
            @Schema(description = "What the player got. 0 while the XP is held.", requiredMode = RequiredMode.REQUIRED)
                    long xp,
            @Schema(
                            description = "XP that is held until a reviewer has looked at the workout. It is not part of "
                                    + "the player's levels yet. Missing when nothing is held.")
                    Long heldXp,
            @Schema(
                            description = "What the limit on a day's workouts took off this one. Missing when the limit "
                                    + "took nothing.")
                    Long dailyLimitXp,
            @Schema(description = "The split of `xp` over the skills it was earned in, or of `heldXp` while it is held.")
                    @NotNull
                    List<SkillXp> skills) {}

    @Schema(name = "SkillXp")
    record SkillXp(@NotNull Skill skill, @Schema(requiredMode = RequiredMode.REQUIRED) long xp) {}
}
