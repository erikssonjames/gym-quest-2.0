package com.heroweight.moderation;

/** What a sanction does. They are the steps above an XP hold, each heavier than the one before. */
public enum SanctionKind {
    /** The XP one workout paid is taken back. */
    XP_REVERSAL,
    /** The player is left out of everything that compares players with each other. */
    LEADERBOARD_EXCLUSION,
    /** The account can do nothing but read its sanctions and appeal against them. */
    BAN
}
