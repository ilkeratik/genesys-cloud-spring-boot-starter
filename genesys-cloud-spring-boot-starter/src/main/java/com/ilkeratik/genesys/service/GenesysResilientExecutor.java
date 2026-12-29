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

/**
 * Executes Genesys Cloud calls through an explicit, deterministic resilience pipeline:
 * <ol>
 *   <li>Outer {@link Retry}: {@code executeRead} retries 429/5xx/IO; {@code executeWrite} retries 429 ONLY.</li>
 *   <li>{@link CircuitBreaker}: records 5xx/IO/timeout only; ignores 4xx and 429.</li>
 *   <li>{@link RateLimiter}: proactive client-side pacing.</li>
 *   <li>{@link Bulkhead}: caps concurrent in-flight requests.</li>
 *   <li>Server cooldown gate ({@link GenesysRateLimitTracker#awaitCooldownIfNeeded()}).</li>
 *   <li>Single transparent 401 token invalidation &amp; re-authentication.</li>
 * </ol>
 */
public class GenesysResilientExecutor {

    private static final Logger log = LoggerFactory.getLogger(GenesysResilientExecutor.class);

    private final Retry readRetry;
    private final Retry writeRetry;
    private final CircuitBreaker circuitBreaker;
    private final RateLimiter rateLimiter;
    private final Bulkhead bulkhead;
    private final GenesysRateLimitTracker rateLimitTracker;
    private final GenesysTokenService tokenService;

    public GenesysResilientExecutor(
            Retry genesysReadRetry,
            Retry genesysWriteRetry,
            CircuitBreaker genesysCircuitBreaker,
            RateLimiter genesysRateLimiter,
            Bulkhead genesysBulkhead,
            GenesysRateLimitTracker rateLimitTracker,
            GenesysTokenService tokenService
    ) {
        this.readRetry = genesysReadRetry;
        this.writeRetry = genesysWriteRetry;
        this.circuitBreaker = genesysCircuitBreaker;
        this.rateLimiter = genesysRateLimiter;
        this.bulkhead = genesysBulkhead;
        this.rateLimitTracker = rateLimitTracker;
        this.tokenService = tokenService;
    }

    /** Executes an idempotent read/query operation with 429 + 5xx/IO retries. */
    public <T> T executeRead(Supplier<T> call) {
        return executeWithRetry(call, readRetry);
    }

    /** Executes a mutating write operation retrying HTTP 429 ONLY (never 5xx/IO/timeout). */
    public <T> T executeWrite(Supplier<T> call) {
        return executeWithRetry(call, writeRetry);
    }

    private <T> T executeWithRetry(Supplier<T> call, Retry retryPolicy) {
        Supplier<T> withAuthRefresh = () -> executeWithAuthRefresh(call);
        Supplier<T> withCooldown = () -> {
            rateLimitTracker.awaitCooldownIfNeeded();
            return withAuthRefresh.get();
        };
        Supplier<T> withBulkhead = Bulkhead.decorateSupplier(bulkhead, withCooldown);
        Supplier<T> withRateLimiter = RateLimiter.decorateSupplier(rateLimiter, withBulkhead);
        Supplier<T> withCircuitBreaker = CircuitBreaker.decorateSupplier(circuitBreaker, withRateLimiter);
        return Retry.decorateSupplier(retryPolicy, withCircuitBreaker).get();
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
