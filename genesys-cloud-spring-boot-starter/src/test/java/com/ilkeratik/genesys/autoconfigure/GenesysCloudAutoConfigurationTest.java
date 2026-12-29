package com.ilkeratik.genesys.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import com.ilkeratik.genesys.auth.CachedToken;
import com.ilkeratik.genesys.auth.GenesysTokenStore;
import com.ilkeratik.genesys.auth.InMemoryGenesysTokenStore;
import com.ilkeratik.genesys.health.GenesysHealthIndicator;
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
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

class GenesysCloudAutoConfigurationTest {

    // Uses non-web ApplicationContextRunner to prove the starter works in workers/batch apps with zero Tomcat or cache beans.
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    JacksonAutoConfiguration.class,
                    HttpMessageConvertersAutoConfiguration.class,
                    FeignAutoConfiguration.class,
                    io.github.resilience4j.springboot3.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration.class,
                    io.github.resilience4j.springboot3.retry.autoconfigure.RetryAutoConfiguration.class,
                    io.github.resilience4j.springboot3.ratelimiter.autoconfigure.RateLimiterAutoConfiguration.class,
                    io.github.resilience4j.springboot3.bulkhead.autoconfigure.BulkheadAutoConfiguration.class,
                    GenesysCloudAutoConfiguration.class,
                    GenesysResilienceAutoConfiguration.class,
                    GenesysActuatorAutoConfiguration.class
            ))
            .withPropertyValues(
                    "genesys.oauth.client-id=test-id",
                    "genesys.oauth.client-secret=test-secret"
            );

    @Test
    void registersPureAclStarterBeansWithoutWebOrCache() {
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
            assertThat(ctx).hasSingleBean(GenesysHealthIndicator.class);
            // Starter must NOT register any CacheManager bean — business caching belongs to the consuming app.
            assertThat(ctx.getBeanNamesForType(org.springframework.cache.CacheManager.class)).isEmpty();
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
                    assertThat(ctx).doesNotHaveBean(GenesysHealthIndicator.class);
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
}
