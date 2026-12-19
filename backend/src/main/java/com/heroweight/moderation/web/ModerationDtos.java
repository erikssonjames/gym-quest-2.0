package com.heroweight.moderation.web;

import com.heroweight.moderation.ReviewKind;
import com.heroweight.moderation.SanctionKind;
import com.heroweight.moderation.review.ReviewStatus;
import com.heroweight.moderation.review.Reviews;
import com.heroweight.moderation.sanction.Sanction;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The request and response bodies of the moderation endpoints. */
final class ModerationDtos {

    private ModerationDtos() {}

    @Schema(name = "Review", description = "One thing that waits for a reviewer to decide.")
    record ReviewResponse(
            @NotNull UUID id,
            @Schema(
                            description = "HELD_XP: a workout whose XP is held; approving pays it. APPEAL: a player's "
                                    + "appeal against a sanction; approving lifts the sanction. QUEST_VIDEO: a video "
                                    + "handed in to prove a skill quest; approving lets the player claim the quest. "
                                    + "RECORD_VIDEO: a video handed in to put a set on a leaderboard; approving "
                                    + "puts it there. REPORT: a post, a comment or a player that another player "
                                    + "reported; approving upholds the report, which removes the post or the "
                                    + "comment.")
                    @NotNull
                    ReviewKind kind,
            @Schema(description = "The workout, the sanction, the submission for a quest or a leaderboard, or what was reported, depending on `kind`.") @NotNull UUID subjectId,
            @Schema(description = "The player it is about.") @NotNull UUID userId,
            @Schema(description = "The name the player goes by. Missing while they have not picked one.") String username,
            @Schema(description = "When the thing happened. Missing when it has no one moment.") Instant occurredAt,
            @Schema(description = "Since when it has been waiting.") @NotNull Instant openedAt,
            @Schema(description = "What it is, in a sentence to show as it is.") @NotNull String summary,
            @Schema(description = "What is known about it, each a sentence to show as it is.") @NotNull
                    List<String> notes,
            @Schema(description = "The video that goes with it, to ask the media endpoints for. Missing without one.")
                    UUID videoId) {

        static ReviewResponse of(Reviews.Waiting waiting) {
            return new ReviewResponse(
                    waiting.review().getId(),
                    waiting.review().getKind(),
                    waiting.review().getSubjectId(),
                    waiting.review().getUserId(),
                    waiting.username(),
                    waiting.review().getOccurredAt(),
                    waiting.review().getOpenedAt(),
                    waiting.review().getSummary(),
                    waiting.review().getNotes(),
                    waiting.review().getVideoId());
        }
    }

    @Schema(name = "DecidedReview", description = "A review somebody decided, to look back at.")
    record DecidedReviewResponse(
            @NotNull UUID id,
            @Schema(description = "As in a waiting review.") @NotNull ReviewKind kind,
            @NotNull UUID subjectId,
            @Schema(description = "The player it was about.") @NotNull UUID userId,
            @Schema(description = "The name the player goes by. Missing while they have not picked one.") String username,
            @Schema(description = "What it was, in a sentence to show as it is.") @NotNull String summary,
            @Schema(description = "What was known about it, each a sentence to show as it is.") @NotNull
                    List<String> notes,
            @Schema(
                            description = "True when it was let through, false when it was turned down.",
                            requiredMode = Schema.RequiredMode.REQUIRED)
                    boolean approved,
            @NotNull Instant openedAt,
            @NotNull Instant decidedAt,
            @Schema(description = "The name of who decided. Missing when they have none.") String decidedBy,
            @Schema(description = "What the reviewer wrote down with it. Missing when they wrote nothing.")
                    String note) {

        static DecidedReviewResponse of(Reviews.Decided decided) {
            return new DecidedReviewResponse(
                    decided.review().getId(),
                    decided.review().getKind(),
                    decided.review().getSubjectId(),
                    decided.review().getUserId(),
                    decided.username(),
                    decided.review().getSummary(),
                    decided.review().getNotes(),
                    decided.review().getStatus() == ReviewStatus.APPROVED,
                    decided.review().getOpenedAt(),
                    decided.review().getDecidedAt(),
                    decided.reviewer(),
                    decided.review().getDecisionNote());
        }
    }

    @Schema(name = "DecidedReviewPage", description = "One stretch of the decided reviews, the latest decision first.")
    record DecidedReviewPageResponse(
            @NotNull List<DecidedReviewResponse> reviews,
            @Schema(description = "What to pass as `before` for the stretch after this one. Missing at the end.")
                    UUID next) {

        static DecidedReviewPageResponse of(Reviews.History history) {
            return new DecidedReviewPageResponse(
                    history.reviews().stream().map(DecidedReviewResponse::of).toList(), history.next());
        }
    }

    @Schema(name = "ReviewDecision")
    record DecisionRequest(
            @Schema(description = "True lets it through, false turns it down. Either way it is final.") @NotNull
                    Boolean approved,
            @Schema(
                            description = "Why. For an appeal this is the answer the player reads; otherwise it is "
                                    + "for whoever looks at the review later.")
                    @Size(max = 500)
                    String note) {}

    @Schema(name = "Sanction", description = "Something a reviewer did about a player, and what became of it.")
    record SanctionResponse(
            @NotNull UUID id,
            @NotNull UUID userId,
            @Schema(
                            description = "XP_REVERSAL: the XP of `workoutId` was taken back. LEADERBOARD_EXCLUSION: the "
                                    + "player is left out of leaderboards. BAN: the account can only read its sanctions "
                                    + "and appeal.")
                    @NotNull
                    SanctionKind kind,
            @Schema(description = "The workout whose XP was taken back. Only with XP_REVERSAL.") UUID workoutId,
            @Schema(description = "Why, in the reviewer's words.") @NotNull String reason,
            @NotNull Instant imposedAt,
            @Schema(description = "Since when it no longer applies. Missing while it is in place.") Instant liftedAt,
            @Schema(description = "The player's appeal. Missing while they have not appealed.") AppealResponse appeal) {

        static SanctionResponse of(Sanction sanction) {
            return new SanctionResponse(
                    sanction.getId(),
                    sanction.getUserId(),
                    sanction.getKind(),
                    sanction.getWorkoutId(),
                    sanction.getReason(),
                    sanction.getImposedAt(),
                    sanction.getLiftedAt(),
                    sanction.isAppealed() ? AppealResponse.of(sanction) : null);
        }
    }

    @Schema(name = "AppealStatus")
    enum AppealStatus {
        /** Waiting for a reviewer. */
        OPEN,
        /** The sanction was lifted because of it. */
        GRANTED,
        REFUSED
    }

    @Schema(name = "Appeal", description = "A player's one appeal against a sanction.")
    record AppealResponse(
            @NotNull String text,
            @NotNull Instant submittedAt,
            @NotNull AppealStatus status,
            @Schema(description = "What the reviewer answered, if they wrote anything.") String answer,
            @Schema(description = "Missing while the appeal is open.") Instant decidedAt) {

        static AppealResponse of(Sanction sanction) {
            Boolean granted = sanction.getAppealGranted();
            return new AppealResponse(
                    sanction.getAppealText(),
                    sanction.getAppealedAt(),
                    granted == null ? AppealStatus.OPEN : granted ? AppealStatus.GRANTED : AppealStatus.REFUSED,
                    sanction.getAppealAnswer(),
                    sanction.getAppealDecidedAt());
        }
    }

    @Schema(name = "ImposeSanctionRequest")
    record ImposeRequest(
            @Schema(description = "The player to sanction.") @NotNull UUID userId,
            @NotNull SanctionKind kind,
            @Schema(description = "The workout whose XP is taken back. Needed for XP_REVERSAL, and only for that.")
                    UUID workoutId,
            @Schema(description = "Why. The player reads this.") @NotBlank @Size(max = 500) String reason) {}

    @Schema(name = "LiftSanctionRequest")
    record LiftRequest(
            @Schema(description = "Why. If an appeal is waiting, this is the answer the player reads.") @Size(max = 500)
                    String note) {}

    @Schema(name = "AppealRequest")
    record AppealRequest(
            @Schema(description = "What the player has to say. There is one appeal per sanction.")
                    @NotBlank
                    @Size(max = 1000)
                    String text) {}
}
