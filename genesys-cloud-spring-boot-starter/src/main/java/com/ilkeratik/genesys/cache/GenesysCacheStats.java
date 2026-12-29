package com.ilkeratik.genesys.cache;

public record GenesysCacheStats(
        String name,
        long estimatedSize,
        long hitCount,
        long missCount,
        long evictionCount,
        double hitRate
) {}
