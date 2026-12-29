package com.ilkeratik.genesys.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import com.ilkeratik.genesys.auth.CachedToken;
import com.ilkeratik.genesys.auth.GenesysTokenStore;
import com.ilkeratik.genesys.auth.InMemoryGenesysTokenStore;
import com.ilkeratik.genesys.cache.GenesysCacheAdminService;
import com.ilkeratik.genesys.cache.GenesysCacheNames;
import com.ilkeratik.genesys.error.GenesysProblemDetailAdvice;
import com.ilkeratik.genesys.health.GenesysHealthIndicator;
import com.ilkeratik.genesys.logging.CorrelationAndAuditFilter;
import com.ilkeratik.genesys.service.GenesysAnalyticsService;
import com.ilkeratik.genesys.service.GenesysArchitectService;
import com.ilkeratik.genesys.service.GenesysConversationsService;
import com.ilkeratik.genesys.service.GenesysExternalContactsService;
import com.ilkeratik.genesys.service.GenesysOrganizationService;
import com.ilkeratik.genesys.service.GenesysResilientExecutor;
import com.ilkeratik.genesys.service.GenesysRoutingService;
import com.ilkeratik.genesys.service.GenesysUsersService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.cache.CacheAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

class GenesysCloudAutoConfigurationTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    JacksonAutoConfiguration.class,
                    CacheAutoConfiguration.class,
                    FeignAutoConfiguration.class,
                    io.github.resilience4j.springboot3.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration.class,
                    io.github.resilience4j.springboot3.retry.autoconfigure.RetryAutoConfiguration.class,
                    io.github.resilience4j.springboot3.ratelimiter.autoconfigure.RateLimiterAutoConfiguration.class,
                    io.github.resilience4j.springboot3.bulkhead.autoconfigure.BulkheadAutoConfiguration.class,
                    GenesysCloudAutoConfiguration.class,
                    GenesysResilienceAutoConfiguration.class,
                    GenesysCacheAutoConfiguration.class,
                    GenesysActuatorAutoConfiguration.class,
                    GenesysWebAutoConfiguration.class
            ))
            .withPropertyValues(
                    "genesys.oauth.client-id=test-id",
                    "genesys.oauth.client-secret=test-secret"
            );

    @Test
    void registersAllStarterBeansByDefault() {
        contextRunner.run(ctx -> {
            assertThat(ctx).hasSingleBean(GenesysTokenStore.class);
            assertThat(ctx.getBean(GenesysTokenStore.class)).isInstanceOf(InMemoryGenesysTokenStore.class);
            assertThat(ctx).hasSingleBean(GenesysResilientExecutor.class);
            assertThat(ctx).hasSingleBean(GenesysUsersService.class);
            assertThat(ctx).hasSingleBean(GenesysRoutingService.class);
            assertThat(ctx).hasSingleBean(GenesysOrganizationService.class);
            assertThat(ctx).hasSingleBean(GenesysAnalyticsService.class);
            assertThat(ctx).hasSingleBean(GenesysConversationsService.class);
            assertThat(ctx).hasSingleBean(GenesysArchitectService.class);
            assertThat(ctx).hasSingleBean(GenesysExternalContactsService.class);
            assertThat(ctx).hasSingleBean(GenesysCacheAdminService.class);
            assertThat(ctx).hasBean(GenesysCacheNames.CACHE_MANAGER);
            assertThat(ctx).hasSingleBean(GenesysHealthIndicator.class);
            assertThat(ctx).hasSingleBean(CorrelationAndAuditFilter.class);
            assertThat(ctx).hasSingleBean(GenesysProblemDetailAdvice.class);
        });
    }

    @Test
    void backsOffCompletelyWhenDisabled() {
        contextRunner.withPropertyValues("genesys.enabled=false")
                .run(ctx -> {
                    assertThat(ctx).doesNotHaveBean(GenesysUsersService.class);
                    assertThat(ctx).doesNotHaveBean(GenesysRoutingService.class);
                    assertThat(ctx).doesNotHaveBean(GenesysExternalContactsService.class);
                    assertThat(ctx).doesNotHaveBean(GenesysResilientExecutor.class);
                    assertThat(ctx).doesNotHaveBean(GenesysCacheNames.CACHE_MANAGER);
                    assertThat(ctx).doesNotHaveBean(GenesysHealthIndicator.class);
                    assertThat(ctx).doesNotHaveBean(CorrelationAndAuditFilter.class);
                });
    }

    @Test
    void customTokenStoreOverridesDefaultInMemoryStore() {
        contextRunner.withUserConfiguration(CustomTokenStoreConfig.class)
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(GenesysTokenStore.class);
                    assertThat(ctx.getBean(GenesysTokenStore.class)).isInstanceOf(NoOpTokenStore.class);
                });
    }

    @Test
    void isolatedGenesysCacheManagerDoesNotCollideWithHostAppCacheManager() {
        contextRunner.withUserConfiguration(HostCacheManagerConfig.class)
                .run(ctx -> {
                    // Both beans exist in the registry, yet autowiring resolves ONLY hostCacheManager
                    // because genesysCacheManager has autowireCandidate = false.
                    assertThat(ctx.getBeansOfType(CacheManager.class))
                            .containsKeys("hostCacheManager", GenesysCacheNames.CACHE_MANAGER);
                    assertThat(ctx.getBean(CacheManager.class)).isInstanceOf(ConcurrentMapCacheManager.class);
                    assertThat(ctx.getBean(HostCacheConsumer.class).cacheManager())
                            .isInstanceOf(ConcurrentMapCacheManager.class);
                    assertThat(ctx.getBean(GenesysCacheAdminService.class).snapshotStats())
                            .hasSize(GenesysCacheNames.ALL.size());
                });
    }

    @Test
    void problemDetailsAdviceCanBeDisabledIndependently() {
        contextRunner.withPropertyValues("genesys.web.problem-details-enabled=false")
                .run(ctx -> {
                    assertThat(ctx).doesNotHaveBean(GenesysProblemDetailAdvice.class);
                    assertThat(ctx).hasSingleBean(CorrelationAndAuditFilter.class);
                });
    }

    @Configuration
    static class CustomTokenStoreConfig {
        @Bean
        GenesysTokenStore customTokenStore() {
            return new NoOpTokenStore();
        }
    }

    static class NoOpTokenStore implements GenesysTokenStore {
        @Override
        public Optional<CachedToken> get() { return Optional.empty(); }
        @Override
        public void save(CachedToken token) {}
        @Override
        public void clear() {}
        @Override
        public boolean clearIfMatches(String staleToken) { return false; }
    }

    @Configuration
    static class HostCacheManagerConfig {
        @Bean
        CacheManager hostCacheManager() {
            return new ConcurrentMapCacheManager("host-orders");
        }

        @Bean
        HostCacheConsumer hostCacheConsumer(CacheManager cacheManager) {
            return new HostCacheConsumer(cacheManager);
        }
    }

    record HostCacheConsumer(CacheManager cacheManager) {}
}
