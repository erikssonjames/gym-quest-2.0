package com.heroweight.identity;

import java.util.UUID;

/**
 * Who may put on an avatar that is for supporters. This module keeps the avatar and does not know who
 * supports HeroWeight; the module that does answers this, so that it goes on depending on this one
 * and not the other way around ({@code docs/decisions/0050}).
 */
public interface SupporterAvatars {

    /** How the name of every avatar begins that is for supporters. The app names its drawings so. */
    String PREFIX = "supporter-";

    /** Refuses a player who may not put one on, with {@code membership_required}. */
    void require(UUID userId);
}
