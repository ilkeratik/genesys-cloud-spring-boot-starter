package com.ilkeratik.genesys.sample;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.patch;
import static com.github.tomakehurst.wiremock.client.WireMock.patchRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.ilkeratik.genesys.auth.GenesysTokenService;
import com.ilkeratik.genesys.logging.GenesysCorrelation;
import com.ilkeratik.genesys.sample.infrastructure.cache.CacheAdminService;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest;
import com.ilkeratik.genesys.model.ParticipantAttributesRequest;
import com.ilkeratik.genesys.model.QueueObservationQueryRequest;
import com.ilkeratik.genesys.ratelimit.GenesysRateLimitTracker;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GenesysSampleIntegrationTest {

    @TestConfiguration
    static class NoRetryClientConfig {
        @Bean
        RestTemplateBuilder restTemplateBuilder() {
            return new RestTemplateBuilder().requestFactory(JdkClientHttpRequestFactory.class);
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
        registry.add("genesys.resilience.max-write-retry-attempts", () -> "2");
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
    private CacheAdminService cacheAdminService;

    @Autowired
    private GenesysRateLimitTracker rateLimitTracker;

    @Autowired
    @Qualifier("genesysCircuitBreaker")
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
        cacheAdminService.evictAll();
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
    void happyPathCoversUsersOrgAnalyticsAndRateLimitGauges() {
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

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/organizations/me"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"id":"org-1","name":"Acme CC","domain":"mypurecloud.ie","state":"active"}
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users/u1/routingstatus"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"userId":"u1","status":"IDLE","startTime":"2026-12-29T10:00:00Z"}
                                """)));

        wireMock.stubFor(post(urlPathEqualTo("/api/v2/analytics/conversations/details/query"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"conversations":[{"conversationId":"c1","originatingDirection":"inbound"}],"totalHits":1}
                                """)));

        HttpHeaders headers = new HttpHeaders();
        headers.set(GenesysCorrelation.HEADER, "req-corr-999");

        ResponseEntity<String> usersResp = restTemplate.exchange(
                "/api/v1/genesys/users", HttpMethod.GET, new HttpEntity<>(headers), String.class);
        assertThat(usersResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(usersResp.getHeaders().getFirst(GenesysCorrelation.HEADER))
                .isEqualTo("req-corr-999");
        assertThat(usersResp.getBody()).contains("Ada Lovelace");

        wireMock.verify(getRequestedFor(urlPathEqualTo("/api/v2/users"))
                .withHeader(GenesysCorrelation.HEADER, equalTo("req-corr-999")));

        assertThat(meterRegistry.get("genesys.ratelimit.count").gauge().value()).isEqualTo(42.0);
        assertThat(meterRegistry.get("genesys.ratelimit.remaining").gauge().value()).isEqualTo(958.0);

        assertThat(restTemplate.getForEntity("/api/v1/genesys/organization", String.class).getBody())
                .contains("Acme CC");
        assertThat(restTemplate.getForEntity("/api/v1/genesys/users/u1/routing-status", String.class).getBody())
                .contains("IDLE");

        ConversationDetailsQueryRequest query = new ConversationDetailsQueryRequest(
                "2026-12-01T00:00:00Z/2026-12-02T00:00:00Z", null, null, null);
        assertThat(restTemplate.postForEntity("/api/v1/genesys/analytics/conversations/query", query, String.class).getBody())
                .contains("c1");
    }

    @Test
    void queuesAllAutoPaginatesCachesAndExposesStatsAndSelectiveEviction() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v2/routing/queues"))
                .withQueryParam("pageNumber", equalTo("1"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"entities":[{"id":"q1","name":"Queue_1"}],"pageSize":100,"pageNumber":1,"pageCount":2,"total":2}
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/routing/queues"))
                .withQueryParam("pageNumber", equalTo("2"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"entities":[{"id":"q2","name":"Queue_2"}],"pageSize":100,"pageNumber":2,"pageCount":2,"total":2}
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/routing/queues/q1/estimatedwaittime"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"estimatedWaitTimeSeconds":37,"mediaType":"call"}
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/routing/queues/q1/members"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"entities":[{"id":"m1","name":"Agent One","joined":true}],"pageSize":25,"pageNumber":1,"total":1}
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/flows/datatables/dt1/rows"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"entities":[{"key":"pt","open":"09:00"}],"pageSize":25,"pageNumber":1,"total":1}
                                """)));

        wireMock.stubFor(post(urlPathEqualTo("/api/v2/analytics/queues/observations/query"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"results":[{"group":{"queueId":"q1"},"data":[{"metric":"oWaiting","stats":{"count":3}}]}]}
                                """)));

        // First /queues/all fetches page 1 + page 2
        ResponseEntity<String> firstAll = restTemplate.getForEntity("/api/v1/genesys/queues/all", String.class);
        assertThat(firstAll.getBody()).contains("Queue_1").contains("Queue_2");
        // Second /queues/all served strictly from cache
        ResponseEntity<String> secondAll = restTemplate.getForEntity("/api/v1/genesys/queues/all", String.class);
        assertThat(secondAll.getBody()).contains("Queue_1").contains("Queue_2");
        wireMock.verify(2, getRequestedFor(urlPathEqualTo("/api/v2/routing/queues")));

        // Other cached endpoints
        assertThat(restTemplate.getForEntity("/api/v1/genesys/queues/q1/ewt", String.class).getBody()).contains("37");
        assertThat(restTemplate.getForEntity("/api/v1/genesys/queues/q1/members", String.class).getBody()).contains("Agent One");
        assertThat(restTemplate.getForEntity("/api/v1/genesys/datatables/dt1/rows", String.class).getBody()).contains("09:00");

        QueueObservationQueryRequest obsReq = new QueueObservationQueryRequest(
                new QueueObservationQueryRequest.Filter("or",
                        List.of(new QueueObservationQueryRequest.Predicate("queueId", "matches", "q1"))),
                List.of("oWaiting")
        );
        assertThat(restTemplate.postForEntity("/api/v1/genesys/analytics/queues/observations", obsReq, String.class).getBody())
                .contains("oWaiting");

        // Cache stats endpoint shows active stats
        ResponseEntity<String> stats = restTemplate.getForEntity("/api/v1/genesys/cache/stats", String.class);
        assertThat(stats.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(stats.getBody()).contains("genesys-queues").contains("genesys-live-metrics");

        // Selective eviction clears only genesys-queues
        ResponseEntity<Void> evictOne = restTemplate.exchange(
                "/api/v1/genesys/cache/genesys-queues", HttpMethod.DELETE, null, Void.class);
        assertThat(evictOne.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        restTemplate.getForEntity("/api/v1/genesys/queues/all", String.class);
        wireMock.verify(4, getRequestedFor(urlPathEqualTo("/api/v2/routing/queues")));
    }

    @Test
    void writeOperationDoesNotRetry503() {
        wireMock.stubFor(patch(urlPathEqualTo("/api/v2/conversations/c-1/participants/p-1/attributes"))
                .willReturn(aResponse()
                        .withStatus(503)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"status":503,"code":"service.unavailable","message":"Write failed upstream"}
                                """)));

        HttpEntity<ParticipantAttributesRequest> req =
                new HttpEntity<>(new ParticipantAttributesRequest(Map.of("tier", "gold")));
        ResponseEntity<String> resp = restTemplate.exchange(
                "/api/v1/genesys/conversations/c-1/participants/p-1/attributes",
                HttpMethod.PATCH,
                req,
                String.class
        );

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        // Critical: mutating write must execute EXACTLY ONCE on ambiguous 503
        wireMock.verify(1, patchRequestedFor(urlPathEqualTo("/api/v2/conversations/c-1/participants/p-1/attributes")));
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
    void retries429WithRetryAfterHeaderAndReturnsProblemDetailWhenExhausted() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v2/routing/queues/q-429"))
                .inScenario("rl-recover")
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse()
                        .withStatus(429)
                        .withHeader("Content-Type", "application/json")
                        .withHeader("Retry-After", "1")
                        .withHeader("inin-ratelimit-count", "1001")
                        .withHeader("inin-ratelimit-allowed", "1000")
                        .withBody("""
                                {"status":429,"code":"too.many.requests","message":"Rate limit exceeded"}
                                """))
                .willSetStateTo("ALLOWED"));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/routing/queues/q-429"))
                .inScenario("rl-recover")
                .whenScenarioStateIs("ALLOWED")
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"id":"q-429","name":"Recovered Queue"}
                                """)));

        ResponseEntity<String> ok = restTemplate.getForEntity("/api/v1/genesys/queues/q-429", String.class);
        assertThat(ok.getStatusCode()).isEqualTo(HttpStatus.OK);
        wireMock.verify(2, getRequestedFor(urlPathEqualTo("/api/v2/routing/queues/q-429")));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users/throttled"))
                .willReturn(aResponse()
                        .withStatus(429)
                        .withHeader("Content-Type", "application/json")
                        .withHeader("Retry-After", "1")
                        .withHeader("ININ-Correlation-Id", "inin-429-exhausted")
                        .withBody("""
                                {"status":429,"code":"too.many.requests","message":"Still throttled"}
                                """)));

        ResponseEntity<String> throttled = restTemplate.getForEntity("/api/v1/genesys/users/throttled", String.class);
        assertThat(throttled.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(throttled.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(throttled.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
        wireMock.verify(3, getRequestedFor(urlPathEqualTo("/api/v2/users/throttled")));
        assertThat(genesysCircuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void returnsProblemDetailAndDoesNotRetry400Or404() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users/missing"))
                .willReturn(aResponse()
                        .withStatus(404)
                        .withHeader("Content-Type", "application/json")
                        .withHeader("ININ-Correlation-Id", "inin-404")
                        .withBody("""
                                {"status":404,"code":"not.found","message":"User missing"}
                                """)));

        ResponseEntity<String> notFound = restTemplate.getForEntity("/api/v1/genesys/users/missing", String.class);
        assertThat(notFound.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(notFound.getBody()).contains("inin-404");
        wireMock.verify(1, getRequestedFor(urlPathEqualTo("/api/v2/users/missing")));
        assertThat(genesysCircuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void circuitBreakerOpensOn503AndFastFails() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users/outage"))
                .willReturn(aResponse()
                        .withStatus(503)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"status":503,"code":"service.unavailable","message":"Upstream down"}
                                """)));

        assertThat(restTemplate.getForEntity("/api/v1/genesys/users/outage", String.class).getStatusCode())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(restTemplate.getForEntity("/api/v1/genesys/users/outage", String.class).getStatusCode())
                .isIn(HttpStatus.BAD_GATEWAY, HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(genesysCircuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        int callsBefore = wireMock.getAllServeEvents().size();
        ResponseEntity<String> fastFail = restTemplate.getForEntity("/api/v1/genesys/users/outage", String.class);
        assertThat(fastFail.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(wireMock.getAllServeEvents().size()).isEqualTo(callsBefore);
    }

    @Test
    @SuppressWarnings("unchecked")
    void actuatorHealthIsPassiveAndCallsNoUpstreamApis() {
        ResponseEntity<Map> health = restTemplate.getForEntity("/actuator/health", Map.class);
        assertThat(health.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> components = (Map<String, Object>) health.getBody().get("components");
        assertThat(components).containsKey("genesys");
        wireMock.verify(0, postRequestedFor(urlPathEqualTo("/oauth/token")));
        wireMock.verify(0, getRequestedFor(urlPathEqualTo("/api/v2/users")));
    }

    @Test
    void openApiDocsAndSwaggerUiAreServed() {
        ResponseEntity<String> docs = restTemplate.getForEntity("/v3/api-docs", String.class);
        assertThat(docs.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(docs.getBody()).contains("\"openapi\":\"3.");
        assertThat(docs.getBody()).contains("/api/v1/customers/{crmId}/history");
        assertThat(docs.getBody()).contains("/api/v1/genesys/conversations/{conversationId}/tags");

        ResponseEntity<String> ui = restTemplate.getForEntity("/swagger-ui/index.html", String.class);
        assertThat(ui.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ui.getBody()).contains("Swagger UI");
    }

    @Test
    void contactHistoryUsesExternalCrmIdAndExternalTagWithCachedLookups() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v2/routing/queues"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"entities":[{"id":"q-2002","name":"VIP_Enterprise_Voice"}],"pageSize":100,"pageNumber":1,"total":1,"pageCount":1}
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/routing/wrapupcodes"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"entities":[{"id":"wu-1","name":"Resolved — First Contact"}],"pageSize":100,"pageNumber":1,"total":1,"pageCount":1}
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/users/u-1001"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"id":"u-1001","name":"Sofia Martins"}
                                """)));

        wireMock.stubFor(post(urlPathEqualTo("/api/v2/analytics/conversations/details/query"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "totalHits": 1,
                                  "conversations": [{
                                    "conversationId": "conv-5001",
                                    "externalTag": "CRM-10482",
                                    "conversationStart": "2026-12-29T09:18:00Z",
                                    "originatingDirection": "inbound",
                                    "participants": [
                                      {"participantId":"p1","purpose":"customer","participantName":"Customer","sessions":[{"mediaType":"voice","direction":"inbound"}]},
                                      {"participantId":"p2","purpose":"agent","userId":"u-1001","sessions":[{"mediaType":"voice","direction":"inbound","segments":[{"segmentType":"wrapup","queueId":"q-2002","wrapUpCode":"wu-1","wrapUpNote":"Done"}],"metrics":[{"name":"tHandle","value":390000}]}]}
                                    ]
                                  }]
                                }
                                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/conversations/conv-5001/recordings"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                [{"id":"rec-1","conversationId":"conv-5001","media":"audio","fileState":"AVAILABLE"}]
                                """)));

        wireMock.stubFor(com.github.tomakehurst.wiremock.client.WireMock.put(urlPathEqualTo("/api/v2/conversations/conv-5001/tags"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"status":"updated"}
                                """)));

        // Customer profiles and notes come from ExternalCrmProvider (not Genesys External Contacts)
        assertThat(restTemplate.getForEntity("/api/v1/customers", String.class).getBody())
                .contains("CRM-10482")
                .contains("Sofia");
        assertThat(restTemplate.getForEntity("/api/v1/customers/CRM-10482", String.class).getBody())
                .contains("SEPA limit upgrade");

        ResponseEntity<String> firstHistory = restTemplate.getForEntity(
                "/api/v1/customers/CRM-10482/history?days=30", String.class);
        assertThat(firstHistory.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(firstHistory.getBody())
                .contains("CRM-10482")
                .contains("VIP_Enterprise_Voice")
                .contains("Sofia Martins")
                .contains("Resolved — First Contact")
                .contains("390000");

        // Verify analytics query uses conversationFilters.externalTag (not externalContactId)
        wireMock.verify(postRequestedFor(urlPathEqualTo("/api/v2/analytics/conversations/details/query"))
                .withRequestBody(com.github.tomakehurst.wiremock.client.WireMock.containing("conversationFilters"))
                .withRequestBody(com.github.tomakehurst.wiremock.client.WireMock.containing("externalTag"))
                .withRequestBody(com.github.tomakehurst.wiremock.client.WireMock.containing("CRM-10482")));

        // Zero calls to Genesys External Contacts (EU/GDPR zero-PII-in-Genesys)
        wireMock.verify(0, getRequestedFor(urlPathEqualTo("/api/v2/externalcontacts/contacts")));

        // Second history call reuses cached queues, wrap-up codes, and agent profile
        restTemplate.getForEntity("/api/v1/customers/CRM-10482/history?days=30", String.class);
        wireMock.verify(1, getRequestedFor(urlPathEqualTo("/api/v2/routing/queues")));
        wireMock.verify(1, getRequestedFor(urlPathEqualTo("/api/v2/routing/wrapupcodes")));
        wireMock.verify(1, getRequestedFor(urlPathEqualTo("/api/v2/users/u-1001")));

        wireMock.stubFor(get(urlPathEqualTo("/api/v2/conversations/conv-5001/summaries"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "sessionSummaries": [{
                                    "id": "sum-5001",
                                    "status": "Completed",
                                    "confidence": 0.94,
                                    "text": "Customer requested a temporary SEPA limit increase; agent verified MFA and applied the change.",
                                    "predictedReason": {"text": "SEPA limit increase", "confidence": 0.96},
                                    "predictedResolution": {"text": "Limit updated after MFA verification", "confidence": 0.93},
                                    "predictedWrapupCodes": [{"id": "wu-1", "name": "Resolved - First Contact", "confidence": 0.92}]
                                  }]
                                }
                                """)));

        ResponseEntity<String> recordings = restTemplate.getForEntity(
                "/api/v1/genesys/conversations/conv-5001/recordings", String.class);
        assertThat(recordings.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(recordings.getBody()).contains("rec-1").contains("AVAILABLE");

        ResponseEntity<String> summaries = restTemplate.getForEntity(
                "/api/v1/genesys/conversations/conv-5001/summaries", String.class);
        assertThat(summaries.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(summaries.getBody())
                .contains("sum-5001")
                .contains("SEPA limit increase")
                .contains("Resolved - First Contact");

        // Tag write endpoint sets externalTag cleanly
        ResponseEntity<String> tagResp = restTemplate.exchange(
                "/api/v1/genesys/conversations/conv-5001/tags",
                HttpMethod.PUT,
                new HttpEntity<>(new com.ilkeratik.genesys.model.ExternalTagRequest("CRM-10482")),
                String.class
        );
        assertThat(tagResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        wireMock.verify(1, com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor(
                urlPathEqualTo("/api/v2/conversations/conv-5001/tags")));
    }

    @Test
    void crmNotePersistsLocallyWithoutCallingGenesysAndMalformedJsonReturnsProblemDetail() {
        ResponseEntity<String> created = restTemplate.postForEntity(
                "/api/v1/customers/CRM-10482/notes",
                Map.of("text", "Customer confirmed revised transfer limit.", "author", "Sofia Martins"),
                String.class
        );
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).contains("Customer confirmed revised transfer limit.");

        ResponseEntity<String> profile = restTemplate.getForEntity("/api/v1/customers/CRM-10482", String.class);
        assertThat(profile.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(profile.getBody()).contains("Customer confirmed revised transfer limit.");
        assertThat(wireMock.getAllServeEvents()).isEmpty();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> malformed = restTemplate.exchange(
                "/api/v1/customers/CRM-10482/notes",
                HttpMethod.POST,
                new HttpEntity<>("{bad json", headers),
                String.class
        );
        assertThat(malformed.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(malformed.getHeaders().getContentType().toString()).contains("application/problem+json");
        assertThat(malformed.getBody()).contains("malformed-request");
    }
}
