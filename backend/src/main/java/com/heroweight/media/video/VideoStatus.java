package com.heroweight.media.video;

import java.util.Set;

/** Where a video stands, from the first uploaded part to a reviewer's decision. */
public enum VideoStatus {
    /** The phone is uploading it, part by part. */
    UPLOADING,
    /** All of it is in the store. It waits to be checked. */
    UPLOADED,
    /** It is being checked right now. */
    CHECKING,
    /** It is a video the app can play, and short enough. It can be handed in for a review. */
    READY,
    /** The check refused it: not a video, or too long. */
    FAILED,
    /** A reviewer accepted what it shows. It is kept. */
    APPROVED,
    /** A reviewer turned it down. It is kept for a while and then deleted. */
    REJECTED;

    /** The states in which there is a checked file to play. */
    public static final Set<VideoStatus> PLAYABLE = Set.of(READY, APPROVED, REJECTED);
}
