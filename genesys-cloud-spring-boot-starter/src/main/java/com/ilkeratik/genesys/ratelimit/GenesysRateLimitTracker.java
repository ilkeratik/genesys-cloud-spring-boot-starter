package com.ilkeratik.genesys.ratelimit;

import com.ilkeratik.genesys.config.GenesysProperties;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.Nullable;

public class GenesysRateLimitTracker {

    private static final Logger log = LoggerFactory.getLogger(GenesysRateLimitTracker.class);

    public static final String HEADER_COUNT = "inin-ratelimit-count";
    public static final String HEADER_ALLOWED = "inin-ratelimit-allowed";
    public static final String HEADER_RESET = "inin-ratelimit-reset";
    public static final String HEADER_RETRY_AFTER = "retry-after";
    public static final String HEADER_CORRELATION_ID = "inin-correlation-id";

    private final GenesysProperties.RateLimit config;
    private final Clock clock;
    private final AtomicReference<RateLimitSnapshot> latestSnapshot = new AtomicReference<>();
    private final AtomicLong cooldownUntilEpochMillis = new AtomicLong(0L);

    public GenesysRateLimitTracker(
            GenesysProperties properties,
            Clock clock,
            @Nullable MeterRegistry meterRegistry
    ) {
        this.config = properties.rateLimit();
        this.clock = clock;

        if (meterRegistry != null) {
            Gauge.builder("genesys.ratelimit.count", latestSnapshot,
                            ref -> ref.get() != null && ref.get().count() != null ? ref.get().count() : 0)
                    .description("Latest inin-ratelimit-count reported by Genesys Cloud")
                    .register(meterRegistry);

            Gauge.builder("genesys.ratelimit.allowed", latestSnapshot,
                            ref -> ref.get() != null && ref.get().allowed() != null ? ref.get().allowed() : 0)
                    .description("Latest inin-ratelimit-allowed reported by Genesys Cloud")
                    .register(meterRegistry);

            Gauge.builder("genesys.ratelimit.remaining", latestSnapshot,
                            ref -> ref.get() != null && ref.get().remaining() >= 0 ? ref.get().remaining() : 0)
                    .description("Remaining requests in current Genesys Cloud rate-limit window")
                    .register(meterRegistry);

            Gauge.builder("genesys.ratelimit.utilization", latestSnapshot,
                            ref -> ref.get() != null ? ref.get().utilization() : 0.0)
                    .description("Ratio of inin-ratelimit-count to inin-ratelimit-allowed")
                    .register(meterRegistry);
        }
    }

    public RateLimitSnapshot recordFromHeaders(Map<String, Collection<String>> headers, int statusCode) {
        if (headers == null || headers.isEmpty()) {
            return latestSnapshot.get();
        }
        Integer count = parseIntHeader(headers, HEADER_COUNT);
        Integer allowed = parseIntHeader(headers, HEADER_ALLOWED);
        Long resetSeconds = parseLongHeader(headers, HEADER_RESET);
        Long retryAfterSeconds = parseLongHeader(headers, HEADER_RETRY_AFTER);
        String correlationId = firstHeader(headers, HEADER_CORRELATION_ID);

        if (count == null && allowed == null && resetSeconds == null && retryAfterSeconds == null && correlationId == null) {
            return latestSnapshot.get();
        }

        RateLimitSnapshot snapshot = new RateLimitSnapshot(
                count, allowed, resetSeconds, retryAfterSeconds, correlationId, Instant.now(clock));
        latestSnapshot.set(snapshot);

        if (statusCode == 429) {
            long waitSeconds = retryAfterSeconds != null
                    ? retryAfterSeconds
                    : (resetSeconds != null ? resetSeconds : 1L);
            long cappedWaitMillis = Math.min(Math.max(0L, waitSeconds) * 1000L, config.maxRetryAfterWait().toMillis());
            long newCooldownUntil = clock.millis() + cappedWaitMillis;
            cooldownUntilEpochMillis.accumulateAndGet(newCooldownUntil, Math::max);
            log.warn("Genesys Cloud 429 rate limit hit: count={}/{} reset={}s retryAfter={}s cooldownMs={} ininCorrelationId={}",
                    count, allowed, resetSeconds, retryAfterSeconds, cappedWaitMillis, correlationId);
        } else if (allowed != null && allowed > 0 && snapshot.utilization() >= config.warnUtilizationThreshold()) {
            log.warn("Genesys Cloud rate-limit approaching threshold: count={}/{} ({}%) reset={}s ininCorrelationId={}",
                    count, allowed, Math.round(snapshot.utilization() * 100), resetSeconds, correlationId);
        }

        return snapshot;
    }

    public void awaitCooldownIfNeeded() {
        if (!config.isEnforceServerCooldown()) {
            return;
        }
        long waitMillis = cooldownUntilEpochMillis.get() - clock.millis();
        if (waitMillis <= 0L) {
            return;
        }
        long boundedWait = Math.min(waitMillis, config.maxRetryAfterWait().toMillis());
        log.debug("Waiting {}ms for active Genesys Cloud server cooldown before dispatching request", boundedWait);
        try {
            Thread.sleep(boundedWait);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for Genesys Cloud rate-limit cooldown", ex);
        }
    }

    public Optional<RateLimitSnapshot> latestSnapshot() {
        return Optional.ofNullable(latestSnapshot.get());
    }

    public void clearCooldown() {
        cooldownUntilEpochMillis.set(0L);
    }

    public static String firstHeader(Map<String, Collection<String>> headers, String target) {
        if (headers == null) {
            return null;
        }
        String normalized = target.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, Collection<String>> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().toLowerCase(Locale.ROOT).equals(normalized)) {
                Collection<String> values = entry.getValue();
                if (values != null && !values.isEmpty()) {
                    return values.iterator().next();
                }
            }
        }
        return null;
    }

    public static Integer parseIntHeader(Map<String, Collection<String>> headers, String target) {
        String raw = firstHeader(headers, target);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public static Long parseLongHeader(Map<String, Collection<String>> headers, String target) {
        String raw = firstHeader(headers, target);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
