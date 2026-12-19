package com.heroweight.social;

import java.util.UUID;

/**
 * A player reacted to somebody else's post. Published when a reaction is made, not when it is
 * changed. Taking a reaction back and reacting again publishes it again, so a listener has to cope
 * with hearing of the same player and post twice.
 *
 * @param authorId whose post it is
 * @param headline what the post says, for a sentence about the reaction
 */
public record PostReacted(UUID postId, UUID authorId, UUID reactorId, ReactionKind kind, String headline) {}
