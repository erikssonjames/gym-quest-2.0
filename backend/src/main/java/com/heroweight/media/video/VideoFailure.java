package com.heroweight.media.video;

/** Why the check refused a video, with the sentence the player reads. */
public enum VideoFailure {
    NOT_A_VIDEO("This file is not a video the app can play."),
    TOO_LONG("This video is longer than a video can be."),
    /** The check itself kept failing. Nothing is known against the file. */
    CHECK_FAILED("We could not check this video. Try uploading it again.");

    private final String message;

    VideoFailure(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }
}
