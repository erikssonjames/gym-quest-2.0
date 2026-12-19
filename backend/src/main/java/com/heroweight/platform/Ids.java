package com.heroweight.platform;

import java.security.SecureRandom;
import java.util.UUID;

/** Ids for rows the backend creates. The same UUIDv7 format the phone uses, so ids sort by creation time. */
public final class Ids {

    private static final SecureRandom RANDOM = new SecureRandom();

    private Ids() {}

    public static UUID newId() {
        byte[] random = new byte[10];
        RANDOM.nextBytes(random);

        // 48 bits of time, 4 bits of version, then 74 random bits around the 2-bit variant.
        long mostSignificant = (System.currentTimeMillis() << 16)
                | 0x7000L
                | ((random[0] & 0x0FL) << 8)
                | (random[1] & 0xFFL);
        long leastSignificant = 0;
        for (int i = 2; i < random.length; i++) {
            leastSignificant = (leastSignificant << 8) | (random[i] & 0xFFL);
        }
        leastSignificant = (leastSignificant & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return new UUID(mostSignificant, leastSignificant);
    }
}
