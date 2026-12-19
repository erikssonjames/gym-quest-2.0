package com.heroweight.moderation;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Something needs a person to decide it. The module that publishes this describes the thing in
 * sentences, because the review queue knows nothing else about it. {@link ReviewDecided} follows
 * when a reviewer has decided. Asking twice for the same subject opens one review.
 *
 * @param subjectId the thing to be decided about; what it is depends on {@code kind}
 * @param userId the player it is about
 * @param occurredAt when the thing happened, or null if it has no one moment
 * @param summary what it is, in one sentence
 * @param notes what is known about it, a sentence each
 * @param videoId the video that goes with it, or null
 */
public record ReviewRequested(
        ReviewKind kind,
        UUID subjectId,
        UUID userId,
        Instant occurredAt,
        String summary,
        List<String> notes,
        UUID videoId) {

    public ReviewRequested {
        notes = List.copyOf(notes);
    }
}
