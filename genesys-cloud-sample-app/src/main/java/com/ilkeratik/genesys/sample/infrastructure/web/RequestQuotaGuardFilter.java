package com.ilkeratik.genesys.sample.infrastructure.web;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Free-tier protection guard for public sandbox deployments.
 *
 * <p>Short-circuits abusive traffic in sub-millisecond time before MVC/Feign/WireMock:
 * <ul>
 *   <li>Per-IP 1-minute sliding window cap (returns 429 Too Many Requests).</li>
 *   <li>Daily global request cap (returns 503 Service Unavailable until UTC midnight).</li>
 * </ul>
 * Health probes ({@code /actuator/health/**}) and CORS {@code OPTIONS} preflights are
 * always allowed so Cloud Run never enters a CPU-burning crash/restart loop.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnProperty(prefix = "app.quota", name = "enabled", havingValue = "true")
public class RequestQuotaGuardFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestQuotaGuardFilter.class);

    private final int maxPerIpPerMinute;
    private final int maxPerDay;
    private final Clock clock;
    private final Cache<String, AtomicInteger> perIpMinuteCounts;
    private final AtomicReference<LocalDate> currentDay;
    private final AtomicInteger dailyCount = new AtomicInteger(0);

    @Autowired
    public RequestQuotaGuardFilter(
            @Value("${app.quota.max-requests-per-ip-per-minute:120}") int maxPerIpPerMinute,
            @Value("${app.quota.max-requests-per-day:5000}") int maxPerDay) {
        this(maxPerIpPerMinute, maxPerDay, Clock.systemUTC());
    }

    RequestQuotaGuardFilter(int maxPerIpPerMinute, int maxPerDay, Clock clock) {
        this.maxPerIpPerMinute = maxPerIpPerMinute;
        this.maxPerDay = maxPerDay;
        this.clock = clock;
        this.currentDay = new AtomicReference<>(LocalDate.now(clock));
        this.perIpMinuteCounts = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(1))
                .maximumSize(10_000)
                .build();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        return path != null && path.startsWith("/actuator/health");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        LocalDate today = LocalDate.now(clock);
        LocalDate recorded = currentDay.get();
        if (!today.equals(recorded) && currentDay.compareAndSet(recorded, today)) {
            dailyCount.set(0);
        }

        int totalToday = dailyCount.incrementAndGet();
        if (totalToday > maxPerDay) {
            if (totalToday == maxPerDay + 1) {
                log.warn("Daily sandbox request quota reached ({}/day); rejecting further requests with 503 until UTC midnight", maxPerDay);
            }
            long secondsUntilReset = secondsUntilUtcMidnight();
            writeProblem(
                    response,
                    503,
                    "Daily Sandbox Quota Reached",
                    "Daily free-tier request limit (" + maxPerDay + ") reached. Service resumes at 00:00 UTC.",
                    secondsUntilReset);
            return;
        }

        String clientIp = resolveClientIp(request);
        AtomicInteger ipHits = perIpMinuteCounts.get(clientIp, k -> new AtomicInteger(0));
        if (ipHits != null && ipHits.incrementAndGet() > maxPerIpPerMinute) {
            writeProblem(
                    response,
                    429,
                    "Too Many Requests",
                    "Rate limit exceeded (" + maxPerIpPerMinute + " requests/min per IP). Please retry shortly.",
                    60);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }

    private long secondsUntilUtcMidnight() {
        ZonedDateTime now = ZonedDateTime.now(clock).withZoneSameInstant(ZoneOffset.UTC);
        ZonedDateTime nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC);
        return Math.max(60, Duration.between(now, nextMidnight).getSeconds());
    }

    private void writeProblem(
            HttpServletResponse response, int status, String title, String detail, long retryAfterSeconds)
            throws IOException {
        response.setStatus(status);
        response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write(
                "{\"type\":\"about:blank\",\"title\":\"" + title
                        + "\",\"status\":" + status
                        + ",\"detail\":\"" + detail + "\"}");
    }
}
