package com.ilkeratik.genesys.auth;

import java.util.Optional;

/**
 * Pluggable storage SPI for Genesys Cloud OAuth 2.0 access tokens.
 * Default implementation is {@link InMemoryGenesysTokenStore}. Supply your own Spring bean
 * (for example backed by Redis) to share a single token across multiple replicas.
 */
public interface GenesysTokenStore {

    Optional<CachedToken> get();

    void save(CachedToken token);

    void clear();

    /**
     * Clears the stored token only if it currently matches {@code staleToken}.
     *
     * @return {@code true} if a matching token was cleared, {@code false} otherwise
     */
    boolean clearIfMatches(String staleToken);
}
