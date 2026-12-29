package com.ilkeratik.genesys.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ilkeratik.genesys.config.GenesysProperties;
import com.ilkeratik.genesys.error.GenesysErrorDecoder;
import com.ilkeratik.genesys.logging.SanitizingFeignLogger;
import com.ilkeratik.genesys.ratelimit.GenesysRateLimitTracker;
import feign.Logger;
import feign.Retryer;
import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;

/**
 * Intentionally NOT annotated with {@code @Configuration} so Spring component scan
 * does not leak these beans globally to other Feign clients.
 */
public class GenesysAuthFeignConfig {

    @Bean
    public Logger.Level genesysAuthFeignLoggerLevel() {
        return Logger.Level.FULL;
    }

    @Bean
    public Logger genesysAuthFeignLogger(GenesysProperties properties) {
        return new SanitizingFeignLogger(
                properties.logging().isLogBodies(),
                properties.logging().maxBodyLength()
        );
    }

    @Bean
    public ErrorDecoder genesysAuthErrorDecoder(ObjectMapper objectMapper, GenesysRateLimitTracker rateLimitTracker) {
        return new GenesysErrorDecoder(objectMapper, rateLimitTracker);
    }

    @Bean
    public Retryer genesysAuthRetryer() {
        return Retryer.NEVER_RETRY;
    }
}
