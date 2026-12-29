package com.ilkeratik.genesys.sample.infrastructure.cache;

import com.github.benmanes.caffeine.cache.stats.CacheStats;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;

/**
 * Operational helper for inspecting and selectively evicting the application's Caffeine cache regions.
 */
public class CacheAdminService {

    private static final Logger log = LoggerFactory.getLogger(CacheAdminService.class);

    private final CacheManager cacheManager;

    public CacheAdminService(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    public void evictAll() {
        for (String name : cacheManager.getCacheNames()) {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        }
        log.info("Evicted all application Genesys caches ({})", cacheManager.getCacheNames());
    }

    public boolean evictCache(String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache == null) {
            return false;
        }
        cache.clear();
        log.info("Evicted application Genesys cache '{}'", cacheName);
        return true;
    }

    public List<CacheStatsSnapshot> snapshotStats() {
        List<CacheStatsSnapshot> results = new ArrayList<>();
        for (String name : cacheManager.getCacheNames()) {
            Cache cache = cacheManager.getCache(name);
            if (cache instanceof CaffeineCache caffeineCache) {
                com.github.benmanes.caffeine.cache.Cache<Object, Object> nativeCache = caffeineCache.getNativeCache();
                CacheStats stats = nativeCache.stats();
                results.add(new CacheStatsSnapshot(
                        name,
                        nativeCache.estimatedSize(),
                        stats.hitCount(),
                        stats.missCount(),
                        stats.evictionCount(),
                        stats.hitRate()
                ));
            }
        }
        return results;
    }
}
