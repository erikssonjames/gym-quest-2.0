package com.heroweight.training;

/**
 * What an exercise trains, as the game counts it. Every exercise in the catalog belongs to one
 * skill, and the XP of its sets is earned in that skill.
 */
public enum Skill {
    /** Pressing away from the body: chest, shoulders, triceps. */
    PUSH,
    /** Pulling towards the body: back, biceps, grip. */
    PULL,
    LEGS,
    CORE
}
