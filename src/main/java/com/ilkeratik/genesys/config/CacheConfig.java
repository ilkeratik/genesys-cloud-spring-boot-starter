package com.ilkeratik.genesys.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CacheConfig {

    public static final String USERS_CACHE = "genesys-users";
    public static final String QUEUES_CACHE = "genesys-queues";
    public static final String DIVISIONS_CACHE = "genesys-divisions";
    public static final String USER_PRESENCE_CACHE = "genesys-user-presence";

    @Bean
    public CacheManager cacheManager(GenesysProperties properties) {
        GenesysProperties.Cache cache = properties.cache();
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setAllowNullValues(false);

        registerCache(manager, USERS_CACHE, cache.usersTtl(), cache.usersMaxSize());
        registerCache(manager, QUEUES_CACHE, cache.queuesTtl(), cache.queuesMaxSize());
        registerCache(manager, DIVISIONS_CACHE, cache.divisionsTtl(), cache.divisionsMaxSize());
        registerCache(manager, USER_PRESENCE_CACHE, cache.presenceTtl(), cache.presenceMaxSize());

        return manager;
    }

    private void registerCache(CaffeineCacheManager manager, String name, Duration ttl, int maxSize) {
        manager.registerCustomCache(
                name,
                Caffeine.newBuilder()
                        .expireAfterWrite(ttl)
                        .maximumSize(maxSize)
                        .recordStats()
                        .build()
        );
    }
}
