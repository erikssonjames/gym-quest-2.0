package com.heroweight.integrity;

import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Skill;
import java.util.UUID;

/**
 * One set of an assessed workout, as progression gets to see it: what was done, and how it compares
 * with what the player has done before. The weight itself is left out on purpose. XP follows the
 * effort a set took its player, not the number that was typed in.
 *
 * @param relativeLoad the weight of the set next to the player's own baseline for the exercise, both
 *     as the weight for a single rep: 1.0 is their best of the last weeks, 0.5 half of it. Null when
 *     there is no baseline to compare with: an exercise without a weight, or one the player has
 *     hardly done yet.
 */
public record AssessedSet(
        UUID exerciseId, ExerciseKind kind, Skill skill, Integer reps, Integer durationSeconds, Double relativeLoad) {}
