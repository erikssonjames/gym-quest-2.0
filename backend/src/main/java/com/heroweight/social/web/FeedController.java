package com.heroweight.social.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.social.feed.Feed;
import com.heroweight.social.feed.Post;
import com.heroweight.social.feed.Posting;
import com.heroweight.social.web.SocialDtos.CommentPageResponse;
import com.heroweight.social.web.SocialDtos.CommentRequest;
import com.heroweight.social.web.SocialDtos.CommentResponse;
import com.heroweight.social.web.SocialDtos.FeedPageResponse;
import com.heroweight.social.web.SocialDtos.PostResponse;
import com.heroweight.social.web.SocialDtos.ReactionRequest;
import com.heroweight.social.web.SocialDtos.WorkoutShareResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The feed: reading it, sharing a session to it, and reacting to and commenting on its posts. */
@RestController
@RequestMapping("/api/v1/feed")
@Tag(name = "social")
@SecurityRequirement(name = "accessToken")
class FeedController {

    private final Feed feed;
    private final Posting posting;

    FeedController(Feed feed, Posting posting) {
        this.feed = feed;
        this.posting = posting;
    }

    @GetMapping
    @Operation(
            operationId = "getFeed",
            summary = "The player's feed, the newest post first",
            description = "The posts of everybody the player follows, and their own, 20 at a time. A milestone "
                    + "posts itself a moment after it happened; a session is only there when its player "
                    + "shared it. A post leaves the feed with the workout it rests on.")
    FeedPageResponse feed(
            @AuthenticationPrincipal CurrentUser caller,
            @Parameter(description = "The `next` of the stretch before. Left out, the newest posts.")
                    @RequestParam(required = false)
                    UUID before) {
        return FeedPageResponse.of(feed.home(caller.userId(), before));
    }

    @GetMapping("/posts/{postId}")
    @Operation(
            operationId = "getPost",
            summary = "One post",
            description = "`post_not_found` for a post the reader may not read, or that is off the feed.")
    PostResponse post(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID postId) {
        return PostResponse.of(feed.one(caller.userId(), postId));
    }

    @DeleteMapping("/posts/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "removePost",
            summary = "Take a post of the player's off the feed",
            description = "Any post can be taken off, also one that posted itself. Taking it off twice "
                    + "changes nothing. A shared session can be shared again afterwards.")
    void remove(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID postId) {
        feed.remove(caller.userId(), postId);
    }

    @GetMapping("/workouts/{workoutId}")
    @Operation(
            operationId = "getWorkoutShare",
            summary = "Whether a session of the player's is on the feed",
            description = "A session is never posted by itself.")
    WorkoutShareResponse shared(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID workoutId) {
        return new WorkoutShareResponse(
                posting.sharedWorkout(caller.userId(), workoutId).map(Post::getId).orElse(null));
    }

    @PutMapping("/workouts/{workoutId}")
    @Operation(
            operationId = "shareWorkout",
            summary = "Share a finished session to the feed",
            description = "The post says how long the session was, how much was done and which exercises. "
                    + "Sharing it again changes nothing. `workout_not_found` for a session that is not the "
                    + "player's or not finished, `workout_not_counted` for one a reviewer turned down, "
                    + "`post_removed` when a reviewer took the post off the feed.")
    WorkoutShareResponse share(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID workoutId) {
        return new WorkoutShareResponse(posting.shareWorkout(caller.userId(), workoutId).getId());
    }

    @PutMapping("/posts/{postId}/reaction")
    @Operation(
            operationId = "reactToPost",
            summary = "React to a post, or change the reaction",
            description = "A player has one reaction per post. The same one again changes nothing.")
    PostResponse react(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable UUID postId,
            @Valid @RequestBody ReactionRequest request) {
        return PostResponse.of(feed.react(caller.userId(), postId, request.kind()));
    }

    @DeleteMapping("/posts/{postId}/reaction")
    @Operation(
            operationId = "removeReaction",
            summary = "Take the reaction to a post back",
            description = "Fine when there was none.")
    PostResponse unreact(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID postId) {
        return PostResponse.of(feed.unreact(caller.userId(), postId));
    }

    @GetMapping("/posts/{postId}/comments")
    @Operation(
            operationId = "listComments",
            summary = "The comments under a post, a stretch at a time",
            description = "The latest 50, the oldest of them first, and with `before` the 50 before those. "
                    + "Comments of players on the other side of a block are left out, so a stretch can hold "
                    + "fewer. `comment_not_found` for a `before` that is not a comment of this post.")
    CommentPageResponse comments(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable UUID postId,
            @Parameter(description = "The `earlier` of the stretch after. Left out, the latest comments.")
                    @RequestParam(required = false)
                    UUID before) {
        return CommentPageResponse.of(feed.comments(caller.userId(), postId, before));
    }

    @PutMapping("/posts/{postId}/comments/{commentId}")
    @Operation(
            operationId = "writeComment",
            summary = "Write a comment under a post",
            description = "The phone names the comment (UUIDv7), so sending it again writes it once. A comment "
                    + "is not edited. `comment_mismatch` for an id that is taken, and `too_many_comments` "
                    + "after 30 in an hour.")
    CommentResponse comment(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable UUID postId,
            @PathVariable UUID commentId,
            @Valid @RequestBody CommentRequest request) {
        return CommentResponse.of(feed.comment(caller.userId(), postId, commentId, request.text()));
    }

    @DeleteMapping("/posts/{postId}/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "removeComment",
            summary = "Remove a comment",
            description = "Whoever wrote it can, and so can the owner of the post. `comment_not_found` for "
                    + "anybody else. Removing it twice changes nothing.")
    void removeComment(
            @AuthenticationPrincipal CurrentUser caller, @PathVariable UUID postId, @PathVariable UUID commentId) {
        feed.removeComment(caller.userId(), postId, commentId);
    }
}
