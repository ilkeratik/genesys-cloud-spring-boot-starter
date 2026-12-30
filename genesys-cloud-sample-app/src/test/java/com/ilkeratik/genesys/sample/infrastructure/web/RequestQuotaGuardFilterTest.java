package com.ilkeratik.genesys.sample.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestQuotaGuardFilterTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-12-30T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void rejectsPerIpBurstWith429AndRetryAfter() throws Exception {
        RequestQuotaGuardFilter filter = new RequestQuotaGuardFilter(2, 100, FIXED_CLOCK);

        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/customers");
            req.addHeader("X-Forwarded-For", "203.0.113.10");
            MockHttpServletResponse resp = new MockHttpServletResponse();
            filter.doFilter(req, resp, new MockFilterChain());
            assertThat(resp.getStatus()).isEqualTo(200);
        }

        MockHttpServletRequest third = new MockHttpServletRequest("GET", "/api/v1/customers");
        third.addHeader("X-Forwarded-For", "203.0.113.10");
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(third, blocked, new MockFilterChain());

        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader("Retry-After")).isEqualTo("60");
        assertThat(blocked.getContentAsString()).contains("Too Many Requests");
    }

    @Test
    void rejectsWith503WhenDailyQuotaExceededWhileKeepingHealthAlive() throws Exception {
        RequestQuotaGuardFilter filter = new RequestQuotaGuardFilter(50, 3, FIXED_CLOCK);

        for (int i = 0; i < 3; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/customers");
            req.setRemoteAddr("10.0.0." + i);
            MockHttpServletResponse resp = new MockHttpServletResponse();
            filter.doFilter(req, resp, new MockFilterChain());
            assertThat(resp.getStatus()).isEqualTo(200);
        }

        MockHttpServletRequest fourth = new MockHttpServletRequest("GET", "/api/v1/customers");
        fourth.setRemoteAddr("10.0.0.99");
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(fourth, blocked, new MockFilterChain());
        assertThat(blocked.getStatus()).isEqualTo(503);
        assertThat(blocked.getContentAsString()).contains("Daily Sandbox Quota Reached");

        MockHttpServletRequest health = new MockHttpServletRequest("GET", "/actuator/health/readiness");
        MockHttpServletResponse healthResp = new MockHttpServletResponse();
        filter.doFilter(health, healthResp, new MockFilterChain());
        assertThat(healthResp.getStatus()).isEqualTo(200);
    }
}
