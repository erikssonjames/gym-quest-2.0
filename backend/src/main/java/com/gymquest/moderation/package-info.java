/**
 * The review queue, sanctions and appeals. Other modules ask for a review with
 * {@link com.gymquest.moderation.ReviewRequested} and hear what was decided with
 * {@link com.gymquest.moderation.ReviewDecided}; this module knows nothing about the thing they
 * have reviewed beyond the sentences they describe it with.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Moderation")
package com.gymquest.moderation;
