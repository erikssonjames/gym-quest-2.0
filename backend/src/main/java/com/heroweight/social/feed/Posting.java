package com.heroweight.social.feed;

import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import com.heroweight.platform.Ids;
import com.heroweight.progression.LevelReached;
import com.heroweight.quests.RewardEarned;
import com.heroweight.quests.RewardKind;
import com.heroweight.records.LeaderboardEntered;
import com.heroweight.records.RecordsBroken;
import com.heroweight.social.config.SocialProperties;
import com.heroweight.social.graph.Graph;
import com.heroweight.training.FinishedWorkouts;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * How posts get onto the feed, and how the things they rest on leave it.
 *
 * <p>Milestones post themselves: a rank or a round level, a reward that is earned once, personal
 * records, a place on a leaderboard. Each follows an event of the module that owns the thing, and
 * an event heard twice posts once, because there is one post per kind and subject. A player can
 * switch that off, and then nothing is posted for them. A workout is the exception: it is only
 * posted when its player shares it, and the switch does not touch it.
 *
 * <p>When a thing stops holding, nothing is done to its posts. The thing is written down as
 * {@link Withheld}, and the feed leaves out what rests on it when it is read.
 */
@Service
public class Posting {

    private static final Logger log = LoggerFactory.getLogger(Posting.class);

    private final PostRepository posts;
    private final WithheldRepository withheld;
    private final FinishedWorkouts workouts;
    private final Graph graph;
    private final SocialProperties properties;
    private final IdLocks locks;
    private final Clock clock;

    Posting(
            PostRepository posts,
            WithheldRepository withheld,
            FinishedWorkouts workouts,
            Graph graph,
            SocialProperties properties,
            IdLocks locks,
            Clock clock) {
        this.posts = posts;
        this.withheld = withheld;
        this.workouts = workouts;
        this.graph = graph;
        this.properties = properties;
        this.locks = locks;
        this.clock = clock;
    }

    /**
     * Shares a finished workout of the player's. Sharing it again changes nothing, and brings back
     * a post the player took off the feed before.
     */
    @Transactional
    public Post shareWorkout(UUID userId, UUID workoutId) {
        locks.lock(workoutId);
        FinishedWorkouts.Outline workout = workouts.find(userId, workoutId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "workout_not_found", "There is no such finished session."));
        if (withheld.existsById(workoutId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "workout_not_counted", "That session does not count, so it cannot be shared.");
        }
        Optional<Post> known = posts.findByKindAndSubjectId(PostKind.WORKOUT, workoutId);
        if (known.isPresent()) {
            if (!known.get().restore()) {
                throw new ApiException(
                        HttpStatus.CONFLICT, "post_removed", "A reviewer took this post off the feed.");
            }
            return known.get();
        }
        Post post = posts.save(new Post(
                Ids.newId(),
                userId,
                PostKind.WORKOUT,
                workoutId,
                workoutId,
                workout.finishedAt(),
                workout.name() == null || workout.name().isBlank() ? "Finished a session" : "Finished " + workout.name(),
                new Post.Details(describe(workout), null, null, null, null, inNumbers(workout)),
                clock.instant()));
        log.atInfo().addKeyValue("postId", post.getId()).addKeyValue("workoutId", workoutId).log("workout shared");
        return post;
    }

    /** The post a workout was shared as, if it was and the post is still on the feed. */
    @Transactional(readOnly = true)
    public Optional<Post> sharedWorkout(UUID userId, UUID workoutId) {
        return posts.findByKindAndSubjectId(PostKind.WORKOUT, workoutId)
                .filter(post -> post.getUserId().equals(userId))
                .filter(post -> !post.isRemoved());
    }

    /** A level-up posts when it took the player into a rank, or across a round level. */
    @Transactional
    public void levelReached(LevelReached event) {
        int every = properties.levelPostEvery();
        boolean round = event.level() / every > event.from() / every;
        if (!event.rankReached() && !round) {
            return;
        }
        // A level has no id of its own. One made of the player and the level is the same every time.
        UUID subject = UUID.nameUUIDFromBytes(
                "level:%s:%d".formatted(event.userId(), event.level()).getBytes(StandardCharsets.UTF_8));
        String headline = event.rankReached()
                ? "Reached the rank %s at level %d".formatted(event.rankName(), event.level())
                : "Reached level %d".formatted(event.level());
        post(
                event.userId(),
                PostKind.LEVEL,
                subject,
                null,
                clock.instant(),
                headline,
                new Post.Details(List.of(), event.level(), event.rankId(), null, null, null));
    }

    /** A reward that is earned once posts. A quest of a day or a week comes round again, and does not. */
    @Transactional
    public void rewardEarned(RewardEarned event) {
        if (!event.once()) {
            return;
        }
        String headline = event.kind() == RewardKind.BADGE
                ? "Earned the badge " + event.name()
                : "Completed the quest " + event.name();
        post(
                event.userId(),
                PostKind.REWARD,
                event.rewardId(),
                null,
                event.occurredAt(),
                headline,
                new Post.Details(List.of(), null, null, event.xp(), null, null));
    }

    /** A workout that set personal records posts them, one line each. */
    @Transactional
    public void recordsBroken(RecordsBroken event) {
        post(
                event.userId(),
                PostKind.RECORD,
                event.workoutId(),
                event.workoutId(),
                event.occurredAt(),
                event.records().size() == 1
                        ? "Set a personal record"
                        : "Set %d personal records".formatted(event.records().size()),
                Post.Details.lines(event.records()));
    }

    /** A set a reviewer accepted onto a leaderboard posts, with the board to look it up on. */
    @Transactional
    public void leaderboardEntered(LeaderboardEntered event) {
        post(
                event.userId(),
                PostKind.LEADERBOARD,
                event.submissionId(),
                event.workoutId(),
                event.achievedAt(),
                "On the %s leaderboard with %s".formatted(event.exerciseName(), event.amount()),
                new Post.Details(List.of(), null, null, null, event.boardId(), null));
    }

    /**
     * A thing stopped holding. Posts that rest on it are not shown from now on. What was withheld
     * for good stays so, whatever is heard afterwards.
     */
    @Transactional
    public void withhold(UUID subjectId, UUID userId, Withheld.Reason reason) {
        locks.lock(subjectId);
        withheld.findById(subjectId)
                .ifPresentOrElse(
                        known -> {
                            if (known.getReason() == Withheld.Reason.REVOKED) {
                                known.becomes(reason);
                            }
                        },
                        () -> withheld.save(new Withheld(subjectId, userId, reason, clock.instant())));
    }

    /** A sanction was lifted, and the workout counts again. Its posts are shown again, unless it is gone for good. */
    @Transactional
    public void release(UUID workoutId) {
        locks.lock(workoutId);
        withheld.findById(workoutId)
                .filter(known -> known.getReason() == Withheld.Reason.REVOKED)
                .ifPresent(withheld::delete);
    }

    private void post(
            UUID userId,
            PostKind kind,
            UUID subjectId,
            UUID workoutId,
            Instant occurredAt,
            String headline,
            Post.Details details) {
        if (!graph.postsMilestones(userId)) {
            // The player switched these off. What is reached meanwhile is not posted later either.
            return;
        }
        locks.lock(subjectId);
        if (posts.findByKindAndSubjectId(kind, subjectId).isPresent()) {
            return;
        }
        Post post = posts.save(
                new Post(Ids.newId(), userId, kind, subjectId, workoutId, occurredAt, headline, details, clock.instant()));
        log.atInfo().addKeyValue("postId", post.getId()).addKeyValue("postKind", kind).log("posted to the feed");
    }

    /** A workout in a few lines: how long and how much, then its exercises. */
    private List<String> describe(FinishedWorkouts.Outline workout) {
        List<String> lines = new ArrayList<>();
        StringBuilder totals = new StringBuilder("%d min, %s".formatted(minutesOf(workout), counted(workout.sets(), "set")));
        if (workout.volumeKg().signum() > 0) {
            totals.append(String.format(Locale.ENGLISH, ", %,d kg lifted", workout.volumeKg().longValue()));
        }
        lines.add(totals.toString());
        int listed = Math.min(workout.exercises().size(), properties.workoutExercisesListed());
        for (FinishedWorkouts.Exercise exercise : workout.exercises().subList(0, listed)) {
            lines.add("%s, %s".formatted(exercise.name(), counted(exercise.sets(), "set")));
        }
        if (listed < workout.exercises().size()) {
            lines.add("and %s".formatted(counted(workout.exercises().size() - listed, "more exercise")));
        }
        return lines;
    }

    /** The same for the app to lay out, with the same exercises named. */
    private Post.SharedWorkout inNumbers(FinishedWorkouts.Outline workout) {
        List<Post.SharedExercise> named = workout.exercises().stream()
                .limit(properties.workoutExercisesListed())
                .map(exercise -> new Post.SharedExercise(exercise.name(), exercise.sets()))
                .toList();
        return new Post.SharedWorkout(
                minutesOf(workout),
                workout.sets(),
                workout.volumeKg().signum() > 0 ? workout.volumeKg().longValue() : null,
                named,
                workout.exercises().size() - named.size());
    }

    private static int minutesOf(FinishedWorkouts.Outline workout) {
        return (int) Math.max(1, Duration.between(workout.startedAt(), workout.finishedAt()).toMinutes());
    }

    private static String counted(int count, String unit) {
        return count == 1 ? "1 " + unit : "%d %ss".formatted(count, unit);
    }

    /** Removes every post of a user and what is withheld of theirs, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        posts.deleteByUserId(userId);
        withheld.deleteByUserId(userId);
    }
}
