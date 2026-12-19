package com.heroweight.quests.play;

import com.heroweight.training.Skill;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * One workout that counts towards quests, as far as counting needs to know it.
 *
 * @param day the player's own day it belongs to
 * @param parts its sets, added up per exercise
 */
public record Done(LocalDate day, List<Part> parts) {

    public Done {
        parts = List.copyOf(parts);
    }

    /**
     * The sets of one exercise in one workout, added up.
     *
     * @param reps over all its sets; 0 for a hold
     * @param seconds held over all its sets; 0 for an exercise counted in reps
     */
    public record Part(UUID exerciseId, Skill skill, int sets, int reps, int seconds) {}
}
