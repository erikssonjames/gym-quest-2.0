package com.heroweight.social.web;

import com.heroweight.identity.Face;
import com.heroweight.social.ReactionKind;
import com.heroweight.social.feed.Feed;
import com.heroweight.social.feed.Post;
import com.heroweight.social.feed.PostKind;
import com.heroweight.social.graph.Graph;
import com.heroweight.social.graph.Players;
import com.heroweight.social.report.ReportReason;
import com.heroweight.social.ReportSubject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** The request and response bodies of the social endpoints. */
final class SocialDtos {

    private static final String RELATIONS = "NONE: the reader does not follow them. REQUESTED: the reader has asked "
            + "to, and their account is private. FOLLOWING: the reader follows them.";

    private SocialDtos() {}

    @Schema(name = "PlayerCard", description = "A player as other players see them in a list.")
    record PlayerCardResponse(
            @NotNull UUID id,
            @Schema(description = "The name the player goes by. Missing while they have not picked one.")
                    String username,
            @Schema(description = "What the player is shown by next to the name.") @NotNull Face face,
            @Schema(description = "The overall level.", requiredMode = RequiredMode.REQUIRED) int level,
            @Schema(description = "The rank, by its stable name, for the app to pick the artwork by.") @NotNull
                    String rankId,
            @NotNull String rankName,
            @Schema(description = RELATIONS) @NotNull Graph.Relation relation,
            @Schema(description = "It is the reader.", requiredMode = RequiredMode.REQUIRED) boolean me) {

        static PlayerCardResponse of(Players.Card card) {
            return new PlayerCardResponse(
                    card.id(),
                    card.username(),
                    card.face(),
                    card.level().level(),
                    card.level().rankId(),
                    card.level().rankName(),
                    card.relation(),
                    card.reader());
        }
    }

    @Schema(name = "PlayerPage", description = "A player's page as one reader sees it.")
    record PlayerPageResponse(
            @NotNull UUID id,
            @Schema(description = "The name the player goes by. Missing while they have not picked one.")
                    String username,
            @Schema(description = "What the player is shown by next to the name.") @NotNull Face face,
            @Schema(requiredMode = RequiredMode.REQUIRED) int level,
            @NotNull String rankId,
            @NotNull String rankName,
            @Schema(description = "It is the reader.", requiredMode = RequiredMode.REQUIRED) boolean me,
            @Schema(description = RELATIONS) @NotNull Graph.Relation relation,
            @Schema(description = "They follow the reader.", requiredMode = RequiredMode.REQUIRED)
                    boolean followsMe,
            @Schema(
                            description = "The reader has blocked them. Nothing of them is shown until that ends.",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean blocked,
            @Schema(description = "Their account is private.", requiredMode = RequiredMode.REQUIRED)
                    boolean privateAccount,
            @Schema(
                            description = "Whether the reader may read their posts and see whom they follow. False "
                                    + "for a private account the reader does not follow, and for a blocked player.",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean visible,
            @Schema(requiredMode = RequiredMode.REQUIRED) long followers,
            @Schema(requiredMode = RequiredMode.REQUIRED) long following) {

        static PlayerPageResponse of(Players.Page page) {
            return new PlayerPageResponse(
                    page.card().id(),
                    page.card().username(),
                    page.card().face(),
                    page.card().level().level(),
                    page.card().level().rankId(),
                    page.card().level().rankName(),
                    page.card().reader(),
                    page.tie().relation(),
                    page.tie().followsReader(),
                    page.tie().blocked(),
                    page.tie().privateAccount(),
                    page.tie().visible(),
                    page.followers(),
                    page.following());
        }
    }

    @Schema(name = "FollowRequest", description = "Somebody who has asked to follow the reader.")
    record FollowRequestResponse(@NotNull PlayerCardResponse player, @NotNull Instant requestedAt) {

        static FollowRequestResponse of(Players.Request request) {
            return new FollowRequestResponse(PlayerCardResponse.of(request.card()), request.requestedAt());
        }
    }

    @Schema(name = "SocialSettings", description = "What the player has said about who may see them.")
    record SettingsResponse(
            @Schema(
                            description = "A private account is only read by the followers its owner let in, and a "
                                    + "follow of it is a request.",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean privateAccount,
            @Schema(
                            description = "Whether the player's milestones post themselves to the feed: a rank, a "
                                    + "round level, a badge's tier, a quest done once, personal records, a place "
                                    + "on a leaderboard. A session is shared by hand either way.",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean postsMilestones,
            @Schema(description = "How many requests to follow wait for an answer.", requiredMode = RequiredMode.REQUIRED)
                    long followRequests) {}

    @Schema(name = "SocialSettingsRequest")
    record SettingsRequest(
            @NotNull Boolean privateAccount,
            @Schema(description = "Left out, it stays as it is.") Boolean postsMilestones) {}

    @Schema(name = "ReactionCount")
    record ReactionCountResponse(@NotNull ReactionKind kind, @Schema(requiredMode = RequiredMode.REQUIRED) long count) {}

    @Schema(name = "SharedExercise")
    record SharedExerciseResponse(@NotNull String name, @Schema(requiredMode = RequiredMode.REQUIRED) int sets) {}

    @Schema(name = "SharedWorkout", description = "A shared session in numbers: what the post's lines say in words.")
    record SharedWorkoutResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) int minutes,
            @Schema(requiredMode = RequiredMode.REQUIRED) int sets,
            @Schema(description = "Missing when nothing was lifted.") Long volumeKg,
            @Schema(description = "In the order they were first done. A long session names its first ones.") @NotNull
                    List<SharedExerciseResponse> exercises,
            @Schema(description = "How many exercises are not named.", requiredMode = RequiredMode.REQUIRED)
                    int moreExercises) {

        static SharedWorkoutResponse of(Post.SharedWorkout workout) {
            return new SharedWorkoutResponse(
                    workout.minutes(),
                    workout.sets(),
                    workout.volumeKg(),
                    workout.exercises().stream()
                            .map(exercise -> new SharedExerciseResponse(exercise.name(), exercise.sets()))
                            .toList(),
                    workout.moreExercises());
        }
    }

    @Schema(
            name = "Post",
            description = "A post on the feed as one reader sees it. What it says is written by the backend, in "
                    + "sentences to show as they are.")
    record PostResponse(
            @NotNull UUID id,
            @Schema(
                            description = "WORKOUT: a session its player shared. LEVEL: a rank or a round level "
                                    + "reached. REWARD: a badge tier, a step of the journey or a skill quest. RECORD: "
                                    + "personal records a workout set. LEADERBOARD: a set a reviewer accepted onto a "
                                    + "leaderboard.")
                    @NotNull
                    PostKind kind,
            @NotNull PlayerCardResponse author,
            @Schema(description = "When the thing happened.") @NotNull Instant occurredAt,
            @NotNull String headline,
            @Schema(description = "More about it, a sentence each.") @NotNull List<String> lines,
            @Schema(description = "The level reached. Only with LEVEL.") Integer level,
            @Schema(description = "The rank the player was in then, by its stable name. Only with LEVEL.") String rankId,
            @Schema(description = "What the reward paid. Only with REWARD.") Long xp,
            @Schema(description = "The leaderboard. Only with LEADERBOARD.") String boardId,
            @Schema(
                            description = "The submission whose video can be watched from the leaderboard endpoints. "
                                    + "Only with LEADERBOARD.")
                    UUID submissionId,
            @Schema(description = "The shared session. Only with WORKOUT, and only for its owner.") UUID workoutId,
            @Schema(
                            description = "What was done, to lay out in place of the lines. Only with WORKOUT, and "
                                    + "missing for a session that was shared before there was this.")
                    SharedWorkoutResponse workout,
            @Schema(description = "How many reactions of each kind it has. A kind nobody chose is left out.") @NotNull
                    List<ReactionCountResponse> reactions,
            @Schema(description = "The reader's own reaction. Missing without one.") ReactionKind myReaction,
            @Schema(requiredMode = RequiredMode.REQUIRED) long comments,
            @Schema(description = "It is the reader's own.", requiredMode = RequiredMode.REQUIRED) boolean mine) {

        static PostResponse of(Feed.Shown shown) {
            Post post = shown.post();
            boolean mine = shown.author().reader();
            return new PostResponse(
                    post.getId(),
                    post.getKind(),
                    PlayerCardResponse.of(shown.author()),
                    post.getOccurredAt(),
                    post.getHeadline(),
                    post.getLines(),
                    post.getLevel(),
                    post.getRankId(),
                    post.getXp(),
                    post.getBoardId(),
                    post.getKind() == PostKind.LEADERBOARD ? post.getSubjectId() : null,
                    post.getKind() == PostKind.WORKOUT && mine ? post.getWorkoutId() : null,
                    post.getWorkout() == null ? null : SharedWorkoutResponse.of(post.getWorkout()),
                    Arrays.stream(ReactionKind.values())
                            .filter(kind -> shown.reactions().containsKey(kind))
                            .map(kind -> new ReactionCountResponse(kind, shown.reactions().get(kind)))
                            .toList(),
                    shown.mine(),
                    shown.comments(),
                    mine);
        }
    }

    @Schema(name = "FeedPage", description = "One stretch of a feed, the newest post first.")
    record FeedPageResponse(
            @NotNull List<PostResponse> posts,
            @Schema(description = "What to pass as `before` for the stretch after this one. Missing at the end.")
                    UUID next) {

        static FeedPageResponse of(Feed.Page page) {
            return new FeedPageResponse(page.posts().stream().map(PostResponse::of).toList(), page.next());
        }
    }

    @Schema(name = "WorkoutShare", description = "Whether a session of the player's is on the feed.")
    record WorkoutShareResponse(@Schema(description = "The post it was shared as. Missing while it is not shared.") UUID postId) {}

    @Schema(name = "ReactionRequest")
    record ReactionRequest(@NotNull ReactionKind kind) {}

    @Schema(name = "Comment", description = "A comment under a post.")
    record CommentResponse(
            @NotNull UUID id,
            @NotNull PlayerCardResponse author,
            @NotNull String text,
            @NotNull Instant createdAt,
            @Schema(
                            description = "The reader can remove it: they wrote it, or it is under their post.",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean removable) {

        static CommentResponse of(Feed.Written written) {
            return new CommentResponse(
                    written.comment().getId(),
                    PlayerCardResponse.of(written.author()),
                    written.comment().getBody(),
                    written.comment().getCreatedAt(),
                    written.removable());
        }
    }

    @Schema(name = "CommentPage", description = "One stretch of the comments under a post, the oldest of it first.")
    record CommentPageResponse(
            @NotNull List<CommentResponse> comments,
            @Schema(
                            description = "What to pass as `before` for the stretch before this one. Missing when "
                                    + "this one begins with the post's first comment.")
                    UUID earlier) {

        static CommentPageResponse of(Feed.CommentPage page) {
            return new CommentPageResponse(
                    page.comments().stream().map(CommentResponse::of).toList(), page.earlier());
        }
    }

    @Schema(name = "CommentRequest")
    record CommentRequest(@NotBlank @Size(max = 500) String text) {}

    @Schema(name = "ReportRequest")
    record ReportRequest(
            @Schema(description = "What is reported: a POST, a COMMENT or a PLAYER.") @NotNull ReportSubject subject,
            @Schema(description = "The post, the comment or the player.") @NotNull UUID subjectId,
            @NotNull ReportReason reason,
            @Schema(description = "What the reporter has to say about it. A reviewer reads it.") @Size(max = 500)
                    String note) {}
}
