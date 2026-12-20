package com.heroweight.coach.draft;

import com.heroweight.coach.ai.Goal;
import com.heroweight.training.Equipment;
import java.util.List;
import java.util.UUID;

/**
 * What a player asked for.
 *
 * @param equipment what there is to train with, or empty for everything
 * @param wish their own words, or null
 * @param changes the earlier draft to change, or null
 */
public record DraftRequest(Goal goal, int minutes, List<Equipment> equipment, String wish, UUID changes) {}
