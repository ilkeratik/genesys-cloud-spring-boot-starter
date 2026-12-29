package com.ilkeratik.genesys.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ilkeratik.genesys.config.GenesysProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class GenesysTokenServiceTest {

    @Test
    void cachesTokenAndRefreshesProactivelyBeforeExpiry() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-29T10:00:00Z"));
        GenesysAuthClient authClient = mock(GenesysAuthClient.class);
        when(authClient.fetchToken(anyString(), anyString()))
                .thenReturn(new GenesysTokenResponse("token-1", "bearer", 3600))
                .thenReturn(new GenesysTokenResponse("token-2", "bearer", 3600));

        GenesysProperties properties = new GenesysProperties(
                "mypurecloud.ie", null, null,
                new GenesysProperties.OAuth("client", "secret", Duration.ofMinutes(5)),
                null, null, null, null
        );
        SimpleMeterRegistry meters = new SimpleMeterRegistry();
        GenesysTokenService service = new GenesysTokenService(authClient, properties, clock, meters);

        assertThat(service.getAccessToken()).isEqualTo("token-1");
        clock.advance(Duration.ofMinutes(54));
        assertThat(service.getAccessToken()).isEqualTo("token-1");
        verify(authClient, times(1)).fetchToken(anyString(), anyString());

        // Advance into the 5-minute refresh buffer -> triggers proactive refresh
        clock.advance(Duration.ofMinutes(2));
        assertThat(service.getAccessToken()).isEqualTo("token-2");
        verify(authClient, times(2)).fetchToken(anyString(), anyString());
        assertThat(meters.counter("genesys.oauth.token.fetches").count()).isEqualTo(2.0);
    }

    @Test
    void performsSingleFlightFetchUnderConcurrentLoad() throws Exception {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-29T10:00:00Z"));
        GenesysAuthClient authClient = mock(GenesysAuthClient.class);
        AtomicInteger calls = new AtomicInteger();

        when(authClient.fetchToken(anyString(), anyString())).thenAnswer(inv -> {
            Thread.sleep(60);
            int n = calls.incrementAndGet();
            return new GenesysTokenResponse("single-flight-" + n, "bearer", 3600);
        });

        GenesysProperties properties = new GenesysProperties(
                "mypurecloud.ie", null, null,
                new GenesysProperties.OAuth("client", "secret", Duration.ofMinutes(5)),
                null, null, null, null
        );
        GenesysTokenService service = new GenesysTokenService(authClient, properties, clock, new SimpleMeterRegistry());

        int threads = 20;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<String>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return service.getAccessToken();
                }));
            }
            start.countDown();
            for (Future<String> future : futures) {
                assertThat(future.get()).isEqualTo("single-flight-1");
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void invalidateIfMatchesPreventsThunderingHerdEviction() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-29T10:00:00Z"));
        GenesysAuthClient authClient = mock(GenesysAuthClient.class);
        when(authClient.fetchToken(anyString(), anyString()))
                .thenReturn(new GenesysTokenResponse("tok-old", "bearer", 3600))
                .thenReturn(new GenesysTokenResponse("tok-new", "bearer", 3600));

        GenesysProperties properties = new GenesysProperties(
                "mypurecloud.ie", null, null,
                new GenesysProperties.OAuth("client", "secret", Duration.ofMinutes(5)),
                null, null, null, null
        );
        SimpleMeterRegistry meters = new SimpleMeterRegistry();
        GenesysTokenService service = new GenesysTokenService(authClient, properties, clock, meters);

        assertThat(service.getAccessToken()).isEqualTo("tok-old");
        service.invalidateIfMatches("tok-old");
        assertThat(service.getAccessToken()).isEqualTo("tok-new");

        // Second concurrent thread arrives later with the old stale token -> must NOT evict tok-new
        service.invalidateIfMatches("tok-old");
        assertThat(service.getAccessToken()).isEqualTo("tok-new");

        verify(authClient, times(2)).fetchToken(anyString(), anyString());
        assertThat(meters.counter("genesys.oauth.token.invalidations").count()).isEqualTo(1.0);
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;

        private MutableClock(Instant initial) {
            this.current = new AtomicReference<>(initial);
        }

        void advance(Duration duration) {
            current.updateAndGet(now -> now.plus(duration));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }
}
