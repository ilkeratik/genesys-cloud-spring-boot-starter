package com.ilkeratik.genesys.ratelimit;

import java.time.Instant;

public record RateLimitSnapshot(
        Integer count,
        Integer allowed,
        Long resetSeconds,
        Long retryAfterSeconds,
        String correlationId,
        Instant recordedAt
) {

    public int remaining() {
        if (count == null || allowed == null) {
            return -1;
        }
        return Math.max(0, allowed - count);
    }

    public double utilization() {
        if (count == null || allowed == null || allowed <= 0) {
            return 0.0;
        }
        return Math.min(1.0, (double) count / (double) allowed);
    }
}
