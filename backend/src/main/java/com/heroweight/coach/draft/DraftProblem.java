package com.heroweight.coach.draft;

/** Why a draft failed, as far as the player can do something about it. */
public enum DraftProblem {
    /** The AI did not answer. The same request can work in a moment. */
    NO_ANSWER,
    /** The AI made nothing of the request. It has to be said in another way. */
    DECLINED
}
