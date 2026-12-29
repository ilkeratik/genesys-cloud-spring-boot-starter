package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.auth.GenesysTokenService;
import com.ilkeratik.genesys.error.GenesysUnauthorizedException;
import com.ilkeratik.genesys.ratelimit.GenesysRateLimitTracker;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.retry.Retry;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Executes Genesys Cloud Platform calls through a deterministic resilience pipeline:
 * <ol>
 *   <li>Outer {@link Retry} (dynamic {@code Retry-After} for 429, exponential + jitter for 5xx/IO)</li>
 *   <li>{@link CircuitBreaker} (opens on 5xx/IO only; ignores 4xx and 429)</li>
 *   <li>{@link RateLimiter} (proactive client-side pacing)</li>
 *   <li>{@link Bulkhead} (caps concurrent in-flight requests)</li>
 *   <li>Server cooldown check ({@link GenesysRateLimitTracker#awaitCooldownIfNeeded()})</li>
 *   <li>Single transparent 401 token invalidation &amp; re-authentication</li>
 * </ol>
 */
@Component
public class GenesysResilientExecutor {

    private static final Logger log = LoggerFactory.getLogger(GenesysResilientExecutor.class);

    private final Retry retry;
    private final CircuitBreaker circuitBreaker;
    private final RateLimiter rateLimiter;
    private final Bulkhead bulkhead;
    private final GenesysRateLimitTracker rateLimitTracker;
    private final GenesysTokenService tokenService;

    public GenesysResilientExecutor(
            Retry genesysRetry,
            CircuitBreaker genesysCircuitBreaker,
            RateLimiter genesysRateLimiter,
            Bulkhead genesysBulkhead,
            GenesysRateLimitTracker rateLimitTracker,
            GenesysTokenService tokenService
    ) {
        this.retry = genesysRetry;
        this.circuitBreaker = genesysCircuitBreaker;
        this.rateLimiter = genesysRateLimiter;
        this.bulkhead = genesysBulkhead;
        this.rateLimitTracker = rateLimitTracker;
        this.tokenService = tokenService;
    }

    public <T> T execute(Supplier<T> call) {
        Supplier<T> withAuthRefresh = () -> executeWithAuthRefresh(call);
        Supplier<T> withCooldown = () -> {
            rateLimitTracker.awaitCooldownIfNeeded();
            return withAuthRefresh.get();
        };
        Supplier<T> withBulkhead = Bulkhead.decorateSupplier(bulkhead, withCooldown);
        Supplier<T> withRateLimiter = RateLimiter.decorateSupplier(rateLimiter, withBulkhead);
        Supplier<T> withCircuitBreaker = CircuitBreaker.decorateSupplier(circuitBreaker, withRateLimiter);
        Supplier<T> withRetry = Retry.decorateSupplier(retry, withCircuitBreaker);
        return withRetry.get();
    }

    private <T> T executeWithAuthRefresh(Supplier<T> call) {
        String tokenUsed = tokenService.getAccessToken();
        try {
            return call.get();
        } catch (GenesysUnauthorizedException ex) {
            log.warn("Received 401 from Genesys Cloud; invalidating token if unchanged and retrying once");
            tokenService.invalidateIfMatches(tokenUsed);
            return call.get();
        }
    }
}
