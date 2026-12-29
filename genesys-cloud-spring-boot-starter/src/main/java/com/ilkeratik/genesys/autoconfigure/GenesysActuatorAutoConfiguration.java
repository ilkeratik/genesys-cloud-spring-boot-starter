package com.ilkeratik.genesys.autoconfigure;

import com.ilkeratik.genesys.auth.GenesysTokenService;
import com.ilkeratik.genesys.config.GenesysProperties;
import com.ilkeratik.genesys.health.GenesysHealthIndicator;
import com.ilkeratik.genesys.ratelimit.GenesysRateLimitTracker;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

@AutoConfiguration(after = GenesysResilienceAutoConfiguration.class)
@ConditionalOnClass(HealthIndicator.class)
@ConditionalOnProperty(prefix = "genesys", name = "enabled", havingValue = "true", matchIfMissing = true)
public class GenesysActuatorAutoConfiguration {

    @Bean("genesys")
    @ConditionalOnMissingBean(name = "genesys")
    @ConditionalOnProperty(prefix = "genesys.health", name = "enabled", havingValue = "true", matchIfMissing = true)
    public GenesysHealthIndicator genesysHealthIndicator(
            GenesysProperties properties,
            GenesysTokenService tokenService,
            GenesysRateLimitTracker rateLimitTracker,
            @Qualifier("genesysCircuitBreaker") CircuitBreaker genesysCircuitBreaker
    ) {
        return new GenesysHealthIndicator(properties, tokenService, rateLimitTracker, genesysCircuitBreaker);
    }
}
