package com.ilkeratik.genesys.autoconfigure;

import com.ilkeratik.genesys.auth.GenesysAuthClient;
import com.ilkeratik.genesys.auth.GenesysTokenService;
import com.ilkeratik.genesys.auth.GenesysTokenStore;
import com.ilkeratik.genesys.auth.InMemoryGenesysTokenStore;
import com.ilkeratik.genesys.client.GenesysAnalyticsClient;
import com.ilkeratik.genesys.client.GenesysArchitectClient;
import com.ilkeratik.genesys.client.GenesysConversationsClient;
import com.ilkeratik.genesys.client.GenesysExternalContactsClient;
import com.ilkeratik.genesys.client.GenesysOrganizationClient;
import com.ilkeratik.genesys.client.GenesysRoutingClient;
import com.ilkeratik.genesys.client.GenesysUsersClient;
import com.ilkeratik.genesys.config.GenesysProperties;
import com.ilkeratik.genesys.ratelimit.GenesysRateLimitTracker;
import com.ilkeratik.genesys.service.GenesysAnalyticsService;
import com.ilkeratik.genesys.service.GenesysArchitectService;
import com.ilkeratik.genesys.service.GenesysConversationsService;
import com.ilkeratik.genesys.service.GenesysExternalContactsService;
import com.ilkeratik.genesys.service.GenesysOrganizationService;
import com.ilkeratik.genesys.service.GenesysResilientExecutor;
import com.ilkeratik.genesys.service.GenesysRoutingService;
import com.ilkeratik.genesys.service.GenesysUsersService;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.cloud.openfeign.clientconfig.HttpClient5FeignConfiguration.HttpClientBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@AutoConfiguration(after = {JacksonAutoConfiguration.class, FeignAutoConfiguration.class})
@ConditionalOnProperty(prefix = "genesys", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(GenesysProperties.class)
@EnableFeignClients(clients = {
        GenesysAuthClient.class,
        GenesysUsersClient.class,
        GenesysRoutingClient.class,
        GenesysOrganizationClient.class,
        GenesysAnalyticsClient.class,
        GenesysConversationsClient.class,
        GenesysArchitectClient.class,
        GenesysExternalContactsClient.class
})
public class GenesysCloudAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public Clock genesysSystemClock() {
        return Clock.systemUTC();
    }

    @Bean
    @ConditionalOnMissingBean
    public GenesysTokenStore genesysTokenStore() {
        return new InMemoryGenesysTokenStore();
    }

    @Bean
    @ConditionalOnMissingBean
    public GenesysTokenService genesysTokenService(
            GenesysAuthClient authClient,
            GenesysProperties properties,
            GenesysTokenStore tokenStore,
            Clock clock,
            ObjectProvider<MeterRegistry> meterRegistryProvider
    ) {
        return new GenesysTokenService(authClient, properties, tokenStore, clock, meterRegistryProvider.getIfAvailable());
    }

    @Bean
    @ConditionalOnMissingBean
    public GenesysRateLimitTracker genesysRateLimitTracker(
            GenesysProperties properties,
            Clock clock,
            ObjectProvider<MeterRegistry> meterRegistryProvider
    ) {
        return new GenesysRateLimitTracker(properties, clock, meterRegistryProvider.getIfAvailable());
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({HttpClientBuilder.class, HttpClientBuilderCustomizer.class})
    @ConditionalOnProperty(prefix = "genesys.feign", name = "disable-hc5-auto-retries", havingValue = "true", matchIfMissing = true)
    static class HttpClient5RetrySuppressionConfig {
        @Bean
        HttpClientBuilderCustomizer genesysDisableHc5AutomaticRetries() {
            return HttpClientBuilder::disableAutomaticRetries;
        }
    }

    @Bean
    @ConditionalOnMissingBean
    public GenesysUsersService genesysUsersService(
            GenesysUsersClient usersClient,
            GenesysResilientExecutor executor
    ) {
        return new GenesysUsersService(usersClient, executor);
    }

    @Bean
    @ConditionalOnMissingBean
    public GenesysRoutingService genesysRoutingService(
            GenesysRoutingClient routingClient,
            GenesysResilientExecutor executor,
            GenesysProperties properties
    ) {
        return new GenesysRoutingService(routingClient, executor, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public GenesysOrganizationService genesysOrganizationService(
            GenesysOrganizationClient organizationClient,
            GenesysResilientExecutor executor,
            GenesysProperties properties
    ) {
        return new GenesysOrganizationService(organizationClient, executor, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public GenesysAnalyticsService genesysAnalyticsService(
            GenesysAnalyticsClient analyticsClient,
            GenesysResilientExecutor executor
    ) {
        return new GenesysAnalyticsService(analyticsClient, executor);
    }

    @Bean
    @ConditionalOnMissingBean
    public GenesysConversationsService genesysConversationsService(
            GenesysConversationsClient conversationsClient,
            GenesysResilientExecutor executor
    ) {
        return new GenesysConversationsService(conversationsClient, executor);
    }

    @Bean
    @ConditionalOnMissingBean
    public GenesysArchitectService genesysArchitectService(
            GenesysArchitectClient architectClient,
            GenesysResilientExecutor executor
    ) {
        return new GenesysArchitectService(architectClient, executor);
    }

    @Bean
    @ConditionalOnMissingBean
    public GenesysExternalContactsService genesysExternalContactsService(
            GenesysExternalContactsClient contactsClient,
            GenesysResilientExecutor executor
    ) {
        return new GenesysExternalContactsService(contactsClient, executor);
    }
}
