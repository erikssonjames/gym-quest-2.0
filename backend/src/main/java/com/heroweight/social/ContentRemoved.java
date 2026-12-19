package com.heroweight.social;

import java.util.UUID;

/**
 * A reviewer took a post off the feed or removed a comment, because a report of it was upheld.
 * Published once per post or comment.
 *
 * @param subject a POST or a COMMENT
 * @param subjectId the post or the comment
 * @param userId whose it was
 * @param postId the post the comment was under, which is still there. Null for a post.
 * @param text what it said: the post's headline, or the comment
 */
public record ContentRemoved(ReportSubject subject, UUID subjectId, UUID userId, UUID postId, String text) {}
