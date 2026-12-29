package com.ilkeratik.genesys.cache;

import com.github.benmanes.caffeine.cache.stats.CacheStats;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;

/**
 * Operational helper for inspecting and selectively evicting the starter's isolated caches.
 */
public class GenesysCacheAdminService {

    private static final Logger log = LoggerFactory.getLogger(GenesysCacheAdminService.class);

    private final CacheManager cacheManager;

    public GenesysCacheAdminService(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    public void evictAll() {
        for (String name : cacheManager.getCacheNames()) {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        }
        log.info("Evicted all Genesys Cloud caches ({})", cacheManager.getCacheNames());
    }

    public boolean evictCache(String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache == null) {
            return false;
        }
        cache.clear();
        log.info("Evicted Genesys Cloud cache '{}'", cacheName);
        return true;
    }

    public boolean evictKey(String cacheName, Object key) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache == null) {
            return false;
        }
        cache.evict(key);
        log.debug("Evicted key '{}' from Genesys Cloud cache '{}'", key, cacheName);
        return true;
    }

    public List<GenesysCacheStats> snapshotStats() {
        List<GenesysCacheStats> results = new ArrayList<>();
        for (String name : cacheManager.getCacheNames()) {
            Cache cache = cacheManager.getCache(name);
            if (cache instanceof CaffeineCache caffeineCache) {
                com.github.benmanes.caffeine.cache.Cache<Object, Object> nativeCache = caffeineCache.getNativeCache();
                CacheStats stats = nativeCache.stats();
                results.add(new GenesysCacheStats(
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
