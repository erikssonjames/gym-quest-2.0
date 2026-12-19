package com.heroweight.usertest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * A clock that can be set, and runs on from where it was set. The whole service reads the time from
 * one {@link Clock}, so with this one in its place a workout can be logged "three weeks ago": every
 * module sees it arrive right after its last set, the way it would have.
 */
final class MovableClock extends Clock {

    private volatile Duration ahead = Duration.ZERO;

    /** Sets the clock. It only moves forward, as time does for the players. */
    void moveTo(Instant moment) {
        Instant now = instant();
        if (moment.isAfter(now)) {
            ahead = Duration.between(Instant.now(), moment);
        }
    }

    /** Sets the clock back to where a story begins. */
    void startAt(Instant moment) {
        ahead = Duration.between(Instant.now(), moment);
    }

    @Override
    public Instant instant() {
        return Instant.now().plus(ahead);
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        MovableClock moved = this;
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return zone;
            }

            @Override
            public Clock withZone(ZoneId other) {
                return moved.withZone(other);
            }

            @Override
            public Instant instant() {
                return moved.instant();
            }
        };
    }
}
