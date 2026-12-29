package com.ilkeratik.genesys.config;

import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.springframework.cloud.openfeign.clientconfig.HttpClient5FeignConfiguration.HttpClientBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Customizes OpenFeign's auto-configured Apache HttpClient 5 pool.
 * Disables HC5's automatic retry strategy (which retries HTTP 429 and 503 by default)
 * so retries are owned exclusively by Resilience4j.
 */
@Configuration
public class FeignHttpClientConfig {

    @Bean
    public HttpClientBuilderCustomizer disableHc5AutomaticRetries() {
        return HttpClientBuilder::disableAutomaticRetries;
    }
}
