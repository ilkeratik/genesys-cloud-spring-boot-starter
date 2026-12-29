package com.ilkeratik.genesys.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ilkeratik.genesys.auth.GenesysAuthRequestInterceptor;
import com.ilkeratik.genesys.auth.GenesysTokenService;
import com.ilkeratik.genesys.config.GenesysProperties;
import com.ilkeratik.genesys.error.GenesysErrorDecoder;
import com.ilkeratik.genesys.logging.SanitizingFeignLogger;
import com.ilkeratik.genesys.ratelimit.GenesysRateLimitResponseInterceptor;
import com.ilkeratik.genesys.ratelimit.GenesysRateLimitTracker;
import feign.Logger;
import feign.RequestInterceptor;
import feign.ResponseInterceptor;
import feign.Retryer;
import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;

/**
 * Isolated Feign client configuration shared by all Genesys Cloud Platform domain clients.
 * Intentionally NOT annotated with {@code @Configuration} to prevent global bean leakage.
 */
public class GenesysPlatformFeignConfig {

    @Bean
    public RequestInterceptor genesysAuthRequestInterceptor(GenesysTokenService tokenService) {
        return new GenesysAuthRequestInterceptor(tokenService);
    }

    @Bean
    public ResponseInterceptor genesysRateLimitResponseInterceptor(GenesysRateLimitTracker rateLimitTracker) {
        return new GenesysRateLimitResponseInterceptor(rateLimitTracker);
    }

    @Bean
    public ErrorDecoder genesysPlatformErrorDecoder(
            ObjectMapper objectMapper,
            GenesysRateLimitTracker rateLimitTracker
    ) {
        return new GenesysErrorDecoder(objectMapper, rateLimitTracker);
    }

    @Bean
    public Logger.Level genesysPlatformFeignLoggerLevel() {
        return Logger.Level.FULL;
    }

    @Bean
    public Logger genesysPlatformFeignLogger(GenesysProperties properties) {
        return new SanitizingFeignLogger(
                properties.logging().isLogBodies(),
                properties.logging().maxBodyLength()
        );
    }

    @Bean
    public Retryer genesysPlatformRetryer() {
        return Retryer.NEVER_RETRY;
    }
}
