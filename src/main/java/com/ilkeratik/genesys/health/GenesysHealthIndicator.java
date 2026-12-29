package com.ilkeratik.genesys.health;

import com.ilkeratik.genesys.auth.GenesysTokenService;
import com.ilkeratik.genesys.config.GenesysProperties;
import com.ilkeratik.genesys.ratelimit.GenesysRateLimitTracker;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Non-intrusive health indicator exposing passive Genesys Cloud integration telemetry.
 * Deliberately avoids making live upstream API calls so Kubernetes probes never consume API quota.
 */
@Component("genesys")
public class GenesysHealthIndicator implements HealthIndicator {

    private final GenesysProperties properties;
    private final GenesysTokenService tokenService;
    private final GenesysRateLimitTracker rateLimitTracker;
    private final CircuitBreaker circuitBreaker;

    public GenesysHealthIndicator(
            GenesysProperties properties,
            GenesysTokenService tokenService,
            GenesysRateLimitTracker rateLimitTracker,
            CircuitBreaker genesysCircuitBreaker
    ) {
        this.properties = properties;
        this.tokenService = tokenService;
        this.rateLimitTracker = rateLimitTracker;
        this.circuitBreaker = genesysCircuitBreaker;
    }

    @Override
    public Health health() {
        CircuitBreaker.State cbState = circuitBreaker.getState();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("region", properties.region());
        details.put("apiBaseUrl", properties.resolvedApiBaseUrl());
        details.put("tokenCached", tokenService.hasValidToken());
        if (tokenService.tokenExpiresAt() != null) {
            details.put("tokenExpiresAt", tokenService.tokenExpiresAt().toString());
        }
        details.put("circuitBreakerState", cbState.name());

        rateLimitTracker.latestSnapshot().ifPresent(snapshot -> {
            Map<String, Object> rl = new LinkedHashMap<>();
            rl.put("count", snapshot.count());
            rl.put("allowed", snapshot.allowed());
            rl.put("remaining", snapshot.remaining());
            rl.put("utilization", snapshot.utilization());
            rl.put("resetSeconds", snapshot.resetSeconds());
            rl.put("correlationId", snapshot.correlationId());
            rl.put("recordedAt", snapshot.recordedAt().toString());
            details.put("rateLimit", rl);
        });

        Health.Builder builder = cbState == CircuitBreaker.State.OPEN ? Health.down() : Health.up();
        return builder.withDetails(details).build();
    }
}
