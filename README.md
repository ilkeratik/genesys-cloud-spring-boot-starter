# Genesys Cloud Spring Boot Starter

Production-ready **Spring Boot 3.5 & Java 21** reference starter for integrating with **Genesys Cloud Platform APIs** — covering OAuth 2.0 client credentials caching, Spring Cloud OpenFeign with Apache HttpClient 5, multi-TTL Caffeine caching, rate-limit header awareness (`inin-ratelimit-*` and `Retry-After`), Resilience4j orchestration, credential-redacted logging, correlation propagation, passive health probes, and RFC 9457 `ProblemDetail` error handling.

## Why This Exists

Connecting a Spring Boot service to Genesys Cloud sounds simple until production traffic hits:
- Minting a new OAuth token per request exhausts Genesys's active token limit and adds round-trip latency.
- Enabling Feign `Logger.Level.FULL` out of the box leaks `Authorization` headers and `access_token` bodies straight into log aggregators.
- Leaving Feign's default `Retryer` enabled alongside Resilience4j multiplies retry storms.
- Treating HTTP `429` or `404` as circuit-breaker failures takes down healthy integrations.
- Calling live Genesys endpoints from Kubernetes `/actuator/health` probes burns API quota continuously.

This repository packages clean, tested solutions to all of those issues in one small, readable codebase.

## Architecture

```text
Inbound HTTP Request
  │
  ▼
CorrelationAndAuditFilter   (X-Correlation-Id -> MDC + response header)
  │
  ▼
GenesysController           (/api/v1/genesys/**, Jakarta validation)
  │
  ▼
GenesysDirectoryService     (@Cacheable with per-domain Caffeine TTLs + Micrometer stats)
  │
  ▼
GenesysResilientExecutor
  ├── 1. Resilience4j Retry           (Retry-After for 429; exponential + jitter for 5xx/IO)
  ├── 2. Resilience4j CircuitBreaker  (records 5xx/IO only; ignores 4xx & 429)
  ├── 3. Resilience4j RateLimiter     (proactive client-side pacing)
  ├── 4. Resilience4j Bulkhead        (caps concurrent in-flight calls)
  ├── 5. Server Cooldown Gate         (honors recent 429 cooldown across threads)
  └── 6. Transparent 401 Refresh      (invalidateIfMatches + single retry)
  │
  ▼
GenesysPlatformClient       (OpenFeign + Apache HttpClient 5 pool + Retryer.NEVER_RETRY)
  ├── GenesysAuthRequestInterceptor   (Bearer token + Accept + X-Correlation-Id)
  ├── SanitizingFeignLogger           (masks Authorization & tokens, truncates bodies)
  ├── GenesysRateLimitResponseInterceptor (captures inin-ratelimit-* on 2xx)
  └── GenesysErrorDecoder             (typed exceptions + captures 4xx/429/5xx headers)
  │
  ▼
Genesys Cloud Regional API  (https://api.<region>  &  https://login.<region>)
```

## Key Features

| Area | Implementation |
| --- | --- |
| **OAuth 2.0 Auth** | `GenesysTokenService` uses `ReentrantLock` (virtual-thread friendly) single-flight caching, proactive refresh buffer (`PT5M`), and `invalidateIfMatches` to prevent 401 thundering herds. |
| **Regional Support** | `GenesysRegion` covers official Genesys Cloud regional domains (`mypurecloud.ie`, `mypurecloud.de`, `mypurecloud.com`, `euw2.pure.cloud`, `euc2.pure.cloud`, etc.) plus `api-base-url` / `auth-base-url` overrides for WireMock or Apigee. |
| **HTTP Client** | Spring Cloud OpenFeign (`2025.0.3` / `4.3.x`) backed by Apache HttpClient 5 connection pooling, keep-alive TTL, timeouts, `Retryer.NEVER_RETRY`, and `FeignHttpClientConfig` (`disableAutomaticRetries()` so HC5 does not silently retry 429/503 beneath Resilience4j). Config classes intentionally omit `@Configuration` to prevent global bean leakage. |
| **Rate Limits** | `GenesysRateLimitTracker` parses `inin-ratelimit-count`, `inin-ratelimit-allowed`, `inin-ratelimit-reset`, `Retry-After`, and `ININ-Correlation-Id`, publishes Micrometer gauges, logs warnings at 80% utilization, and enforces bounded server cooldowns on 429. |
| **Resilience** | `ResilienceConfig` registers named `genesys-api` instances for Retry (custom `IntervalBiFunction` — never sets both `waitDuration` and `intervalBiFunction`), CircuitBreaker, RateLimiter, and Bulkhead. `resilience4j-bom:2.3.0` is imported before `spring-cloud-dependencies` to prevent split transitive versions. |
| **Caching** | `CacheConfig` registers per-domain Caffeine caches with `.recordStats()`: `genesys-divisions` (15m), `genesys-queues` (5m), `genesys-users` (2m), `genesys-user-presence` (15s). |
| **Safe Logging** | `SanitizingFeignLogger` + `SensitiveDataMasker` redact `Authorization`, `Proxy-Authorization`, `Cookie`, `Set-Cookie`, `X-Api-Key`, `access_token`, `refresh_token`, `client_secret`, and `password`, with body truncation. `prod` profile enables Spring Boot native ECS JSON logging and disables body logging. |
| **Error Handling** | `GenesysErrorDecoder` + `GlobalExceptionHandler` translate upstream failures into RFC 9457 `ProblemDetail` (`application/problem+json`) with `correlationId`, `genesysCorrelationId`, `genesysErrorCode`, and `Retry-After` on 429. |
| **Observability** | Passive `GenesysHealthIndicator` (zero upstream calls on probes), Micrometer counters/gauges (`genesys.oauth.token.*`, `genesys.ratelimit.*`, `cache.gets`), and Prometheus scrape endpoint at `/actuator/prometheus`. |

## Quick Start

### Option 1: Local Sandbox with WireMock (No Genesys Credentials Needed)

```bash
docker compose up --build
```

Then try the endpoints:

```bash
curl -s http://localhost:8080/api/v1/genesys/users | jq
curl -s http://localhost:8080/api/v1/genesys/queues | jq
curl -s http://localhost:8080/api/v1/genesys/divisions | jq
curl -s -X DELETE http://localhost:8080/api/v1/genesys/cache -i
curl -s http://localhost:8080/actuator/health | jq
curl -s http://localhost:8080/actuator/metrics/genesys.ratelimit.count | jq
```

### Option 2: Connect to a Real Genesys Cloud Organization

1. In Genesys Cloud, create an OAuth client (**Admin → Integrations → OAuth → Add Client**) using **Client Credentials** grant with the minimum required roles and divisions.
2. Copy `.env.example` to `.env` or export environment variables:

```bash
export GENESYS_REGION=mypurecloud.ie
export GENESYS_CLIENT_ID=<your-client-id>
export GENESYS_CLIENT_SECRET=<your-client-secret>
mvn spring-boot:run
```

## Running Tests

```bash
mvn -B verify
```

Includes unit tests for credential masking, Feign response rebuffering, and concurrent single-flight OAuth token caching, plus full Spring Boot + WireMock integration tests verifying caching, transparent 401 refresh, `inin-ratelimit-*` gauges, 429 `Retry-After` recovery, RFC 9457 error mapping, non-retry on 400/404, circuit-breaker fast-fail on 503, and passive Actuator health telemetry.

## Configuration Reference

| Property / Env Var | Default | Description |
| --- | --- | --- |
| `GENESYS_REGION` | `mypurecloud.ie` | Regional domain (e.g. `mypurecloud.com`, `mypurecloud.de`, `euw2.pure.cloud`) |
| `GENESYS_API_BASE_URL` | `https://api.<region>` | Optional override for WireMock or gateway (Apigee) |
| `GENESYS_AUTH_BASE_URL` | `https://login.<region>` | Optional override for OAuth token endpoint |
| `GENESYS_CLIENT_ID` | — | OAuth Client Credentials ID |
| `GENESYS_CLIENT_SECRET` | — | OAuth Client Credentials Secret |
| `GENESYS_OAUTH_REFRESH_BUFFER` | `PT5M` | Refresh token proactively this long before `expires_in` |
| `GENESYS_LOG_BODIES` | `true` (`false` in `prod`) | Include truncated, redacted payloads in `DEBUG` logs |
| `FEIGN_LOG_LEVEL` | `INFO` | Set to `DEBUG` for sanitized headers and payloads |

## Production Checklist

- Run with `SPRING_PROFILES_ACTIVE=prod` for ECS structured JSON logs and disabled body logging.
- Note on multi-pod scaling: Caffeine caches and the local `GenesysTokenService` are per-JVM. Across many replicas sharing a single OAuth client (default `1,000 RPM` per client-credentials token as of Dec 4, 2026; `3,000 RPM` org-level ceiling), move token storage and rate-limit state to a shared store (e.g., Redis) or use `spring-boot-starter-data-redis` for distributed caching while staying under Genesys's active token cap.
- If your org enables HIPAA compliance, Genesys applies a 15-minute idle timeout to OAuth tokens — lower `GENESYS_OAUTH_REFRESH_BUFFER` or rely on the transparent single 401 refresh.
- Keep `GenesysHealthIndicator` passive so readiness/liveness probes never consume API quota.
- Store `GENESYS_CLIENT_ID` and `GENESYS_CLIENT_SECRET` in a secrets manager (Vault, AWS Secrets Manager, GCP Secret Manager, or Kubernetes Secrets).

## License

MIT License — see [LICENSE](LICENSE).
