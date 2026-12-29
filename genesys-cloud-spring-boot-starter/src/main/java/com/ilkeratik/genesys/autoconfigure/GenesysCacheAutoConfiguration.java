package com.ilkeratik.genesys.autoconfigure;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.ilkeratik.genesys.cache.GenesysCacheAdminService;
import com.ilkeratik.genesys.cache.GenesysCacheNames;
import com.ilkeratik.genesys.config.GenesysProperties;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.cache.CaffeineCacheMetrics;
import java.time.Duration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.cache.CacheAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;

@AutoConfiguration(after = {CacheAutoConfiguration.class, GenesysCloudAutoConfiguration.class})
@ConditionalOnProperty(prefix = "genesys", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableCaching
public class GenesysCacheAutoConfiguration {

    /**
     * Isolated cache manager with {@code autowireCandidate = false} so it never collides with
     * or suppresses a host application's own {@link CacheManager} bean.
     */
    @Bean(name = GenesysCacheNames.CACHE_MANAGER, autowireCandidate = false)
    @ConditionalOnMissingBean(name = GenesysCacheNames.CACHE_MANAGER)
    public CacheManager genesysCacheManager(
            GenesysProperties properties,
            ObjectProvider<MeterRegistry> meterRegistryProvider
    ) {
        GenesysProperties.Cache cache = properties.cache();
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setAllowNullValues(false);
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();

        registerCache(manager, GenesysCacheNames.ORGANIZATION, cache.organizationTtl(), cache.organizationMaxSize(), registry);
        registerCache(manager, GenesysCacheNames.DIVISIONS, cache.divisionsTtl(), cache.divisionsMaxSize(), registry);
        registerCache(manager, GenesysCacheNames.ROUTING_METADATA, cache.routingMetadataTtl(), cache.routingMetadataMaxSize(), registry);
        registerCache(manager, GenesysCacheNames.QUEUES, cache.queuesTtl(), cache.queuesMaxSize(), registry);
        registerCache(manager, GenesysCacheNames.QUEUE_MEMBERS, cache.queueMembersTtl(), cache.queueMembersMaxSize(), registry);
        registerCache(manager, GenesysCacheNames.USERS, cache.usersTtl(), cache.usersMaxSize(), registry);
        registerCache(manager, GenesysCacheNames.USER_PRESENCE, cache.presenceTtl(), cache.presenceMaxSize(), registry);
        registerCache(manager, GenesysCacheNames.LIVE_METRICS, cache.liveMetricsTtl(), cache.liveMetricsMaxSize(), registry);
        registerCache(manager, GenesysCacheNames.DATATABLES, cache.datatablesTtl(), cache.datatablesMaxSize(), registry);
        registerCache(manager, GenesysCacheNames.CONTACTS, cache.contactsTtl(), cache.contactsMaxSize(), registry);

        return manager;
    }

    @Bean
    @ConditionalOnMissingBean
    public GenesysCacheAdminService genesysCacheAdminService(
            org.springframework.context.ApplicationContext applicationContext
    ) {
        CacheManager cacheManager = applicationContext.getBean(GenesysCacheNames.CACHE_MANAGER, CacheManager.class);
        return new GenesysCacheAdminService(cacheManager);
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
