# Genesys Cloud Spring Boot Starter

**DDD / Hexagonal multi-module Spring Boot 3.5 & Java 21 repository** demonstrating clean separation of concerns:

1. **`genesys-cloud-spring-boot-starter`** *(Anti-Corruption Layer / Transport Gateway)* — lean, **non-web, uncached** library JAR handling Genesys protocol concerns only: OAuth 2.0 single-flight caching (`GenesysTokenStore` SPI), 8 domain-split OpenFeign clients on Apache HttpClient 5, `inin-ratelimit-*` tracking & cooldowns, read vs. write Resilience4j orchestration, credential-redacted logging, `GenesysCorrelation` constants, and passive Actuator health probes. **Zero Tomcat, zero Caffeine, zero `CacheManager`.**
2. **`genesys-cloud-sample-app`** *(DDD Bounded Context / BFF)* — owns business rules, domain ports (`ExternalCrmPort`, `InteractionHistoryPort`, `RoutingDirectoryPort`), EU/GDPR zero-PII-in-Genesys `externalTag` correlation, **application-layer multi-TTL Caffeine caching** (`app.cache.*`, `CachedGenesysDirectory`), inbound HTTP adapters, RFC 9457 `ProblemDetail` advice, correlation filter, CORS, and OpenAPI 3 / Swagger UI.

- **Companion React Agent Dashboard:** [ilkeratik/genesys-contact-history-dashboard](https://github.com/ilkeratik/genesys-contact-history-dashboard) — clean 5-widget drag-and-resize agent desktop backed directly by `/api/v1/customers` and `/api/v1/genesys`.

![Genesys Contact History Workspace](docs/screenshots/dashboard-workspace.png)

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
|    Adapter                - CachedGenesysDir     Adapter (externalTag|
|                           - CacheAdminService  - RoutingDirectory    |
|                                                  Adapter (uses cache)|
+------------------------------------+---------------------------------+
                                     | calls uncached gateways
                                     v
+----------------------------------------------------------------------+
|  genesys-cloud-spring-boot-starter  (Pure ACL — No Web / No Cache)   |
|  - 3 @AutoConfiguration classes (Core, Resilience, Actuator)         |
|  - OAuth 2.0 + GenesysTokenStore SPI (single-flight ReentrantLock)   |
|  - GenesysResilientExecutor (executeRead vs. executeWrite)           |
|  - 8 OpenFeign clients + HttpClient 5 + SanitizingFeignLogger        |
|  - inin-ratelimit-* tracking, bounded pagination, sealed exceptions  |
+----------------------------------------------------------------------+
```

## Why Keep Business Caching & Web MVC Out of the Starter?

- **Freshness is a domain policy:** A real-time routing worker cannot accept 2-minute-stale queues or pod-local Caffeine; a contact-history BFF can. Keeping caching in `app.cache.*` lets each consumer choose Caffeine, Redis, or no cache at all.
- **Non-web consumers work out of the box:** Kafka workers, batch jobs, and CLI tools can depend on `genesys-cloud-spring-boot-starter` without pulling in embedded Tomcat, servlet filters, or `@RestControllerAdvice`.
- **Protocol safety stays centralized:** OAuth 2.0 token reuse, rate-limit tracking, redacted logging, and write-safe retries (`executeWrite` retries HTTP 429 only) remain in the starter so every consumer gets them automatically.

## OpenAPI / Swagger UI (Dev / Ops Tooling)

Served by `genesys-cloud-sample-app` (`springdoc-openapi-starter-webmvc-ui:2.8.17`):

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

4. Inject any auto-configured **uncached** gateway service (wrap with your own caching layer if needed):
   - `GenesysUsersService` (users, search, presence, routing status, user queues, user skills)
   - `GenesysRoutingService` (queues, `listAllQueues()`, `getQueueByName()`, members, wrap-up codes, EWT, skills)
   - `GenesysOrganizationService` (organization metadata, divisions, `listAllDivisions()`)
   - `GenesysAnalyticsService` (conversation details query with typed `conversationFilters` — including `externalTag` — and `segmentFilters`, queue observations)
   - `GenesysConversationsService` (conversation detail, recording metadata, write-safe `updateParticipantAttributes()` and `updateExternalTag()`)
   - `GenesysArchitectService` (Architect Data Tables & rows)
   - `GenesysExternalContactsService` (optional — for non-EU orgs permitted to store PII in Genesys)

## Sample App Multi-TTL Caching (`app.cache.*`, 9 Regions, `sync = true`)

Configured in `genesys-cloud-sample-app` via `AppCacheConfig` and `CachedGenesysDirectory` (`GenesysRoutingDirectoryAdapter` injects `CachedGenesysDirectory` to prevent Spring AOP self-invocation bypass):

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

### External CRM & `externalTag` History (`/api/v1/customers` — EU Zero-PII-in-Genesys)

- `GET /api/v1/customers?q=` — searches customer profiles via `ExternalCrmPort` (default `SandboxExternalCrmAdapter`)
- `GET /api/v1/customers/{crmId}` — returns CRM profile and notes without touching Genesys External Contacts
- `GET /api/v1/customers/{crmId}/history?days=30&mediaType=&queueId=` — queries Genesys Analytics via `conversationFilters.externalTag = crmId` (1–31 day window) and enriches names via `RoutingDirectoryPort`

### Genesys Platform Ops & App Cache Admin (`/api/v1/genesys` — backend/ops tooling)

- **Users:** `GET /users`, `GET /users/{id}`, `POST /users/search`, `GET /users/{id}/presence`, `GET /users/{id}/routing-status`, `GET /users/{id}/queues`, `GET /users/{id}/skills`
- **Routing:** `GET /queues`, `GET /queues/all`, `GET /queues/by-name?name=...`, `GET /queues/{id}`, `GET /queues/{id}/members`, `GET /queues/{id}/wrapup-codes`, `GET /queues/{id}/ewt`, `GET /skills`, `GET /wrapup-codes`
- **Org & Ops:** `GET /organization`, `GET /divisions`, `GET /divisions/{id}`, `GET /conversations/{id}`, `GET /conversations/{id}/recordings`, `PATCH /conversations/{id}/participants/{pid}/attributes`, `PUT /conversations/{id}/tags`
- **Analytics:** `POST /analytics/conversations/query`, `POST /analytics/queues/observations`
- **Architect:** `GET /datatables`, `GET /datatables/{id}/rows`, `GET /datatables/{id}/rows/{rowId}`
- **Cache Admin (App):** `GET /cache/stats`, `DELETE /cache`, `DELETE /cache/{cacheName}`

## Quick Start & Testing

```bash
# Local WireMock sandbox (no Genesys credentials required)
docker compose up --build

# Run starter ACL contract tests (non-web), pure domain use-case unit tests, and WireMock integration tests
mvn -B verify
```

## License

MIT License — see [LICENSE](LICENSE).
