package com.heroweight.platform;

/**
 * Which privacy policy and which terms are in force. The documents themselves are the pages under
 * {@code src/main/resources/legal}, served at {@code /legal/privacy} and {@code /legal/terms}; a
 * version is the day its document last changed in a way a player should know about.
 *
 * <p>The terms are agreed to: an account keeps the version it accepted, and the app asks again
 * when that is no longer {@link #TERMS_VERSION}. So changing this value asks every player. The
 * policy is not agreed to, it is information, and its version is only printed on it.
 */
public final class LegalDocuments {

    private LegalDocuments() {}

    public static final String TERMS_VERSION = "2026-12-01";

    public static final String PRIVACY_VERSION = "2026-12-19";
}
