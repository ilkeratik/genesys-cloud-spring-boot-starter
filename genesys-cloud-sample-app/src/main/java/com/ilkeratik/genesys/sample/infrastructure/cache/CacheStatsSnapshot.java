package com.ilkeratik.genesys.sample.infrastructure.cache;

public record CacheStatsSnapshot(
        String name,
        long estimatedSize,
        long hitCount,
        long missCount,
        long evictionCount,
        double hitRate
) {}
