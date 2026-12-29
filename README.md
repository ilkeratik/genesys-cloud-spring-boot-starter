# Genesys Cloud Spring Boot Starter

**DDD / Hexagonal multi-module Spring Boot 3.5 & Java 21 repository** separating a reusable transport starter from a bounded-context BFF sample application:

1. **`genesys-cloud-spring-boot-starter`** *(Anti-Corruption Layer)* — non-web, uncached library JAR handling Genesys Cloud protocol concerns: OAuth 2.0 single-flight caching (`GenesysTokenStore` SPI), 8 domain-split OpenFeign clients on Apache HttpClient 5, `inin-ratelimit-*` tracking and cooldowns, read vs. write Resilience4j orchestration, fluent analytics query builders, `GenesysInterval`, credential-redacted logging, `GenesysCorrelation` constants, and passive Actuator health probes.
2. **`genesys-cloud-sample-app`** *(DDD Bounded Context / BFF)* — owns business rules, domain ports (`ExternalCrmPort`, `InteractionHistoryPort`, `RoutingDirectoryPort`), EU/GDPR zero-PII-in-Genesys `externalTag` correlation, **application-layer multi-TTL Caffeine caching** (`app.cache.*`, `CachedGenesysDirectory`), inbound HTTP adapters, RFC 9457 `ProblemDetail` translation, correlation filter, CORS, and OpenAPI 3.1 / Swagger UI.

- **Companion React Agent Dashboard:** [ilkeratik/genesys-contact-history-dashboard](https://github.com/ilkeratik/genesys-contact-history-dashboard) — customizable 5-widget agent workspace backed by `/api/v1/customers` and `/api/v1/genesys`.

![Agent Workspace — Agent Focus](docs/screenshots/dashboard-workspace.png)

![Agent Workspace — Supervisor View](docs/screenshots/dashboard-supervisor.png)

## DDD / Hexagonal Architecture

```text
+----------------------------------------------------------------------+
|  genesys-cloud-sample-app  (Bounded Context / BFF)                   |
|                                                                      |
|  infrastructure/web          application              domain         |
|  - CustomerHistoryController -> CustomerHistoryUseCase -> model/*    |
|  - GenesysRoutingController                             -> port/*    |
|  - GenesysUsersController        - ExternalCrmPort                   |
|  - GenesysOperationsController   - InteractionHistoryPort            |
|  - CorrelationAndAuditFilter     - RoutingDirectoryPort              |
|  - GenesysProblemDetailAdvice          ^                             |
|  - OpenApiConfig / CorsConfig          | (inward dependency rule)    |
|                                        |                             |
|  infrastructure/crm     infrastructure/cache   infrastructure/genesys|
|  - SandboxExternalCrm   - AppCacheConfig (9x)  - InteractionHistory  |
|    Adapter (read+write) - CachedGenesysDir     Adapter (externalTag) |
|                         - CacheAdminService    - RoutingDirectory    |
|                                                  Adapter (uses cache)|
+------------------------------------+---------------------------------+
                                     | calls uncached gateways
                                     v
+----------------------------------------------------------------------+
|  genesys-cloud-spring-boot-starter  (Non-Web, Uncached ACL)          |
|  - 3 @AutoConfiguration classes (Core, Resilience, Actuator)         |
|  - OAuth 2.0 + GenesysTokenStore SPI (single-flight ReentrantLock)   |
|  - GenesysResilientExecutor (executeRead vs. executeWrite)           |
|  - 8 OpenFeign clients + HttpClient 5 + SanitizingFeignLogger        |
|  - Fluent query builders, GenesysInterval, bounded pagination        |
|  - inin-ratelimit-* tracking, sealed exceptions, URL normalization   |
+----------------------------------------------------------------------+
```

## Module Responsibilities

- **`genesys-cloud-spring-boot-starter`** provides protocol safety and transport primitives without embedded Tomcat, servlet filters, or Caffeine dependencies, so web apps, Kafka consumers, batch jobs, and CLI tools can reuse it directly.
- **`genesys-cloud-sample-app`** owns domain models, caching freshness policies (`app.cache.*`), CRM adapters, and HTTP/MVC adapters. `DddArchitectureTest` enforces inward dependency rules on every build.
- **Swap cache or CRM implementations in the host app:** Replace `SandboxExternalCrmAdapter` (`@Fallback`) with a real `ExternalCrmPort` bean, or swap Caffeine for Redis inside `AppCacheConfig`, without modifying the starter library.

## Quick Start (Docker Compose)

Both containers ship with readiness healthchecks; `app` waits until `wiremock` is healthy:

```bash
cp .env.example .env
docker compose up --build
```

- API base URL: `http://localhost:8080`
- Readiness probe: `http://localhost:8080/actuator/health/readiness`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI 3.1 JSON: `http://localhost:8080/v3/api-docs`

![Swagger UI OpenAPI Documentation](docs/screenshots/swagger-ui.png)

## Using the Starter in Another Spring Boot App

1. Install locally:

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

Trailing slashes on `genesys.api-base-url` and `genesys.auth-base-url` are normalized automatically.

4. Build analytics and queue observation queries with the typed fluent builders and `GenesysInterval`:

```java
String interval = GenesysInterval.lastDays(30, clock);

ConversationDetailsQueryRequest historyQuery = ConversationDetailsQueryRequest.builder(interval)
        .externalTag("CRM-10482")   // placed in conversationFilters
        .mediaType("voice")         // placed in segmentFilters
        .queueId("q-2002")          // placed in segmentFilters
        .page(1, 50)
        .build();

QueueObservationQueryRequest queueQuery =
        QueueObservationQueryRequest.forQueues(List.of("q-2001", "q-2002"));
```

5. Inject any auto-configured **uncached** gateway service:
   - `GenesysUsersService` (users, search, presence, routing status, user queues, user skills)
   - `GenesysRoutingService` (queues, `listAllQueues()`, `getQueueByName()`, members, wrap-up codes, EWT, skills)
   - `GenesysOrganizationService` (organization metadata, divisions, `listAllDivisions()`)
   - `GenesysAnalyticsService` (conversation details query, queue observations)
   - `GenesysConversationsService` (conversation detail, recording metadata, write-safe `updateParticipantAttributes()` and `updateExternalTag()`)
   - `GenesysArchitectService` (Architect Data Tables & rows)
   - `GenesysExternalContactsService` (optional — for orgs storing contacts inside Genesys)

## Sample App Multi-TTL Caching (`app.cache.*`, 9 Regions, `sync = true`)

Configured in `genesys-cloud-sample-app` via `AppCacheConfig` and `CachedGenesysDirectory` (`GenesysRoutingDirectoryAdapter` injects `CachedGenesysDirectory` so every call crosses the Spring AOP `@Cacheable` proxy):

| Cache Name | Default TTL | Max Size | Wrapped Reads |
| --- | --- | --- | --- |
| `genesys-organization` | `PT30M` | 10 | `getOrganization()` |
| `genesys-divisions` | `PT15M` | 200 | Divisions list & by ID |
| `genesys-routing-metadata` | `PT10M` | 1,000 | Routing skills & wrap-up codes |
| `genesys-queues` | `PT5M` | 1,000 | Queues list, `listAllQueues()`, by ID/name, queue wrap-up codes |
| `genesys-datatables` | `PT5M` | 1,000 | Architect Data Tables & rows |
| `genesys-users` | `PT2M` | 2,000 | Users list/by ID, user queues, user skills |
| `genesys-queue-members` | `PT1M` | 1,000 | Queue members |
| `genesys-user-presence` | `PT15S` | 2,000 | User presence & ACD routing status |
| `genesys-live-metrics` | `PT10S` | 500 | Queue EWT & queue observations |

## Sample App Endpoints

### External CRM & `externalTag` History (`/api/v1/customers`)

- `GET /api/v1/customers?q=` — searches customer profiles via `ExternalCrmPort`
- `GET /api/v1/customers/{crmId}` — returns CRM profile and notes (zero calls to Genesys External Contacts)
- `POST /api/v1/customers/{crmId}/notes` — adds a validated CRM note (`201 Created`, persisted via `ExternalCrmPort` only)
- `GET /api/v1/customers/{crmId}/history?days=30&mediaType=&queueId=` — queries Genesys Analytics via `conversationFilters.externalTag = crmId` (1–31 day window), applies defensive channel/queue normalization, and enriches IDs via `RoutingDirectoryPort`

### Genesys Operations & Cache Admin (`/api/v1/genesys`)

- `GET /organization`, `GET /divisions`, `GET /divisions/{id}`
- `GET /users`, `GET /users/{id}`, `/presence`, `/routing-status`, `/queues`, `/skills`
- `GET /queues`, `GET /queues/all`, `GET /queues/{id}/ewt`, `GET /wrapupcodes`, `GET /routing/skills`
- `GET /conversations/{id}`, `GET /conversations/{id}/recordings`
- `PATCH /conversations/{id}/participants/{participantId}/attributes` *(write-safe: retries HTTP 429 only)*
- `PUT /conversations/{id}/tags` *(sets opaque `externalTag`; retries HTTP 429 only)*
- `POST /analytics/conversations/query`, `POST /analytics/queues/observations`
- `GET /datatables`, `GET /datatables/{id}/rows`, `GET /datatables/{id}/rows/{rowId}`
- `GET /cache/stats`, `DELETE /cache`, `DELETE /cache/{cacheName}`

## Verification

```bash
mvn -B verify
```

Includes:
- **Starter unit & contract tests:** non-web `ApplicationContextRunner` verification, `GenesysTokenServiceTest`, `GenesysResilientExecutorTest`, `GenesysPaginationTest`, `SensitiveDataMaskerTest`, `SanitizingFeignLoggerTest`, and `GenesysQueryBuildersTest`.
- **Sample app tests (16/16):**
  - `DddArchitectureTest` (2 tests) — enforces pure Java `domain/` and framework-boundary `application/` imports.
  - `CustomerHistoryUseCaseTest` (3 tests) — pure unit tests with zero Spring or WireMock.
  - `GenesysSampleIntegrationTest` (11 tests) — full WireMock suite covering `externalTag` filtering, CRM notes persistence without Genesys calls, malformed JSON RFC 9457 `400` responses, caching/eviction, 401/429/503 resilience, and circuit-breaker fast-fail.

## License

MIT — see [LICENSE](LICENSE).
