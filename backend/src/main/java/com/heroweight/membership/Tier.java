package com.heroweight.membership;

/**
 * How much of HeroWeight Plus somebody has, from the smallest up. Each has everything of the one before it. What that is
 * belongs to the modules that have the things ({@code docs/decisions/0049}).
 */
public enum Tier {
    LITE,
    PLUS,
    MAX
}
