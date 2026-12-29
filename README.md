# Genesys Cloud Spring Boot Starter

Production-ready **multi-module Spring Boot 3.5 & Java 21 Starter** for integrating with **Genesys Cloud Platform APIs**. Drop the starter library into any Spring Boot microservice and immediately get auto-configured OAuth 2.0 token caching (with a pluggable `GenesysTokenStore` SPI), domain-split OpenFeign clients on Apache HttpClient 5, isolated stampede-safe Caffeine caching across 9 domains, `inin-ratelimit-*` telemetry & cooldowns, read vs. write Resilience4j orchestration, credential-redacted logging, RFC 9457 `ProblemDetail` errors, passive Actuator health probes, and IDE config metadata.

## Modules

| Module | Artifact | Purpose |
| --- | --- | --- |
| `genesys-cloud-spring-boot-starter` | `com.ilkeratik:genesys-cloud-spring-boot-starter` | Reusable **auto-configured library JAR** (not fat-jar repackaged). Optional Actuator & Micrometer support, `AutoConfiguration.imports`, and generated `META-INF/spring-configuration-metadata.json`. |
| `genesys-cloud-sample-app` | `com.ilkeratik:genesys-cloud-sample-app` | Thin runnable Spring Boot 3.5 sample service (`@SpringBootApplication` only — zero manual `@EnableFeignClients` or `@EnableCaching`) with modular REST controllers and full WireMock integration tests. |

## Using the Starter in Another Spring Boot App

1. Install locally (or publish to your artifact registry):

```bash
mvn -B -pl genesys-cloud-spring-boot-starter -am install
```

2. Add the dependency:

```xml
<dependency>
    <groupId>com.ilkeratik</groupId>
    <artifactId>genesys-cloud-spring-boot-starter</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

3. Configure credentials in `application.yml`:

```yaml
genesys:
  region: mypurecloud.ie
  oauth:
    client-id: ${GENESYS_CLIENT_ID}
    client-secret: ${GENESYS_CLIENT_SECRET}
```

4. Inject any auto-configured service directly:
   - `GenesysUsersService` (users, search, presence, routing status, user queues, user skills)
   - `GenesysRoutingService` (queues, auto-paginated `listAllQueues()`, `getQueueByName()`, members, wrap-up codes, EWT, skills)
   - `GenesysOrganizationService` (organization metadata, divisions, `listAllDivisions()`)
   - `GenesysAnalyticsService` (conversation details query, micro-cached queue observations)
   - `GenesysConversationsService` (get conversation, write-safe `updateParticipantAttributes()`)
   - `GenesysArchitectService` (Architect Data Tables & rows)
   - `GenesysCacheAdminService` (evict all/cache/key + live Caffeine hit/miss/size stats)

5. **Optional extensions & opt-outs:**
   - Provide your own `@Bean GenesysTokenStore` (e.g. Redis-backed) to share a single OAuth token across replicas.
   - Disable the entire starter with `genesys.enabled=false`.
   - Disable servlet filters or global advice with `genesys.web.correlation-filter-enabled=false` or `genesys.web.problem-details-enabled=false`.
   - Disable passive Actuator health probe with `genesys.health.enabled=false`.
   - Define your own `CacheManager` freely — the starter's `genesysCacheManager` sets `autowireCandidate = false` so it never collides with host-app caching.

## Multi-TTL Caching Strategy (Stampede-Safe `sync = true`)

| Cache Name | Default TTL | Max Size | Cached Endpoints |
| --- | --- | --- | --- |
| `genesys-organization` | `PT30M` | 10 | `GET /api/v2/organizations/me` |
| `genesys-divisions` | `PT15M` | 200 | Divisions list, `listAllDivisions()`, by ID |
| `genesys-routing-metadata` | `PT10M` | 1,000 | Routing skills & wrap-up codes |
| `genesys-queues` | `PT5M` | 1,000 | Queues list, `listAllQueues()`, by ID/name, queue wrap-up codes |
| `genesys-datatables` | `PT5M` | 1,000 | Architect Data Tables & rows |
| `genesys-users` | `PT2M` | 2,000 | Users list/by ID, user queues, user skills |
| `genesys-queue-members` | `PT1M` | 1,000 | Queue members |
| `genesys-user-presence` | `PT15S` | 2,000 | User presence & ACD routing status |
| `genesys-live-metrics` | `PT10S` | 500 | Queue EWT & queue observations |

## Architecture Highlights

- **Domain-Split Feign Clients:** `GenesysAuthClient`, `GenesysUsersClient`, `GenesysRoutingClient`, `GenesysOrganizationClient`, `GenesysAnalyticsClient`, `GenesysConversationsClient`, and `GenesysArchitectClient` each specify a unique `contextId` and share isolated non-`@Configuration` setup (`Retryer.NEVER_RETRY` + `HttpClientBuilder::disableAutomaticRetries`).
- **Read vs. Write Resilience:** `GenesysResilientExecutor` exposes `executeRead(...)` (retries `429`, `5xx`, `IOException`) and `executeWrite(...)` (retries `429` **only** — never blindly retries non-idempotent `5xx`/timeouts!).
- **Sealed Java 21 Exception Hierarchy:** `sealed class GenesysApiException` enables exhaustive pattern matching in `GenesysProblemDetailAdvice`.
- **Bounded Auto-Pagination:** `GenesysPagination.fetchAll(...)` caps pagination with `genesys.pagination.max-pages` (default `20`) to protect API quota.
- **Secret Hygiene:** `SensitiveDataMasker` redacts auth headers, JSON/form secrets, and inline `Bearer <token>` values in error messages and logs.
- **BOM Alignment:** `resilience4j-bom:2.3.0` is imported **before** `spring-cloud-dependencies:2025.0.3` in the parent POM to prevent split transitive versions (`RxJava3FallbackDecorator`).

## Sample App Endpoints (`/api/v1/genesys`)

- **Users:** `GET /users`, `GET /users/{id}`, `POST /users/search`, `GET /users/{id}/presence`, `GET /users/{id}/routing-status`, `GET /users/{id}/queues`, `GET /users/{id}/skills`
- **Routing:** `GET /queues`, `GET /queues/all`, `GET /queues/by-name?name=...`, `GET /queues/{id}`, `GET /queues/{id}/members`, `GET /queues/{id}/wrapup-codes`, `GET /queues/{id}/ewt`, `GET /skills`, `GET /wrapup-codes`
- **Org & Ops:** `GET /organization`, `GET /divisions`, `GET /divisions/{id}`, `GET /conversations/{id}`, `PATCH /conversations/{id}/participants/{pid}/attributes`
- **Analytics:** `POST /analytics/conversations/query`, `POST /analytics/queues/observations`
- **Architect:** `GET /datatables`, `GET /datatables/{id}/rows`, `GET /datatables/{id}/rows/{rowId}`
- **Cache Admin:** `GET /cache/stats`, `DELETE /cache`, `DELETE /cache/{cacheName}`

## Quick Start & Testing

```bash
# Local WireMock sandbox (no Genesys credentials required)
docker compose up --build

# Build and run all unit, auto-configuration, and WireMock integration tests
mvn -B verify
```

## License

MIT License — see [LICENSE](LICENSE).
