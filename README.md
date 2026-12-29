# Genesys Cloud Spring Boot Starter

Production-ready **multi-module Spring Boot 3.5 & Java 21 Starter** for integrating with **Genesys Cloud Platform APIs**: auto-configured OAuth 2.0 token caching (`GenesysTokenStore` SPI), 8 domain-split OpenFeign clients on Apache HttpClient 5, 10 isolated stampede-safe Caffeine caches, `inin-ratelimit-*` telemetry & cooldowns, read vs. write Resilience4j orchestration, credential-redacted logging, RFC 9457 `ProblemDetail` errors, passive Actuator health probes, and interactive OpenAPI 3 / Swagger UI docs.

- **Companion React Dashboard:** [ilkeratik/genesys-contact-history-dashboard](https://github.com/ilkeratik/genesys-contact-history-dashboard) — customizable drag-and-resize customer contact history & agent workspace backed directly by this API.

![Genesys Contact History Workspace](docs/screenshots/dashboard-workspace.png)

## OpenAPI / Swagger UI

The sample app includes `springdoc-openapi-starter-webmvc-ui:2.8.17` with annotated controllers and try-it-out enabled:

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI 3.1 JSON: `http://localhost:8080/v3/api-docs`

![Swagger UI OpenAPI Documentation](docs/screenshots/swagger-ui.png)

## Modules

| Module | Artifact | Purpose |
| --- | --- | --- |
| `genesys-cloud-spring-boot-starter` | `com.ilkeratik:genesys-cloud-spring-boot-starter` | Reusable **auto-configured library JAR** (not fat-jar repackaged) with `AutoConfiguration.imports` and generated `META-INF/spring-configuration-metadata.json`. |
| `genesys-cloud-sample-app` | `com.ilkeratik:genesys-cloud-sample-app` | Thin runnable Spring Boot 3.5 service (`@SpringBootApplication` only) with REST controllers, External CRM SPI (`ExternalCrmProvider`), `externalTag`-based Contact History BFF enrichment, OpenAPI 3 docs, CORS config, and WireMock integration tests. |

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

4. Inject any auto-configured service:
   - `GenesysUsersService` (users, search, presence, routing status, user queues, user skills)
   - `GenesysRoutingService` (queues, `listAllQueues()`, `getQueueByName()`, members, wrap-up codes, EWT, skills)
   - `GenesysOrganizationService` (organization metadata, divisions, `listAllDivisions()`)
   - `GenesysAnalyticsService` (conversation details query with typed `conversationFilters` — including `externalTag` — and `segmentFilters`, micro-cached queue observations)
   - `GenesysConversationsService` (conversation detail, recording metadata, write-safe `updateParticipantAttributes()` and `updateExternalTag()`)
   - `GenesysArchitectService` (Architect Data Tables & rows)
   - `GenesysExternalContactsService` (optional — kept in starter library for non-EU orgs allowed to store PII in Genesys)
   - `GenesysCacheAdminService` (evict all/cache/key + live Caffeine hit/miss/size stats)

## Multi-TTL Caching Strategy (10 Regions, `sync = true`)

| Cache Name | Default TTL | Max Size | Cached Endpoints |
| --- | --- | --- | --- |
| `genesys-organization` | `PT30M` | 10 | `GET /api/v2/organizations/me` |
| `genesys-divisions` | `PT15M` | 200 | Divisions list, `listAllDivisions()`, by ID |
| `genesys-routing-metadata` | `PT10M` | 1,000 | Routing skills & wrap-up codes |
| `genesys-queues` | `PT5M` | 1,000 | Queues list, `listAllQueues()`, by ID/name, queue wrap-up codes |
| `genesys-datatables` | `PT5M` | 1,000 | Architect Data Tables & rows |
| `genesys-users` | `PT2M` | 2,000 | Users list/by ID, user queues, user skills |
| `genesys-contacts` | `PT2M` | 2,000 | External Contacts search, profile, CRM notes (optional starter client) |
| `genesys-queue-members` | `PT1M` | 1,000 | Queue members |
| `genesys-user-presence` | `PT15S` | 2,000 | User presence & ACD routing status |
| `genesys-live-metrics` | `PT10S` | 500 | Queue EWT & queue observations |

## Sample App Endpoints

### External CRM & `externalTag` History (`/api/v1/customers` — EU Zero-PII-in-Genesys)

- `GET /api/v1/customers?q=` — searches customer profiles in `ExternalCrmProvider` (default `SandboxExternalCrmProvider`)
- `GET /api/v1/customers/{crmId}` — returns CRM profile and notes without touching Genesys External Contacts
- `GET /api/v1/customers/{crmId}/history?days=30&mediaType=&queueId=` — queries Genesys Analytics via `conversationFilters.externalTag = crmId` (1–31 day window) and enriches `queueId`, `userId`, and `wrapUpCode` via cached starter lookups

### Genesys Platform Ops & Telemetry (`/api/v1/genesys` — backend/ops tooling)

- **Users:** `GET /users`, `GET /users/{id}`, `POST /users/search`, `GET /users/{id}/presence`, `GET /users/{id}/routing-status`, `GET /users/{id}/queues`, `GET /users/{id}/skills`
- **Routing:** `GET /queues`, `GET /queues/all`, `GET /queues/by-name?name=...`, `GET /queues/{id}`, `GET /queues/{id}/members`, `GET /queues/{id}/wrapup-codes`, `GET /queues/{id}/ewt`, `GET /skills`, `GET /wrapup-codes`
- **Org & Ops:** `GET /organization`, `GET /divisions`, `GET /divisions/{id}`, `GET /conversations/{id}`, `GET /conversations/{id}/recordings`, `PATCH /conversations/{id}/participants/{pid}/attributes`, `PUT /conversations/{id}/tags`
- **Analytics:** `POST /analytics/conversations/query`, `POST /analytics/queues/observations`
- **Architect:** `GET /datatables`, `GET /datatables/{id}/rows`, `GET /datatables/{id}/rows/{rowId}`
- **Cache Admin:** `GET /cache/stats`, `DELETE /cache`, `DELETE /cache/{cacheName}`

## Quick Start & Testing

```bash
# Local WireMock sandbox (no Genesys credentials required)
docker compose up --build

# Run unit, auto-configuration, OpenAPI, Contact History, and WireMock integration tests
mvn -B verify
```

## License

MIT License — see [LICENSE](LICENSE).
