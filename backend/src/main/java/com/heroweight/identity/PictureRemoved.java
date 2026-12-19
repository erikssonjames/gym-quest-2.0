package com.heroweight.identity;

import java.util.UUID;

/** A reviewer took a player's profile picture down. Not published when the player does it. */
public record PictureRemoved(UUID userId, UUID pictureId) {}
