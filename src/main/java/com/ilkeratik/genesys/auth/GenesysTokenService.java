package com.ilkeratik.genesys.auth;

import com.ilkeratik.genesys.config.GenesysProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Thread-safe OAuth 2.0 Client Credentials token manager.
 * Uses {@link ReentrantLock} instead of {@code synchronized} to avoid virtual-thread pinning.
 */
@Service
public class GenesysTokenService {

    private static final Logger log = LoggerFactory.getLogger(GenesysTokenService.class);
    private static final String GRANT_FORM_BODY = "grant_type=client_credentials";

    private final GenesysAuthClient authClient;
    private final GenesysProperties.OAuth oauthConfig;
    private final Clock clock;
    private final ReentrantLock lock = new ReentrantLock();
    private final Counter fetchCounter;
    private final Counter invalidationCounter;

    private volatile CachedToken cachedToken;

    public GenesysTokenService(
            GenesysAuthClient authClient,
            GenesysProperties properties,
            Clock clock,
            MeterRegistry meterRegistry
    ) {
        this.authClient = authClient;
        this.oauthConfig = properties.oauth();
        this.clock = clock;
        this.fetchCounter = Counter.builder("genesys.oauth.token.fetches")
                .description("Number of OAuth access tokens fetched from Genesys Cloud")
                .register(meterRegistry);
        this.invalidationCounter = Counter.builder("genesys.oauth.token.invalidations")
                .description("Number of cached OAuth access tokens invalidated")
                .register(meterRegistry);
    }

    public String getAccessToken() {
        CachedToken current = cachedToken;
        if (isValid(current)) {
            return current.value();
        }
        lock.lock();
        try {
            current = cachedToken;
            if (isValid(current)) {
                return current.value();
            }
            return refreshLocked();
        } finally {
            lock.unlock();
        }
    }

    public void invalidateToken() {
        lock.lock();
        try {
            if (cachedToken != null) {
                cachedToken = null;
                invalidationCounter.increment();
                log.info("Invalidated cached Genesys OAuth access token");
            }
        } finally {
            lock.unlock();
        }
    }

    /**
     * Clears the cached token only if it still matches {@code staleToken}, preventing
     * thundering-herd re-authentication when concurrent requests fail with 401 together.
     */
    public void invalidateIfMatches(String staleToken) {
        if (staleToken == null) {
            return;
        }
        lock.lock();
        try {
            if (cachedToken != null && staleToken.equals(cachedToken.value())) {
                cachedToken = null;
                invalidationCounter.increment();
                log.info("Invalidated stale Genesys OAuth access token after 401 response");
            }
        } finally {
            lock.unlock();
        }
    }

    public boolean hasValidToken() {
        return isValid(cachedToken);
    }

    public Instant tokenExpiresAt() {
        CachedToken current = cachedToken;
        return current != null ? current.expiresAt() : null;
    }

    private String refreshLocked() {
        String credentials = oauthConfig.clientId() + ":" + oauthConfig.clientSecret();
        String basicHeader = "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));

        log.debug("Requesting new Genesys Cloud OAuth client_credentials token");
        GenesysTokenResponse response = authClient.fetchToken(basicHeader, GRANT_FORM_BODY);
        if (response == null || response.accessToken() == null || response.accessToken().isBlank()) {
            throw new IllegalStateException("Genesys Cloud OAuth endpoint returned an empty access token");
        }

        long expiresInSeconds = Math.max(60L, response.expiresIn());
        Instant now = Instant.now(clock);
        Instant expiresAt = now.plusSeconds(expiresInSeconds);
        cachedToken = new CachedToken(response.accessToken(), expiresAt);
        fetchCounter.increment();

        log.info("Acquired new Genesys Cloud OAuth access token (expiresIn={}s, refreshBuffer={}s)",
                expiresInSeconds, oauthConfig.refreshBuffer().toSeconds());
        return response.accessToken();
    }

    private boolean isValid(CachedToken token) {
        if (token == null) {
            return false;
        }
        Duration effectiveBuffer = oauthConfig.refreshBuffer();
        Instant refreshThreshold = token.expiresAt().minus(effectiveBuffer);
        return Instant.now(clock).isBefore(refreshThreshold);
    }

    private record CachedToken(String value, Instant expiresAt) {}
}
