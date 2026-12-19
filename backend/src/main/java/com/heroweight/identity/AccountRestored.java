package com.heroweight.identity;

import java.util.UUID;

/** The user signed in again before their account was erased, which cancels the deletion. */
public record AccountRestored(UUID userId) {}
