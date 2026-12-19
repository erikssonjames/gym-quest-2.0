package com.heroweight.social.report;

/** Why a player reports something. */
public enum ReportReason {
    SPAM("spam"),
    HARASSMENT("harassment"),
    CHEATING("cheating"),
    INAPPROPRIATE("inappropriate"),
    OTHER("something else");

    private final String words;

    ReportReason(String words) {
        this.words = words;
    }

    /** The reason as it reads in a sentence. */
    public String inWords() {
        return words;
    }
}
