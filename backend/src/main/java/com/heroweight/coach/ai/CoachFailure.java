package com.heroweight.coach.ai;

/** The AI gave no workout. */
public class CoachFailure extends RuntimeException {

    public enum Reason {
        /** It did not answer: too busy, too slow, or our account with it has a problem. Trying again can help. */
        NO_ANSWER,
        /** It would not or could not make a workout out of what was asked. */
        DECLINED
    }

    private final Reason reason;
    private final boolean needsLook;

    /** @param needsLook whether it stays broken until a person does something about it */
    public CoachFailure(Reason reason, boolean needsLook, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
        this.needsLook = needsLook;
    }

    public Reason reason() {
        return reason;
    }

    public boolean needsLook() {
        return needsLook;
    }
}
