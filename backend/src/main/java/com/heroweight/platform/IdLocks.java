package com.heroweight.platform;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Makes writes of the same phone-created id take turns. A phone that got no answer sends its write
 * again, and the two can arrive together; without this both would find no row and both would insert.
 */
@Component
public class IdLocks {

    private final JdbcTemplate jdbc;

    IdLocks(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Waits until no other transaction holds the lock for this id, then holds it until the current
     * transaction ends. Call it first in a {@code @Transactional} method, before reading the row.
     */
    public void lock(UUID id) {
        long key = id.getMostSignificantBits() ^ id.getLeastSignificantBits();
        jdbc.query("select pg_advisory_xact_lock(?)", row -> {}, key);
    }
}
