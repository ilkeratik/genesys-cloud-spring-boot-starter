package com.ilkeratik.genesys.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Utility for building validated UTC ISO-8601 analytics query intervals.
 */
public final class GenesysInterval {

    public static final int MAX_SYNC_DAYS = 31;

    private GenesysInterval() {
    }

    /**
     * Clamps a requested lookback window into Genesys Cloud's synchronous 1–31 day range.
     */
    public static int clampSyncDays(int days) {
        return Math.max(1, Math.min(days, MAX_SYNC_DAYS));
    }

    /**
     * Formats an ISO-8601 UTC interval ending at {@code Instant.now(clock)} spanning the clamped day count.
     */
    public static String lastDays(int days, Clock clock) {
        Objects.requireNonNull(clock, "clock must not be null");
        int clamped = clampSyncDays(days);
        Instant end = Instant.now(clock);
        Instant start = end.minus(clamped, ChronoUnit.DAYS);
        return between(start, end);
    }

    /**
     * Formats a validated UTC ISO-8601 interval truncated to whole seconds.
     */
    public static String between(Instant start, Instant end) {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        Instant s = start.truncatedTo(ChronoUnit.SECONDS);
        Instant e = end.truncatedTo(ChronoUnit.SECONDS);
        if (!s.isBefore(e)) {
            throw new IllegalArgumentException("start must be before end: " + s + " >= " + e);
        }
        return s + "/" + e;
    }
}
