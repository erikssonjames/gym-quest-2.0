package com.heroweight.social;

import java.util.UUID;

/**
 * A player commented on somebody else's post. Published once per comment.
 *
 * @param authorId whose post it is
 * @param text what the comment says
 */
public record PostCommented(UUID postId, UUID commentId, UUID authorId, UUID commenterId, String text) {}
