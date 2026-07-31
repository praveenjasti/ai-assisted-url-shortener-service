# AI-Assisted URL Shortener Service

[![CI](https://github.com/praveenjasti/ai-assisted-url-shortener-service/actions/workflows/ci.yml/badge.svg)](https://github.com/praveenjasti/ai-assisted-url-shortener-service/actions/workflows/ci.yml)
[![Docker Build and Scan](https://github.com/praveenjasti/ai-assisted-url-shortener-service/actions/workflows/docker.yml/badge.svg)](https://github.com/praveenjasti/ai-assisted-url-shortener-service/actions/workflows/docker.yml)
[![CodeQL](https://github.com/praveenjasti/ai-assisted-url-shortener-service/actions/workflows/codeql.yml/badge.svg)](https://github.com/praveenjasti/ai-assisted-url-shortener-service/actions/workflows/codeql.yml)
[![Release](https://github.com/praveenjasti/ai-assisted-url-shortener-service/actions/workflows/release.yml/badge.svg)](https://github.com/praveenjasti/ai-assisted-url-shortener-service/actions/workflows/release.yml)
[![Java 21](https://img.shields.io/badge/Java-21-blue)](https://adoptium.net/)
[![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-brightgreen)](https://spring.io/projects/spring-boot)

Production-style URL shortener built with **Java 21** and **Spring Boot 3.5**, designed to demonstrate enterprise engineering practices: clean layering, defensive validation, resilient request handling, observability, and deployment readiness for Docker and AWS ECS.

## Project Overview

The service shortens long URLs, redirects traffic using short codes, captures analytics, and supports logical deletion. The implementation emphasizes production-grade quality and interview explainability over feature sprawl.

## Key Features

- Short URL creation with optional expiry
- HTTP redirect by short code
- Analytics retrieval (click count, timestamps, status)
- Logical delete (soft deactivation)
- Request validation and centralized error handling
- Optional Redis-backed idempotency for create requests (`Idempotency-Key` header)
- Redis-backed rate limiting
- Redis-backed URL lookup and analytics caching
- Correlation ID propagation and security headers
- Secured destructive and operational endpoints (Spring Security)
- Actuator health/readiness/liveness endpoints with restricted access
- Flyway migration-based schema management

## Technology Stack

| Area | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.5 |
| Build | Maven |
| Data | PostgreSQL |
| ORM | Spring Data JPA (Hibernate) |
| Migrations | Flyway |
| Caching / Distributed State | Redis |
| API Docs | SpringDoc OpenAPI / Swagger UI |
| Observability | Micrometer + Prometheus endpoint |
| Testing | JUnit 5, Mockito, Spring MVC Test, Testcontainers |
| Containers | Docker, Docker Compose |
| IaC | Terraform (modular, dev/prod) |
| CI/CD | GitHub Actions |

## Architecture Summary

The service follows a layered Spring architecture:

1. **Controller**: HTTP contract + validation boundary
2. **Service**: business rules, transaction control, idempotent behavior
3. **Repository**: persistence abstraction
4. **Database**: PostgreSQL with Flyway-managed schema
5. **Redis**: distributed cache + idempotency + rate-limit counters

See **[SystemArchitecture.md](SystemArchitecture.md)** for full diagrams and trade-offs.

## Project Structure

```text
.
├── src
│   ├── main
│   │   ├── java/com/schwab/assignment
│   │   │   ├── config
│   │   │   ├── controller
│   │   │   ├── dto
│   │   │   ├── entity
│   │   │   ├── exception
│   │   │   ├── repository
│   │   │   ├── service
│   │   │   └── web
│   │   └── resources
│   │       ├── application*.yml
│   │       └── db/migration
│   └── test
├── infrastructure/terraform
│   ├── modules
│   └── environments/{dev,prod}
├── .github/workflows
├── Dockerfile
└── docker-compose.yml
```

## Local Setup

### Prerequisites

- JDK 21
- Maven 3.9+
- PostgreSQL 16+ (or compatible)
- Redis 7+

### Run locally (PostgreSQL)

1. Create a database (example: `url_shortener`)
2. Export variables:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/url_shortener
export DB_USERNAME=postgres
export DB_PASSWORD=postgres
export REDIS_HOST=localhost
export REDIS_PORT=6379
export ADMIN_USERNAME=admin
export ADMIN_PASSWORD=changeit
```

3. Start app:

```bash
mvn spring-boot:run
```

Default profile is `local`.

## Docker Setup

### Build image

```bash
docker build -t url-shortener:local .
```

### Run container

```bash
docker run --rm -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=docker \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5432/urlshortener \
  -e DB_USERNAME=postgres \
  -e DB_PASSWORD=postgres \
  -e REDIS_HOST=host.docker.internal \
  -e REDIS_PORT=6379 \
  url-shortener:local
```

## Docker Compose

Starts PostgreSQL + Redis + application with profile `docker`:

```bash
docker compose up --build
```

App: `http://localhost:8080`  
PostgreSQL: `localhost:5432`  
Redis: `localhost:6379`

## Running with PostgreSQL

All profiles are PostgreSQL-based (no H2).  
Flyway runs automatically on startup (`spring.flyway.enabled=true`).
Redis powers cache/idempotency/rate-limit concerns in all runtime profiles.

## Security Model

- Public endpoints: `POST /api/v1/urls`, `GET /{shortCode}`
- Admin-authenticated endpoints: `DELETE /api/v1/urls/{shortCode}`, analytics APIs, and restricted Actuator endpoints
- Public Actuator endpoints: `GET /actuator/health/**`, `GET /actuator/info`
- Admin auth uses HTTP Basic via `ADMIN_USERNAME` / `ADMIN_PASSWORD`

## API Overview

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/v1/urls` | Create short URL |
| GET | `/{shortCode}` | Redirect to original URL |
| GET | `/api/v1/urls/{shortCode}/analytics` | Get analytics |
| DELETE | `/api/v1/urls/{shortCode}` | Logical delete |

### Example create request

```json
{
  "originalUrl": "https://www.schwab.com",
  "expiryDays": 30
}
```

### Idempotency behavior for create API

- If `Idempotency-Key` is provided, `POST /api/v1/urls` is idempotent for that key + payload.
- Same key + same payload returns the original create result.
- Same key + different payload returns `409 Conflict`.
- If the header is omitted, each create request can generate a new short URL.

## Swagger / OpenAPI

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

## Environment Variables

Core variables:

| Variable | Description | Example |
|---|---|---|
| `DB_URL` | JDBC URL | `jdbc:postgresql://localhost:5432/url_shortener` |
| `DB_USERNAME` | DB user | `postgres` |
| `DB_PASSWORD` | DB password | `postgres` |
| `SPRING_PROFILES_ACTIVE` | Active profile | `local`, `dev`, `prod`, `docker` |
| `REDIS_HOST` | Redis host | `localhost` |
| `REDIS_PORT` | Redis port | `6379` |
| `ADMIN_USERNAME` | Admin username for protected endpoints | `admin` |
| `ADMIN_PASSWORD` | Admin password for protected endpoints | `changeit` |
| `RATE_LIMIT_REQUESTS_PER_WINDOW` | Rate limit count | `120` |
| `RATE_LIMIT_WINDOW_SECONDS` | Rate limit window | `60` |
| `IDEMPOTENCY_TTL_SECONDS` | Idempotency key TTL | `900` |
| `IDEMPOTENCY_LOCK_SECONDS` | Idempotency lock TTL | `30` |
| `IDEMPOTENCY_WAIT_TIMEOUT_MILLIS` | Idempotency in-flight wait timeout | `5000` |
| `CACHE_ANALYTICS_TTL_SECONDS` | Analytics cache TTL | `30` |
| `CACHE_URL_LOOKUP_TTL_SECONDS` | Redirect lookup cache TTL | `60` |
| `CACHE_CLEAR_ON_STARTUP` | Clear Redis caches (`analytics`, `urls`) at app startup | `true` |

See `src/main/resources/application*.yml` for the full matrix.

## Flyway

- Migrations location: `src/main/resources/db/migration`
- Initial schema migration: `V1__Create_url_mappings.sql`
- JPA `ddl-auto` is set to `validate` for schema safety.

## GitHub Actions

Workflows:

- **CI** (`ci.yml`): build, test, JUnit/JaCoCo artifacts
- **Docker Build and Scan** (`docker.yml`): image build + Trivy + SARIF upload
- **CodeQL** (`codeql.yml`): code security analysis
- **Release** (`release.yml`): test, package, release artifacts, ECS metadata artifact

## Terraform

Terraform lives under `infrastructure/terraform` and includes:

- Reusable modules: network, security, ecr, alb, rds, ecs_service, app_stack
- Environment stacks: `dev` and `prod`
- S3 backend support with DynamoDB locking (`backend.hcl.example`)

See **[infrastructure/terraform/README.md](infrastructure/terraform/README.md)**.

## AWS ECS Deployment Overview

Infrastructure provisions:

- VPC, public/private subnets, IGW, NAT
- ALB + target group + health checks
- ECS cluster/service/task definition on Fargate
- ECR repository
- RDS PostgreSQL with managed master password in Secrets Manager
- CloudWatch logs
- ECS auto scaling on CPU and memory

Release workflow emits ECS deployment metadata artifact to support future deployment automation.

## Testing

Test layers:

- Unit tests (service logic)
- MVC tests (controller contract + error mapping)
- Integration/E2E tests (tagged `integration`) using PostgreSQL + Redis Testcontainers

Run tests:

```bash
mvn clean test
```

Run full suite (includes integration/E2E in Failsafe `integration-test/verify`):

```bash
mvn clean verify
```

`mvn test` does not require Docker. Docker is required for integration/E2E tests run during `verify`.

## Screenshots (Placeholders)

Add screenshots before external sharing:

- `docs/screenshots/swagger-ui.png`
- `docs/screenshots/create-url-response.png`
- `docs/screenshots/analytics-response.png`
- `docs/screenshots/github-actions-pipeline.png`

## Future Enhancements

- HTTPS-only ALB listener with ACM + redirect
- Asynchronous analytics event pipeline
- Multi-region disaster recovery strategy
