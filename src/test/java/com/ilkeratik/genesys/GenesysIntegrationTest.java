package com.ilkeratik.genesys;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.ilkeratik.genesys.auth.GenesysTokenService;
import com.ilkeratik.genesys.logging.CorrelationAndAuditFilter;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest;
import com.ilkeratik.genesys.ratelimit.GenesysRateLimitTracker;
import com.ilkeratik.genesys.service.GenesysDirectoryService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GenesysIntegrationTest {

    @TestConfiguration
    static class NoRetryClientConfig {
        @Bean
        RestTemplateBuilder restTemplateBuilder() {
            return new RestTemplateBuilder().requestFactory(SimpleClientHttpRequestFactory.class);
        }
    }

    private static final WireMockServer wireMock = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        wireMock.start();
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("genesys.api-base-url", wireMock::baseUrl);
        registry.add("genesys.auth-base-url", wireMock::baseUrl);
        registry.add("genesys.oauth.client-id", () -> "test-client-id");
        registry.add("genesys.oauth.client-secret", () -> "test-client-secret");
        registry.add("genesys.resilience.max-retry-attempts", () -> "3");
        registry.add("genesys.resilience.retry-base-wait", () -> "PT0.05S");
        registry.add("genesys.resilience.cb-sliding-window-size", () -> "4");
        registry.add("genesys.resilience.cb-minimum-calls", () -> "4");
        registry.add("genesys.resilience.cb-failure-rate-threshold", () -> "50.0");
        registry.add("genesys.resilience.cb-wait-in-open-state", () -> "PT30S");
        registry.add("genesys.rate-limit.max-retry-after-wait", () -> "PT2S");
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private GenesysTokenService tokenService;

    @Autowired
    private GenesysDirectoryService directoryService;

    @Autowired
    private GenesysRateLimitTracker rateLimitTracker;

    @Autowired
    private CircuitBreaker genesysCircuitBreaker;

    @Autowired
    private MeterRegistry meterRegistry;

    @AfterAll
    static void stopWireMock() {
        wireMock.stop();
    }

    @BeforeEach
    void resetState() {
        wireMock.resetAll();
        tokenService.invalidateToken();
        directoryService.evictAllCaches();
        rateLimitTracker.clearCooldown();
        genesysCircuitBreaker.reset();

        wireMock.stubFor(post(urlPathEqualTo("/oauth/token"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"access_token":"wm-token-1","token_type":"bearer","expires_in":86400}
                                """)));
    }

    @Test
    void happyPathPropagatesCorrelationAndPopulatesRateLimitGauges() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users"))
                .withHeader("Authorization", equalTo("Bearer wm-token-1"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withHeader("ININ-Correlation-Id", "inin-users-123")
                        .withHeader("inin-ratelimit-count", "42")
                        .withHeader("inin-ratelimit-allowed", "1000")
                        .withHeader("inin-ratelimit-reset", "35")
                        .withBody("""
                                {"entities":[{"id":"u1","name":"Ada Lovelace","state":"active"}],"pageSize":25,"pageNumber":1,"total":1}
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/authorization/divisions"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"entities":[{"id":"d1","name":"Home","homeDivision":true}],"pageSize":25,"pageNumber":1,"total":1}
                                """)));

        wireMock.stubFor(post(urlPathEqualTo("/api/v2/analytics/conversations/details/query"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"conversations":[{"conversationId":"c1","originatingDirection":"inbound"}],"totalHits":1}
                                """)));

        HttpHeaders headers = new HttpHeaders();
        headers.set(CorrelationAndAuditFilter.CORRELATION_ID_HEADER, "req-corr-999");

        ResponseEntity<String> usersResp = restTemplate.exchange(
                "/api/v1/genesys/users", HttpMethod.GET, new HttpEntity<>(headers), String.class);
        assertThat(usersResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(usersResp.getHeaders().getFirst(CorrelationAndAuditFilter.CORRELATION_ID_HEADER))
                .isEqualTo("req-corr-999");
        assertThat(usersResp.getBody()).contains("Ada Lovelace");

        wireMock.verify(getRequestedFor(urlPathEqualTo("/api/v2/users"))
                .withHeader(CorrelationAndAuditFilter.CORRELATION_ID_HEADER, equalTo("req-corr-999")));

        assertThat(meterRegistry.get("genesys.ratelimit.count").gauge().value()).isEqualTo(42.0);
        assertThat(meterRegistry.get("genesys.ratelimit.allowed").gauge().value()).isEqualTo(1000.0);
        assertThat(meterRegistry.get("genesys.ratelimit.remaining").gauge().value()).isEqualTo(958.0);

        ResponseEntity<String> divisionsResp = restTemplate.getForEntity("/api/v1/genesys/divisions", String.class);
        assertThat(divisionsResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(divisionsResp.getBody()).contains("Home");

        ConversationDetailsQueryRequest query = new ConversationDetailsQueryRequest(
                "2026-12-01T00:00:00Z/2026-12-02T00:00:00Z", null, null, null);
        ResponseEntity<String> convResp = restTemplate.postForEntity(
                "/api/v1/genesys/conversations/query", query, String.class);
        assertThat(convResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(convResp.getBody()).contains("c1");
    }

    @Test
    void caffeineCachesQueuesAndDeleteEndpointEvicts() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v2/routing/queues"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"entities":[{"id":"q1","name":"Support_EN"}],"pageSize":25,"pageNumber":1,"total":1}
                                """)));

        assertThat(restTemplate.getForEntity("/api/v1/genesys/queues", String.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(restTemplate.getForEntity("/api/v1/genesys/queues", String.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        wireMock.verify(1, getRequestedFor(urlPathEqualTo("/api/v2/routing/queues")));

        ResponseEntity<Void> evictResp = restTemplate.exchange(
                "/api/v1/genesys/cache", HttpMethod.DELETE, null, Void.class);
        assertThat(evictResp.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(restTemplate.getForEntity("/api/v1/genesys/queues", String.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        wireMock.verify(2, getRequestedFor(urlPathEqualTo("/api/v2/routing/queues")));
    }

    @Test
    void refreshesExpiredTokenTransparentlyOn401() {
        wireMock.stubFor(post(urlPathEqualTo("/oauth/token"))
                .inScenario("oauth-refresh")
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"access_token":"stale-token","token_type":"bearer","expires_in":86400}
                                """))
                .willSetStateTo("REFRESHED"));

        wireMock.stubFor(post(urlPathEqualTo("/oauth/token"))
                .inScenario("oauth-refresh")
                .whenScenarioStateIs("REFRESHED")
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"access_token":"fresh-token","token_type":"bearer","expires_in":86400}
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users/u-401"))
                .withHeader("Authorization", equalTo("Bearer stale-token"))
                .willReturn(aResponse()
                        .withStatus(401)
                        .withHeader("Content-Type", "application/json")
                        .withHeader("ININ-Correlation-Id", "inin-401")
                        .withBody("""
                                {"status":401,"code":"authentication.required","message":"Token expired"}
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users/u-401"))
                .withHeader("Authorization", equalTo("Bearer fresh-token"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"id":"u-401","name":"Recovered User"}
                                """)));

        ResponseEntity<String> resp = restTemplate.getForEntity("/api/v1/genesys/users/u-401", String.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).contains("Recovered User");
        wireMock.verify(2, postRequestedFor(urlPathEqualTo("/oauth/token")));
        assertThat(genesysCircuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void retries429WithRetryAfterHeaderAndRecovers() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v2/routing/queues/q-429"))
                .inScenario("rate-limit-retry")
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse()
                        .withStatus(429)
                        .withHeader("Content-Type", "application/json")
                        .withHeader("Retry-After", "1")
                        .withHeader("inin-ratelimit-count", "1001")
                        .withHeader("inin-ratelimit-allowed", "1000")
                        .withHeader("inin-ratelimit-reset", "1")
                        .withHeader("ININ-Correlation-Id", "inin-429")
                        .withBody("""
                                {"status":429,"code":"too.many.requests","message":"Rate limit exceeded"}
                                """))
                .willSetStateTo("ALLOWED"));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/routing/queues/q-429"))
                .inScenario("rate-limit-retry")
                .whenScenarioStateIs("ALLOWED")
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withHeader("inin-ratelimit-count", "1")
                        .withHeader("inin-ratelimit-allowed", "1000")
                        .withHeader("inin-ratelimit-reset", "59")
                        .withBody("""
                                {"id":"q-429","name":"Recovered Queue"}
                                """)));

        long start = System.currentTimeMillis();
        ResponseEntity<String> resp = restTemplate.getForEntity("/api/v1/genesys/queues/q-429", String.class);
        long elapsed = System.currentTimeMillis() - start;

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).contains("Recovered Queue");
        assertThat(elapsed).isGreaterThanOrEqualTo(900L);
        wireMock.verify(2, getRequestedFor(urlPathEqualTo("/api/v2/routing/queues/q-429")));
    }

    @Test
    void returnsProblemDetailAndDoesNotRetryClientErrors() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users/missing"))
                .willReturn(aResponse()
                        .withStatus(404)
                        .withHeader("Content-Type", "application/json")
                        .withHeader("ININ-Correlation-Id", "inin-404")
                        .withBody("""
                                {"status":404,"code":"not.found","message":"User missing","contextId":"ctx-404"}
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users/bad"))
                .willReturn(aResponse()
                        .withStatus(400)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"status":400,"code":"bad.request","message":"Invalid user id"}
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users/forbidden"))
                .willReturn(aResponse()
                        .withStatus(403)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"status":403,"code":"missing.any.division.permissions","message":"Forbidden"}
                                """)));

        ResponseEntity<String> notFound = restTemplate.getForEntity("/api/v1/genesys/users/missing", String.class);
        assertThat(notFound.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(notFound.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(notFound.getBody()).contains("inin-404").contains("not.found");
        wireMock.verify(1, getRequestedFor(urlPathEqualTo("/api/v2/users/missing")));

        ResponseEntity<String> badReq = restTemplate.getForEntity("/api/v1/genesys/users/bad", String.class);
        assertThat(badReq.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        wireMock.verify(1, getRequestedFor(urlPathEqualTo("/api/v2/users/bad")));

        ResponseEntity<String> forbidden = restTemplate.getForEntity("/api/v1/genesys/users/forbidden", String.class);
        assertThat(forbidden.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        wireMock.verify(1, getRequestedFor(urlPathEqualTo("/api/v2/users/forbidden")));

        assertThat(genesysCircuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void returns429ProblemDetailWithRetryAfterWhenRetriesExhausted() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users/throttled"))
                .willReturn(aResponse()
                        .withStatus(429)
                        .withHeader("Content-Type", "application/json")
                        .withHeader("Retry-After", "1")
                        .withHeader("inin-ratelimit-count", "1002")
                        .withHeader("inin-ratelimit-allowed", "1000")
                        .withHeader("ININ-Correlation-Id", "inin-429-exhausted")
                        .withBody("""
                                {"status":429,"code":"too.many.requests","message":"Still throttled"}
                                """)));

        ResponseEntity<String> resp = restTemplate.getForEntity("/api/v1/genesys/users/throttled", String.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(resp.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(resp.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
        assertThat(resp.getBody()).contains("inin-429-exhausted");
        wireMock.verify(3, getRequestedFor(urlPathEqualTo("/api/v2/users/throttled")));
        // 429 must NOT open the circuit breaker as a downstream outage
        assertThat(genesysCircuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void circuitBreakerOpensAfterRepeated503AndFastFails() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users/outage"))
                .willReturn(aResponse()
                        .withStatus(503)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"status":503,"code":"service.unavailable","message":"Upstream down"}
                                """)));

        // First call exhausts 3 retries (3 recorded failures)
        ResponseEntity<String> first = restTemplate.getForEntity("/api/v1/genesys/users/outage", String.class);
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);

        // Second call records 4th failure -> minimumNumberOfCalls=4 met -> CB opens
        ResponseEntity<String> second = restTemplate.getForEntity("/api/v1/genesys/users/outage", String.class);
        assertThat(second.getStatusCode()).isIn(HttpStatus.BAD_GATEWAY, HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(genesysCircuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        int callsBeforeFastFail = wireMock.getAllServeEvents().size();
        ResponseEntity<String> third = restTemplate.getForEntity("/api/v1/genesys/users/outage", String.class);
        assertThat(third.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(third.getBody()).contains("circuit breaker is open");
        assertThat(wireMock.getAllServeEvents().size()).isEqualTo(callsBeforeFastFail);
    }

    @Test
    @SuppressWarnings("unchecked")
    void actuatorHealthReportsPassiveTelemetryWithoutCallingGenesys() {
        ResponseEntity<Map> health = restTemplate.getForEntity("/actuator/health", Map.class);
        assertThat(health.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> components = (Map<String, Object>) health.getBody().get("components");
        assertThat(components).containsKey("genesys");
        Map<String, Object> genesysDetails = (Map<String, Object>) ((Map<String, Object>) components.get("genesys")).get("details");
        assertThat(genesysDetails).containsEntry("region", "mypurecloud.ie");
        assertThat(genesysDetails).containsEntry("circuitBreakerState", "CLOSED");

        // Verify passive probe made ZERO upstream calls
        wireMock.verify(0, postRequestedFor(urlPathEqualTo("/oauth/token")));
        wireMock.verify(0, getRequestedFor(urlPathEqualTo("/api/v2/users")));
    }
}
