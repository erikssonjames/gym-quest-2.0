package com.heroweight.identity;

import java.util.UUID;

/** The account is gone for good. Every module erases or anonymises what it holds for this user. */
public record AccountPurged(UUID userId) {}
