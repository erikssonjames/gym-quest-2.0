package com.heroweight.identity;

import java.time.Instant;
import java.util.UUID;

/**
 * The user asked for their account to be deleted. They are signed out everywhere and should be
 * hidden from other people from now on; their data is erased when {@link AccountPurged} follows.
 */
public record AccountDeletionRequested(UUID userId, Instant purgeAfter) {}
