package com.heroweight.records;

import java.time.Instant;
import java.util.UUID;

/**
 * A reviewer accepted a video, and its set is on a leaderboard. Published once per submission.
 * The place stands for as long as the workout counts; {@code WorkoutDeleted} and
 * {@code WorkoutRevoked} say when it no longer does.
 *
 * @param submissionId the video that was handed in; anybody who sees the board can watch it
 * @param workoutId the workout the set is from
 * @param amount what the board ranks the set by, in words: {@code 140 kg}, {@code 32 reps}
 * @param achievedAt when the workout counted as done
 */
public record LeaderboardEntered(
        UUID submissionId,
        UUID userId,
        UUID workoutId,
        String boardId,
        String exerciseName,
        String amount,
        Instant achievedAt) {}
