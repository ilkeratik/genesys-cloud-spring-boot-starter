package com.ilkeratik.genesys.auth;

import com.ilkeratik.genesys.config.GenesysProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.Nullable;

/**
 * Thread-safe OAuth 2.0 Client Credentials token manager backed by a pluggable
 * {@link GenesysTokenStore}. Uses {@link ReentrantLock} to stay virtual-thread friendly.
 */
public class GenesysTokenService {

    private static final Logger log = LoggerFactory.getLogger(GenesysTokenService.class);
    private static final String GRANT_FORM_BODY = "grant_type=client_credentials";

    private final GenesysAuthClient authClient;
    private final GenesysProperties.OAuth oauthConfig;
    private final GenesysTokenStore tokenStore;
    private final Clock clock;
    private final ReentrantLock refreshLock = new ReentrantLock();
    @Nullable
    private final Counter fetchCounter;
    @Nullable
    private final Counter invalidationCounter;

    public GenesysTokenService(
            GenesysAuthClient authClient,
            GenesysProperties properties,
            GenesysTokenStore tokenStore,
            Clock clock,
            @Nullable MeterRegistry meterRegistry
    ) {
        this.authClient = authClient;
        this.oauthConfig = properties.oauth();
        this.tokenStore = tokenStore;
        this.clock = clock;
        if (meterRegistry != null) {
            this.fetchCounter = Counter.builder("genesys.oauth.token.fetches")
                    .description("Number of OAuth access tokens fetched from Genesys Cloud")
                    .register(meterRegistry);
            this.invalidationCounter = Counter.builder("genesys.oauth.token.invalidations")
                    .description("Number of cached OAuth access tokens invalidated")
                    .register(meterRegistry);
        } else {
            this.fetchCounter = null;
            this.invalidationCounter = null;
        }
    }

    public String getAccessToken() {
        Optional<CachedToken> current = tokenStore.get();
        if (current.isPresent() && isValid(current.get())) {
            return current.get().value();
        }
        refreshLock.lock();
        try {
            current = tokenStore.get();
            if (current.isPresent() && isValid(current.get())) {
                return current.get().value();
            }
            return refreshLocked();
        } finally {
            refreshLock.unlock();
        }
    }

    public void invalidateToken() {
        if (tokenStore.get().isPresent()) {
            tokenStore.clear();
            if (invalidationCounter != null) {
                invalidationCounter.increment();
            }
            log.info("Invalidated cached Genesys OAuth access token");
        }
    }

    /**
     * Clears the cached token only if it still matches {@code staleToken}, preventing
     * thundering-herd re-authentication when concurrent requests fail with 401 together.
     */
    public void invalidateIfMatches(String staleToken) {
        if (tokenStore.clearIfMatches(staleToken)) {
            if (invalidationCounter != null) {
                invalidationCounter.increment();
            }
            log.info("Invalidated stale Genesys OAuth access token after 401 response");
        }
    }

    public boolean hasValidToken() {
        return tokenStore.get().map(this::isValid).orElse(false);
    }

    public Instant tokenExpiresAt() {
        return tokenStore.get().map(CachedToken::expiresAt).orElse(null);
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
        Instant expiresAt = Instant.now(clock).plusSeconds(expiresInSeconds);
        tokenStore.save(new CachedToken(response.accessToken(), expiresAt));
        if (fetchCounter != null) {
            fetchCounter.increment();
        }

        log.info("Acquired new Genesys Cloud OAuth access token (expiresIn={}s, refreshBuffer={}s)",
                expiresInSeconds, oauthConfig.refreshBuffer().toSeconds());
        return response.accessToken();
    }

    private boolean isValid(CachedToken token) {
        if (token == null || token.value() == null || token.expiresAt() == null) {
            return false;
        }
        Duration effectiveBuffer = oauthConfig.refreshBuffer();
        return Instant.now(clock).isBefore(token.expiresAt().minus(effectiveBuffer));
    }
}
