package com.ilkeratik.genesys.autoconfigure;

import com.ilkeratik.genesys.auth.GenesysTokenService;
import com.ilkeratik.genesys.config.GenesysProperties;
import com.ilkeratik.genesys.error.GenesysBadRequestException;
import com.ilkeratik.genesys.error.GenesysForbiddenException;
import com.ilkeratik.genesys.error.GenesysNotFoundException;
import com.ilkeratik.genesys.error.GenesysRateLimitException;
import com.ilkeratik.genesys.error.GenesysServerException;
import com.ilkeratik.genesys.error.GenesysUnauthorizedException;
import com.ilkeratik.genesys.ratelimit.GenesysRateLimitTracker;
import com.ilkeratik.genesys.service.GenesysResilientExecutor;
import feign.RetryableException;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadConfig;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.core.IntervalBiFunction;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import java.io.IOException;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

@AutoConfiguration(after = GenesysCloudAutoConfiguration.class)
@ConditionalOnProperty(prefix = "genesys", name = "enabled", havingValue = "true", matchIfMissing = true)
public class GenesysResilienceAutoConfiguration {

    public static final String GENESYS_API_INSTANCE = "genesys-api";
    public static final String GENESYS_WRITE_INSTANCE = "genesys-api-write";

    private static final Logger log = LoggerFactory.getLogger(GenesysResilienceAutoConfiguration.class);

    @Bean
    @ConditionalOnMissingBean(name = "genesysCircuitBreaker")
    public CircuitBreaker genesysCircuitBreaker(CircuitBreakerRegistry registry, GenesysProperties properties) {
        GenesysProperties.Resilience res = properties.resilience();
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(res.cbSlidingWindowSize())
                .minimumNumberOfCalls(res.cbMinimumCalls())
                .failureRateThreshold(res.cbFailureRateThreshold())
                .waitDurationInOpenState(res.cbWaitInOpenState())
                .permittedNumberOfCallsInHalfOpenState(res.cbPermittedHalfOpenCalls())
                .recordExceptions(GenesysServerException.class, RetryableException.class, IOException.class)
                .ignoreExceptions(
                        GenesysBadRequestException.class,
                        GenesysUnauthorizedException.class,
                        GenesysForbiddenException.class,
                        GenesysNotFoundException.class,
                        GenesysRateLimitException.class
                )
                .build();

        CircuitBreaker cb = registry.circuitBreaker(GENESYS_API_INSTANCE, config);
        cb.getEventPublisher().onStateTransition(event ->
                log.warn("Genesys Cloud circuit breaker transition: {} -> {}",
                        event.getStateTransition().getFromState(),
                        event.getStateTransition().getToState()));
        return cb;
    }

    @Bean
    @ConditionalOnMissingBean(name = "genesysRetry")
    public Retry genesysRetry(RetryRegistry registry, GenesysProperties properties) {
        GenesysProperties.Resilience res = properties.resilience();
        IntervalBiFunction<Object> dynamicInterval = buildDynamicInterval(properties);

        RetryConfig config = RetryConfig.custom()
                .maxAttempts(res.maxRetryAttempts())
                .intervalBiFunction(dynamicInterval)
                .retryExceptions(
                        GenesysRateLimitException.class,
                        GenesysServerException.class,
                        RetryableException.class,
                        IOException.class
                )
                .ignoreExceptions(
                        GenesysBadRequestException.class,
                        GenesysUnauthorizedException.class,
                        GenesysForbiddenException.class,
                        GenesysNotFoundException.class,
                        CallNotPermittedException.class,
                        RequestNotPermitted.class,
                        BulkheadFullException.class
                )
                .build();

        Retry retry = registry.retry(GENESYS_API_INSTANCE, config);
        retry.getEventPublisher().onRetry(event ->
                log.warn("Retrying Genesys READ call (attempt #{}, wait={}ms): {}",
                        event.getNumberOfRetryAttempts(),
                        event.getWaitInterval().toMillis(),
                        event.getLastThrowable() != null ? event.getLastThrowable().getMessage() : "unknown"));
        return retry;
    }

    @Bean
    @ConditionalOnMissingBean(name = "genesysWriteRetry")
    public Retry genesysWriteRetry(RetryRegistry registry, GenesysProperties properties) {
        GenesysProperties.Resilience res = properties.resilience();
        IntervalBiFunction<Object> dynamicInterval = buildDynamicInterval(properties);

        // Mutating writes retry HTTP 429 ONLY (server rejected before executing). Never retry 5xx/timeout/IO!
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(res.maxWriteRetryAttempts())
                .intervalBiFunction(dynamicInterval)
                .retryExceptions(GenesysRateLimitException.class)
                .ignoreExceptions(
                        GenesysBadRequestException.class,
                        GenesysUnauthorizedException.class,
                        GenesysForbiddenException.class,
                        GenesysNotFoundException.class,
                        GenesysServerException.class,
                        RetryableException.class,
                        IOException.class,
                        CallNotPermittedException.class,
                        RequestNotPermitted.class,
                        BulkheadFullException.class
                )
                .build();

        Retry retry = registry.retry(GENESYS_WRITE_INSTANCE, config);
        retry.getEventPublisher().onRetry(event ->
                log.warn("Retrying Genesys WRITE call after 429 (attempt #{}, wait={}ms): {}",
                        event.getNumberOfRetryAttempts(),
                        event.getWaitInterval().toMillis(),
                        event.getLastThrowable() != null ? event.getLastThrowable().getMessage() : "unknown"));
        return retry;
    }

    @Bean
    @ConditionalOnMissingBean(name = "genesysRateLimiter")
    public RateLimiter genesysRateLimiter(RateLimiterRegistry registry, GenesysProperties properties) {
        GenesysProperties.Resilience res = properties.resilience();
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(res.rateLimiterLimitForPeriod())
                .limitRefreshPeriod(res.rateLimiterRefreshPeriod())
                .timeoutDuration(res.rateLimiterTimeout())
                .build();
        return registry.rateLimiter(GENESYS_API_INSTANCE, config);
    }

    @Bean
    @ConditionalOnMissingBean(name = "genesysBulkhead")
    public Bulkhead genesysBulkhead(BulkheadRegistry registry, GenesysProperties properties) {
        GenesysProperties.Resilience res = properties.resilience();
        BulkheadConfig config = BulkheadConfig.custom()
                .maxConcurrentCalls(res.bulkheadMaxConcurrentCalls())
                .maxWaitDuration(res.bulkheadMaxWait())
                .build();
        return registry.bulkhead(GENESYS_API_INSTANCE, config);
    }

    @Bean
    @ConditionalOnMissingBean
    public GenesysResilientExecutor genesysResilientExecutor(
            @Qualifier("genesysRetry") Retry genesysRetry,
            @Qualifier("genesysWriteRetry") Retry genesysWriteRetry,
            @Qualifier("genesysCircuitBreaker") CircuitBreaker genesysCircuitBreaker,
            @Qualifier("genesysRateLimiter") RateLimiter genesysRateLimiter,
            @Qualifier("genesysBulkhead") Bulkhead genesysBulkhead,
            GenesysRateLimitTracker rateLimitTracker,
            GenesysTokenService tokenService
    ) {
        return new GenesysResilientExecutor(
                genesysRetry,
                genesysWriteRetry,
                genesysCircuitBreaker,
                genesysRateLimiter,
                genesysBulkhead,
                rateLimitTracker,
                tokenService
        );
    }

    private IntervalBiFunction<Object> buildDynamicInterval(GenesysProperties properties) {
        long maxRetryAfterMillis = properties.rateLimit().maxRetryAfterWait().toMillis();
        long baseWaitMillis = Math.max(50L, properties.resilience().retryBaseWait().toMillis());
        return (attempt, either) -> {
            long jitter = ThreadLocalRandom.current().nextLong(0L, Math.max(25L, baseWaitMillis / 4));
            if (either != null && either.isLeft()
                    && either.getLeft() instanceof GenesysRateLimitException rateLimitEx
                    && rateLimitEx.retryAfterSeconds() != null
                    && rateLimitEx.retryAfterSeconds() > 0) {
                long serverWait = rateLimitEx.retryAfterSeconds() * 1000L;
                return Math.min(serverWait + jitter, maxRetryAfterMillis);
            }
            long exponential = baseWaitMillis * (1L << Math.min(attempt - 1, 6));
            return Math.min(exponential + jitter, maxRetryAfterMillis);
        };
    }
}
