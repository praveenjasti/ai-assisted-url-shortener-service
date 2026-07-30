# System Architecture

## 1. High-Level Architecture

This service uses a layered Spring Boot architecture with PostgreSQL persistence and Redis-backed operational controls (validation, exception mapping, caching, distributed rate limiting, distributed idempotency, metrics, and health probes).

```mermaid
flowchart LR
    C[Client / Consumer] -->|HTTP| ALB[ALB / Ingress]
    ALB --> APP[Spring Boot App]
    APP --> CTRL[Controllers]
    CTRL --> SVC[Service Layer]
    SVC --> REPO[Spring Data JPA Repository]
    REPO --> DB[(PostgreSQL)]
    APP --> REDIS[(Redis)]
    APP --> CACHE[Spring Cache]
    CACHE --> REDIS
    APP --> METRICS[Actuator + Micrometer]
```

## 2. Request Lifecycle

### Create URL (`POST /api/v1/urls`)

```mermaid
sequenceDiagram
    participant Client
    participant Controller
    participant Idempotency
    participant Service
    participant Redis
    participant Repo
    participant DB

    Client->>Controller: POST create request
    Controller->>Idempotency: execute(key, payload)
    Idempotency->>Redis: acquire key lock / read cached response
    Idempotency->>Service: create(payload) [first request only]
    Service->>Repo: save(mapping)
    Repo->>DB: INSERT
    DB-->>Repo: persisted row
    Repo-->>Service: UrlMapping
    Service-->>Idempotency: CreateShortUrlResponse
    Idempotency->>Redis: store response + TTL
    Idempotency-->>Controller: cached/new response
    Controller-->>Client: 201 Created (+ Location header)
```

### Redirect (`GET /{shortCode}`)

1. Controller calls resolve service.
2. Service resolves active mapping via Redis-backed lookup cache and enforces expiry.
3. Service updates click count/last-access using atomic database update.
4. Controller returns HTTP 302 with `Location` header.

### Analytics (`GET /api/v1/urls/{shortCode}/analytics`)

1. Controller requests analytics.
2. Service resolves active mapping.
3. Analytics response is served with Redis-backed cache optimization.

## 3. Component Responsibilities

| Component | Responsibility |
|---|---|
| `UrlController` | Create, analytics, delete API contract |
| `RedirectController` | Redirect contract (`302`) |
| `DefaultUrlService` | Core business rules and transaction orchestration |
| `IdempotencyService` | Idempotent create behavior keyed by header |
| `UrlMappingRepository` | Persistence operations |
| `GlobalExceptionHandler` | Uniform error payloads |
| `CorrelationIdFilter` | Correlation ID propagation via MDC |
| `SecurityHeadersFilter` | HTTP security headers |
| `RateLimitingInterceptor` | Redis-backed per-client request limiting |

## 4. Package Structure

```text
com.schwab.assignment
├── config        # Spring configuration (cache, OpenAPI, web, security)
├── controller    # REST endpoints
├── dto           # Request/response contracts
├── entity        # JPA entities
├── exception     # Domain exceptions + global handler
├── repository    # Spring Data repositories
├── service       # Service contracts and implementations
└── web           # Filters and interceptors
```

## 5. Database Design

Primary table: `url_mappings`

| Column | Purpose |
|---|---|
| `id` | Primary key |
| `short_code` | Global unique short code |
| `original_url` | Destination URL |
| `created_at` | Creation time |
| `expiry_at` | Optional expiry |
| `last_accessed_at` | Last redirect time |
| `click_count` | Analytics counter |
| `active` | Soft-delete flag |
| `version` | Optimistic locking (retained for domain writes) |

Flyway migration baseline: `V1__Create_url_mappings.sql`.

## 6. Docker Deployment Model

```mermaid
flowchart LR
    D[Docker Compose] --> PG[(PostgreSQL Container)]
    D --> RD[(Redis Container)]
    D --> APP[Spring Boot Container]
    APP --> PG
    APP --> RD
```

- `Dockerfile` uses multi-stage build (Maven build image + JRE runtime image).
- Runtime profile: `docker`.

## 7. AWS ECS Deployment Model (Terraform)

```mermaid
flowchart TD
    Internet --> ALB[Application Load Balancer]
    ALB --> ECS[ECS Fargate Service]
    ECS --> RDS[(RDS PostgreSQL)]
    ECS --> CWL[CloudWatch Logs]
    ECS --> SM[Secrets Manager]
    ECR[ECR Repository] --> ECS
```

- Dev/prod environment separation.
- CPU/memory target-tracking autoscaling.
- Managed DB credential in Secrets Manager.

## 8. GitHub Actions Pipeline

```mermaid
flowchart LR
    PR[Push/PR] --> CI[CI Workflow]
    PR --> DKR[Docker Build + Trivy]
    PR --> CQL[CodeQL]
    TAG[Release Tag] --> REL[Release Workflow]
    REL --> ART[Release Artifacts + ECS Metadata]
```

## 9. Design Decisions and Trade-offs

1. **Layered architecture over over-abstraction**: faster onboarding and interview explainability.
2. **Soft delete**: preserves analytics/history but requires active-flag checks.
3. **Redis for cache/idempotency/rate limiting**: adds operational dependency but gives consistent multi-instance behavior.
4. **PostgreSQL + Flyway + JPA validate mode**: strong schema control and safer production evolution.
5. **Security filter chain with public/admin split**: public create/redirect, authenticated mutation/operations.
6. **Atomic redirect analytics updates**: redirect reliability is isolated from optimistic lock contention.

## 10. Current Production Readiness Summary

Strong areas:

- Validation and structured exception handling
- Transactional service boundaries
- Health/readiness/liveness probes
- Metrics and log correlation
- IaC and CI/CD scaffolding for enterprise deployment

Known deliberate scope boundaries:

- Basic auth is used for admin surfaces; federated identity/JWT can be added when needed
- ALB module currently models HTTP listener only (HTTPS can be added with ACM)
- Single NAT gateway (cost-optimized baseline over max-availability topology)
