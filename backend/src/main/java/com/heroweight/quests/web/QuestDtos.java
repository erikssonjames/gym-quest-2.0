package com.heroweight.quests.web;

import com.heroweight.quests.catalog.Metric;
import com.heroweight.quests.catalog.QuestKind;
import com.heroweight.quests.play.Badges;
import com.heroweight.quests.play.QuestSubmission;
import com.heroweight.quests.play.Quests;
import com.heroweight.quests.play.SubmissionStatus;
import com.heroweight.training.Skill;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** The request and response bodies of the quest and badge endpoints. */
final class QuestDtos {

    private QuestDtos() {}

    @Schema(
            name = "QuestBoard",
            description = "The player's quests as they stand. Progress is counted by the backend from the "
                    + "workouts that count; the app shows it and never counts itself.")
    record BoardResponse(
            @Schema(
                            description = "How many weeks in a row the player has trained, up to this one. A week "
                                    + "that is still running does not break it.",
                            requiredMode = RequiredMode.REQUIRED)
                    int streakWeeks,
            @Schema(description = "Today's quests, by the player's own calendar.") @NotNull PeriodResponse today,
            @Schema(description = "This week's quests. A week runs from Monday to Sunday.") @NotNull
                    PeriodResponse week,
            @Schema(
                            description = "Quests of days and weeks that are over, which are done and whose reward "
                                    + "can still be claimed. Usually empty.")
                    @NotNull
                    List<QuestResponse> earlier,
            @NotNull JourneyResponse journey,
            @Schema(
                            description = "Skill quests: the ones the player can go for, and the ones they have "
                                    + "done. Each is proven with a video.")
                    @NotNull
                    List<QuestResponse> skill) {

        static BoardResponse of(Quests.Board board) {
            return new BoardResponse(
                    board.streakWeeks(),
                    PeriodResponse.of(board.today()),
                    PeriodResponse.of(board.week()),
                    board.earlier().stream().map(QuestResponse::of).toList(),
                    new JourneyResponse(
                            board.journeyDone(),
                            board.journeyTotal(),
                            board.journey().stream().map(QuestResponse::of).toList()),
                    board.skill().stream().map(QuestResponse::of).toList());
        }
    }

    @Schema(name = "QuestPeriod", description = "The quests of one day or one week.")
    record PeriodResponse(
            @Schema(description = "The day, or the Monday of the week. Send it back when claiming one of its quests.")
                    @NotNull
                    LocalDate period,
            @Schema(description = "When it is over: the player's next midnight, or the one after Sunday.") @NotNull
                    Instant endsAt,
            @NotNull List<QuestResponse> quests) {

        static PeriodResponse of(Quests.Period period) {
            return new PeriodResponse(
                    period.start(),
                    period.endsAt(),
                    period.quests().stream().map(QuestResponse::of).toList());
        }
    }

    @Schema(name = "QuestJourney", description = "The quest line every player walks, one step at a time.")
    record JourneyResponse(
            @Schema(description = "How many of its quests the player has claimed.", requiredMode = RequiredMode.REQUIRED)
                    int done,
            @Schema(requiredMode = RequiredMode.REQUIRED) int total,
            @Schema(description = "The step the player is on. Empty when the journey is done.") @NotNull
                    List<QuestResponse> quests) {}

    @Schema(name = "Quest", description = "One quest as the player stands in it.")
    record QuestResponse(
            @Schema(description = "A name, such as `daily-train`.") @NotNull String id,
            @Schema(
                            description = "DAILY and WEEKLY quests are drawn for a day or a week. JOURNEY and SKILL "
                                    + "quests are done once; a SKILL quest is proven with a video.")
                    @NotNull
                    QuestKind kind,
            @Schema(description = "The day or the Monday it was drawn for. Missing for a quest that is done once.")
                    LocalDate period,
            @NotNull String title,
            @Schema(description = "A sentence more. For a SKILL quest: what the video has to show.") String detail,
            @Schema(description = "What it counts, for the app to pick an icon and a unit by. Missing for a SKILL quest.")
                    Metric metric,
            @Schema(description = "How much of `target` is done, never more than it.", requiredMode = RequiredMode.REQUIRED)
                    long progress,
            @Schema(description = "1 for a SKILL quest: the one accepted video.", requiredMode = RequiredMode.REQUIRED)
                    long target,
            @Schema(description = "What claiming it pays.", requiredMode = RequiredMode.REQUIRED) long xp,
            @Schema(description = "The skill the XP is paid in. Missing for XP that only counts towards the overall level.")
                    Skill rewardSkill,
            @Schema(
                            description = "OPEN: still to do, or waiting for a reviewer. CLAIMABLE: done, the reward "
                                    + "waits. CLAIMED: the reward was paid.")
                    @NotNull
                    Quests.State state,
            @Schema(description = "For a SKILL quest: the last video the player handed in. Missing before the first.")
                    SubmissionResponse submission) {

        static QuestResponse of(Quests.Standing standing) {
            return new QuestResponse(
                    standing.quest().getId(),
                    standing.quest().getKind(),
                    standing.period(),
                    standing.quest().getTitle(),
                    standing.quest().getDetail(),
                    standing.quest().getMetric(),
                    standing.progress(),
                    standing.quest().getTarget(),
                    standing.quest().getXp(),
                    standing.quest().getRewardSkill(),
                    standing.state(),
                    standing.submission() == null ? null : SubmissionResponse.of(standing.submission()));
        }
    }

    @Schema(name = "QuestSubmission", description = "A video handed in to prove a skill quest.")
    record SubmissionResponse(
            @NotNull UUID id,
            @Schema(description = "The video, to ask the media endpoints for.") @NotNull UUID videoId,
            @Schema(
                            description = "PENDING: it waits for a reviewer. APPROVED: accepted, the quest can be "
                                    + "claimed. REJECTED: turned down; another video can be handed in.")
                    @NotNull
                    SubmissionStatus status,
            @Schema(description = "What the reviewer wrote down, a sentence to show as it is. Missing without one.")
                    String note,
            @NotNull Instant createdAt) {

        static SubmissionResponse of(QuestSubmission submission) {
            return new SubmissionResponse(
                    submission.getId(),
                    submission.getVideoId(),
                    submission.getStatus(),
                    submission.getNote(),
                    submission.getCreatedAt());
        }
    }

    @Schema(name = "SubmitQuestVideoRequest")
    record SubmitRequest(
            @Schema(description = "A video of the player's own that was uploaded and has passed its check.") @NotNull
                    UUID videoId) {}

    @Schema(
            name = "Badge",
            description = "Something that is counted for as long as the player plays, with tiers along the way. "
                    + "A tier pays by itself when it is reached.")
    record BadgeResponse(
            @Schema(description = "A name, such as `frequent-lifter`.") @NotNull String id,
            @NotNull String name,
            @Schema(description = "What it counts, in a sentence.") @NotNull String detail,
            @Schema(description = "What it counts, for the app to pick an icon and a unit by.") @NotNull Metric metric,
            @Schema(description = "The highest tier the player holds. 0 before the first.", requiredMode = RequiredMode.REQUIRED)
                    int tier,
            @Schema(description = "How many tiers it has.", requiredMode = RequiredMode.REQUIRED) int tiers,
            @Schema(description = "What it counts, as it stands now.", requiredMode = RequiredMode.REQUIRED)
                    long progress,
            @Schema(description = "What the next tier takes. Missing when the player holds the last one.") Long target,
            @Schema(description = "What the next tier pays. Missing when the player holds the last one.") Long xp,
            @Schema(
                            description = "What the tier the player holds paid when it was reached, for the app to "
                                    + "say so the first time it shows the tier. Missing before the first tier.")
                    Long tierXp) {

        static BadgeResponse of(Badges.Standing standing) {
            return new BadgeResponse(
                    standing.badge().getId(),
                    standing.badge().getName(),
                    standing.badge().getDetail(),
                    standing.badge().getMetric(),
                    standing.tier(),
                    standing.badge().getTiers().size(),
                    standing.progress(),
                    standing.next().map(next -> (long) next.target()).orElse(null),
                    standing.next().map(next -> (long) next.xp()).orElse(null),
                    standing.badge().getTiers().stream()
                            .filter(held -> held.tier() == standing.tier())
                            .findFirst()
                            .map(held -> (long) held.xp())
                            .orElse(null));
        }
    }
}
