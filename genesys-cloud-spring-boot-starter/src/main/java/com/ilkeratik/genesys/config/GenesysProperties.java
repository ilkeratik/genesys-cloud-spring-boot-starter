package com.ilkeratik.genesys.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "genesys")
public record GenesysProperties(
        Boolean enabled,
        @NotBlank String region,
        String apiBaseUrl,
        String authBaseUrl,
        @Valid @NotNull OAuth oauth,
        @Valid @NotNull Logging logging,
        @Valid @NotNull RateLimit rateLimit,
        @Valid @NotNull Resilience resilience,
        @Valid @NotNull Pagination pagination,
        @Valid @NotNull Feign feign,
        @Valid @NotNull Health health
) {

    public GenesysProperties {
        enabled = enabled == null ? Boolean.TRUE : enabled;
        region = (region == null || region.isBlank()) ? GenesysRegion.EU_WEST_1.domain() : region.trim();
        logging = logging == null ? Logging.defaults() : logging;
        rateLimit = rateLimit == null ? RateLimit.defaults() : rateLimit;
        resilience = resilience == null ? Resilience.defaults() : resilience;
        pagination = pagination == null ? Pagination.defaults() : pagination;
        feign = feign == null ? Feign.defaults() : feign;
        health = health == null ? Health.defaults() : health;
    }

    public boolean isEnabled() {
        return Boolean.TRUE.equals(enabled);
    }

    public String resolvedApiBaseUrl() {
        return (apiBaseUrl != null && !apiBaseUrl.isBlank())
                ? apiBaseUrl.trim().replaceAll("/+$", "")
                : "https://api." + region;
    }

    public String resolvedAuthBaseUrl() {
        return (authBaseUrl != null && !authBaseUrl.isBlank())
                ? authBaseUrl.trim().replaceAll("/+$", "")
                : "https://login." + region;
    }

    public record OAuth(
            @NotBlank String clientId,
            @NotBlank String clientSecret,
            @NotNull Duration refreshBuffer
    ) {
        public OAuth {
            refreshBuffer = refreshBuffer == null ? Duration.ofMinutes(5) : refreshBuffer;
        }
    }

    public record Logging(
            Boolean logBodies,
            @Min(64) int maxBodyLength
    ) {
        public Logging {
            logBodies = logBodies == null ? Boolean.TRUE : logBodies;
            maxBodyLength = maxBodyLength <= 0 ? 2048 : maxBodyLength;
        }

        public boolean isLogBodies() {
            return Boolean.TRUE.equals(logBodies);
        }

        public static Logging defaults() {
            return new Logging(Boolean.TRUE, 2048);
        }
    }

    public record RateLimit(
            @DecimalMin("0.1") @DecimalMax("1.0") double warnUtilizationThreshold,
            @NotNull Duration maxRetryAfterWait,
            Boolean enforceServerCooldown
    ) {
        public RateLimit {
            warnUtilizationThreshold = warnUtilizationThreshold <= 0 ? 0.80 : warnUtilizationThreshold;
            maxRetryAfterWait = maxRetryAfterWait == null ? Duration.ofSeconds(15) : maxRetryAfterWait;
            enforceServerCooldown = enforceServerCooldown == null ? Boolean.TRUE : enforceServerCooldown;
        }

        public boolean isEnforceServerCooldown() {
            return Boolean.TRUE.equals(enforceServerCooldown);
        }

        public static RateLimit defaults() {
            return new RateLimit(0.80, Duration.ofSeconds(15), Boolean.TRUE);
        }
    }

    public record Resilience(
            @Min(1) int maxRetryAttempts,
            @Min(1) int maxWriteRetryAttempts,
            @NotNull Duration retryBaseWait,
            @Min(1) int rateLimiterLimitForPeriod,
            @NotNull Duration rateLimiterRefreshPeriod,
            @NotNull Duration rateLimiterTimeout,
            @Min(1) int bulkheadMaxConcurrentCalls,
            @NotNull Duration bulkheadMaxWait,
            @Min(2) int cbSlidingWindowSize,
            @Min(1) int cbMinimumCalls,
            @DecimalMin("1.0") @DecimalMax("100.0") float cbFailureRateThreshold,
            @NotNull Duration cbWaitInOpenState,
            @Min(1) int cbPermittedHalfOpenCalls
    ) {
        public Resilience {
            maxRetryAttempts = maxRetryAttempts <= 0 ? 3 : maxRetryAttempts;
            maxWriteRetryAttempts = maxWriteRetryAttempts <= 0 ? 2 : maxWriteRetryAttempts;
            retryBaseWait = retryBaseWait == null ? Duration.ofMillis(500) : retryBaseWait;
            rateLimiterLimitForPeriod = rateLimiterLimitForPeriod <= 0 ? 250 : rateLimiterLimitForPeriod;
            rateLimiterRefreshPeriod = rateLimiterRefreshPeriod == null ? Duration.ofSeconds(60) : rateLimiterRefreshPeriod;
            rateLimiterTimeout = rateLimiterTimeout == null ? Duration.ofSeconds(2) : rateLimiterTimeout;
            bulkheadMaxConcurrentCalls = bulkheadMaxConcurrentCalls <= 0 ? 25 : bulkheadMaxConcurrentCalls;
            bulkheadMaxWait = bulkheadMaxWait == null ? Duration.ofSeconds(1) : bulkheadMaxWait;
            cbSlidingWindowSize = cbSlidingWindowSize <= 1 ? 20 : cbSlidingWindowSize;
            cbMinimumCalls = cbMinimumCalls <= 0 ? 10 : cbMinimumCalls;
            cbFailureRateThreshold = cbFailureRateThreshold <= 0 ? 50.0f : cbFailureRateThreshold;
            cbWaitInOpenState = cbWaitInOpenState == null ? Duration.ofSeconds(30) : cbWaitInOpenState;
            cbPermittedHalfOpenCalls = cbPermittedHalfOpenCalls <= 0 ? 5 : cbPermittedHalfOpenCalls;
        }

        public static Resilience defaults() {
            return new Resilience(
                    3, 2, Duration.ofMillis(500),
                    250, Duration.ofSeconds(60), Duration.ofSeconds(2),
                    25, Duration.ofSeconds(1),
                    20, 10, 50.0f, Duration.ofSeconds(30), 5
            );
        }
    }

    public record Pagination(
            @Min(1) int maxPages,
            @Min(1) int defaultPageSize
    ) {
        public Pagination {
            maxPages = maxPages <= 0 ? 20 : maxPages;
            defaultPageSize = defaultPageSize <= 0 ? 100 : defaultPageSize;
        }

        public static Pagination defaults() {
            return new Pagination(20, 100);
        }
    }

    public record Feign(Boolean disableHc5AutoRetries) {
        public Feign {
            disableHc5AutoRetries = disableHc5AutoRetries == null ? Boolean.TRUE : disableHc5AutoRetries;
        }

        public static Feign defaults() {
            return new Feign(Boolean.TRUE);
        }
    }

    public record Health(Boolean enabled) {
        public Health {
            enabled = enabled == null ? Boolean.TRUE : enabled;
        }

        public static Health defaults() {
            return new Health(Boolean.TRUE);
        }
    }
}
