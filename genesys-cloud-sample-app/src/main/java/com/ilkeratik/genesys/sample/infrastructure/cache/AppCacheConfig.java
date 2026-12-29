package com.ilkeratik.genesys.sample.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Caffeine;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.cache.CaffeineCacheMetrics;
import java.time.Duration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableCaching
@EnableConfigurationProperties(AppCacheProperties.class)
public class AppCacheConfig {

    @Bean(name = AppCacheNames.CACHE_MANAGER)
    public CacheManager appGenesysCacheManager(
            AppCacheProperties cache,
            ObjectProvider<MeterRegistry> meterRegistryProvider
    ) {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setAllowNullValues(false);
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();

        registerCache(manager, AppCacheNames.ORGANIZATION, cache.organizationTtl(), cache.organizationMaxSize(), registry);
        registerCache(manager, AppCacheNames.DIVISIONS, cache.divisionsTtl(), cache.divisionsMaxSize(), registry);
        registerCache(manager, AppCacheNames.ROUTING_METADATA, cache.routingMetadataTtl(), cache.routingMetadataMaxSize(), registry);
        registerCache(manager, AppCacheNames.QUEUES, cache.queuesTtl(), cache.queuesMaxSize(), registry);
        registerCache(manager, AppCacheNames.QUEUE_MEMBERS, cache.queueMembersTtl(), cache.queueMembersMaxSize(), registry);
        registerCache(manager, AppCacheNames.USERS, cache.usersTtl(), cache.usersMaxSize(), registry);
        registerCache(manager, AppCacheNames.USER_PRESENCE, cache.presenceTtl(), cache.presenceMaxSize(), registry);
        registerCache(manager, AppCacheNames.LIVE_METRICS, cache.liveMetricsTtl(), cache.liveMetricsMaxSize(), registry);
        registerCache(manager, AppCacheNames.DATATABLES, cache.datatablesTtl(), cache.datatablesMaxSize(), registry);

        return manager;
    }

    @Bean
    public CacheAdminService cacheAdminService(CacheManager appGenesysCacheManager) {
        return new CacheAdminService(appGenesysCacheManager);
    }

    private void registerCache(
            CaffeineCacheManager manager,
            String name,
            Duration ttl,
            int maxSize,
            MeterRegistry registry
    ) {
        com.github.benmanes.caffeine.cache.Cache<Object, Object> nativeCache = Caffeine.newBuilder()
                .expireAfterWrite(ttl)
                .maximumSize(maxSize)
                .recordStats()
                .build();
        manager.registerCustomCache(name, nativeCache);
        if (registry != null) {
            CaffeineCacheMetrics.monitor(registry, nativeCache, name);
        }
    }
}
