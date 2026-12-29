package com.ilkeratik.genesys.auth;

import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Default per-JVM {@link GenesysTokenStore} using volatile reads and {@link ReentrantLock}
 * (virtual-thread safe — no {@code synchronized} pinning).
 */
public class InMemoryGenesysTokenStore implements GenesysTokenStore {

    private final ReentrantLock lock = new ReentrantLock();
    private volatile CachedToken cached;

    @Override
    public Optional<CachedToken> get() {
        return Optional.ofNullable(cached);
    }

    @Override
    public void save(CachedToken token) {
        lock.lock();
        try {
            this.cached = token;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void clear() {
        lock.lock();
        try {
            this.cached = null;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public boolean clearIfMatches(String staleToken) {
        if (staleToken == null) {
            return false;
        }
        lock.lock();
        try {
            if (cached != null && staleToken.equals(cached.value())) {
                cached = null;
                return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }
}
