/**
 * The review queue, sanctions and appeals. Other modules ask for a review with
 * {@link com.heroweight.moderation.ReviewRequested} and hear what was decided with
 * {@link com.heroweight.moderation.ReviewDecided}; this module knows nothing about the thing they
 * have reviewed beyond the sentences they describe it with.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Moderation")
package com.heroweight.moderation;
