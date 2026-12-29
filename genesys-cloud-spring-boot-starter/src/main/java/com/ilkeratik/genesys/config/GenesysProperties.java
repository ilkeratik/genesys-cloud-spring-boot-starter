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
        @Valid @NotNull Cache cache,
        @Valid @NotNull Logging logging,
        @Valid @NotNull RateLimit rateLimit,
        @Valid @NotNull Resilience resilience,
        @Valid @NotNull Pagination pagination,
        @Valid @NotNull Feign feign,
        @Valid @NotNull Web web,
        @Valid @NotNull Health health
) {

    public GenesysProperties {
        enabled = enabled == null ? Boolean.TRUE : enabled;
        region = (region == null || region.isBlank()) ? GenesysRegion.EU_WEST_1.domain() : region.trim();
        cache = cache == null ? Cache.defaults() : cache;
        logging = logging == null ? Logging.defaults() : logging;
        rateLimit = rateLimit == null ? RateLimit.defaults() : rateLimit;
        resilience = resilience == null ? Resilience.defaults() : resilience;
        pagination = pagination == null ? Pagination.defaults() : pagination;
        feign = feign == null ? Feign.defaults() : feign;
        web = web == null ? Web.defaults() : web;
        health = health == null ? Health.defaults() : health;
    }

    public boolean isEnabled() {
        return Boolean.TRUE.equals(enabled);
    }

    public String resolvedApiBaseUrl() {
        return (apiBaseUrl != null && !apiBaseUrl.isBlank())
                ? apiBaseUrl
                : "https://api." + region;
    }

    public String resolvedAuthBaseUrl() {
        return (authBaseUrl != null && !authBaseUrl.isBlank())
                ? authBaseUrl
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

    public record Cache(
            @NotNull Duration organizationTtl,
            @Min(1) int organizationMaxSize,
            @NotNull Duration divisionsTtl,
            @Min(1) int divisionsMaxSize,
            @NotNull Duration routingMetadataTtl,
            @Min(1) int routingMetadataMaxSize,
            @NotNull Duration queuesTtl,
            @Min(1) int queuesMaxSize,
            @NotNull Duration queueMembersTtl,
            @Min(1) int queueMembersMaxSize,
            @NotNull Duration usersTtl,
            @Min(1) int usersMaxSize,
            @NotNull Duration presenceTtl,
            @Min(1) int presenceMaxSize,
            @NotNull Duration liveMetricsTtl,
            @Min(1) int liveMetricsMaxSize,
            @NotNull Duration datatablesTtl,
            @Min(1) int datatablesMaxSize,
            @NotNull Duration contactsTtl,
            @Min(1) int contactsMaxSize
    ) {
        public Cache {
            organizationTtl = organizationTtl == null ? Duration.ofMinutes(30) : organizationTtl;
            organizationMaxSize = organizationMaxSize <= 0 ? 10 : organizationMaxSize;
            divisionsTtl = divisionsTtl == null ? Duration.ofMinutes(15) : divisionsTtl;
            divisionsMaxSize = divisionsMaxSize <= 0 ? 200 : divisionsMaxSize;
            routingMetadataTtl = routingMetadataTtl == null ? Duration.ofMinutes(10) : routingMetadataTtl;
            routingMetadataMaxSize = routingMetadataMaxSize <= 0 ? 1000 : routingMetadataMaxSize;
            queuesTtl = queuesTtl == null ? Duration.ofMinutes(5) : queuesTtl;
            queuesMaxSize = queuesMaxSize <= 0 ? 1000 : queuesMaxSize;
            queueMembersTtl = queueMembersTtl == null ? Duration.ofMinutes(1) : queueMembersTtl;
            queueMembersMaxSize = queueMembersMaxSize <= 0 ? 1000 : queueMembersMaxSize;
            usersTtl = usersTtl == null ? Duration.ofMinutes(2) : usersTtl;
            usersMaxSize = usersMaxSize <= 0 ? 2000 : usersMaxSize;
            presenceTtl = presenceTtl == null ? Duration.ofSeconds(15) : presenceTtl;
            presenceMaxSize = presenceMaxSize <= 0 ? 2000 : presenceMaxSize;
            liveMetricsTtl = liveMetricsTtl == null ? Duration.ofSeconds(10) : liveMetricsTtl;
            liveMetricsMaxSize = liveMetricsMaxSize <= 0 ? 500 : liveMetricsMaxSize;
            datatablesTtl = datatablesTtl == null ? Duration.ofMinutes(5) : datatablesTtl;
            datatablesMaxSize = datatablesMaxSize <= 0 ? 1000 : datatablesMaxSize;
            contactsTtl = contactsTtl == null ? Duration.ofMinutes(2) : contactsTtl;
            contactsMaxSize = contactsMaxSize <= 0 ? 2000 : contactsMaxSize;
        }

        public static Cache defaults() {
            return new Cache(
                    Duration.ofMinutes(30), 10,
                    Duration.ofMinutes(15), 200,
                    Duration.ofMinutes(10), 1000,
                    Duration.ofMinutes(5), 1000,
                    Duration.ofMinutes(1), 1000,
                    Duration.ofMinutes(2), 2000,
                    Duration.ofSeconds(15), 2000,
                    Duration.ofSeconds(10), 500,
                    Duration.ofMinutes(5), 1000,
                    Duration.ofMinutes(2), 2000
            );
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

    public record Web(
            Boolean correlationFilterEnabled,
            Boolean problemDetailsEnabled
    ) {
        public Web {
            correlationFilterEnabled = correlationFilterEnabled == null ? Boolean.TRUE : correlationFilterEnabled;
            problemDetailsEnabled = problemDetailsEnabled == null ? Boolean.TRUE : problemDetailsEnabled;
        }

        public static Web defaults() {
            return new Web(Boolean.TRUE, Boolean.TRUE);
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
