package com.ilkeratik.genesys.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ilkeratik.genesys.auth.GenesysTokenService;
import com.ilkeratik.genesys.config.GenesysProperties;
import com.ilkeratik.genesys.error.GenesysRateLimitException;
import com.ilkeratik.genesys.error.GenesysServerException;
import com.ilkeratik.genesys.ratelimit.GenesysRateLimitTracker;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class GenesysResilientExecutorTest {

    private GenesysResilientExecutor newExecutor() {
        Retry readRetry = Retry.of("read", RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ofMillis(10))
                .retryExceptions(GenesysRateLimitException.class, GenesysServerException.class)
                .build());
        Retry writeRetry = Retry.of("write", RetryConfig.custom()
                .maxAttempts(2)
                .waitDuration(Duration.ofMillis(10))
                .retryExceptions(GenesysRateLimitException.class)
                .ignoreExceptions(GenesysServerException.class)
                .build());
        CircuitBreaker cb = CircuitBreaker.ofDefaults("test-cb");
        RateLimiter rl = RateLimiter.ofDefaults("test-rl");
        Bulkhead bh = Bulkhead.ofDefaults("test-bh");
        GenesysProperties props = new GenesysProperties(
                true, "mypurecloud.ie", null, null,
                new GenesysProperties.OAuth("id", "sec", Duration.ofMinutes(5)),
                null, null, null, null, null, null, null, null
        );
        GenesysRateLimitTracker tracker = new GenesysRateLimitTracker(props, Clock.systemUTC(), null);
        GenesysTokenService tokenService = mock(GenesysTokenService.class);
        when(tokenService.getAccessToken()).thenReturn("tok-1");
        return new GenesysResilientExecutor(readRetry, writeRetry, cb, rl, bh, tracker, tokenService);
    }

    @Test
    void executeReadRetries503AndSucceeds() {
        GenesysResilientExecutor executor = newExecutor();
        AtomicInteger attempts = new AtomicInteger();

        String result = executor.executeRead(() -> {
            if (attempts.incrementAndGet() < 3) {
                throw new GenesysServerException("Transient 503", 503, "server.error", "corr", null);
            }
            return "ok";
        });

        assertThat(result).isEqualTo("ok");
        assertThat(attempts.get()).isEqualTo(3);
    }

    @Test
    void executeWriteNeverRetries503() {
        GenesysResilientExecutor executor = newExecutor();
        AtomicInteger attempts = new AtomicInteger();

        assertThatThrownBy(() -> executor.executeWrite(() -> {
            attempts.incrementAndGet();
            throw new GenesysServerException("Ambiguous 503", 503, "server.error", "corr", null);
        })).isInstanceOf(GenesysServerException.class);

        assertThat(attempts.get()).isEqualTo(1);
    }

    @Test
    void executeWriteRetriesExplicit429() {
        GenesysResilientExecutor executor = newExecutor();
        AtomicInteger attempts = new AtomicInteger();

        String result = executor.executeWrite(() -> {
            if (attempts.incrementAndGet() == 1) {
                throw new GenesysRateLimitException("Throttled", "too.many.requests", "corr", null, 0L, 1001, 1000);
            }
            return "written";
        });

        assertThat(result).isEqualTo("written");
        assertThat(attempts.get()).isEqualTo(2);
    }
}
