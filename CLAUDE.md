# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

`hometax-be` is a Spring Boot 4.0.5 backend for a Korean tax management service (국세청 홈택스). It uses session-based authentication, PostgreSQL, and Spring Data JPA. The project is in early development — foundation is set up but API endpoints are not yet implemented.

- **Base package:** `com.hometax.hometax_be`
- **API base URL:** `/api/v1`
- **Java:** 21, **Build:** Gradle 9.4.1

## Commands

```bash
# Local development (requires local PostgreSQL — see docs/db.md for setup)
./gradlew bootRun             # Run the app

# Build & test
./gradlew build
./gradlew test
./gradlew test --tests "com.hometax.ClassName.methodName"  # Single test

# Docker (app container only — connects to host's local PostgreSQL)
docker-compose up             # Run app container
```

> DB is **not** containerized. Each developer runs their own local PostgreSQL.
> `application.properties` points to `localhost:5432`. When running via `docker-compose`, the app container connects to the host via `host.docker.internal:5432`.
> See `docs/db.md` for initial DB setup steps (create database, ENUM types).

## Architecture

### Layer Structure (to be built out)

The expected package structure follows standard Spring layering:
```
com.hometax.hometax_be/
├── controller/      # @RestController — maps to /api/v1/* routes
├── service/         # Business logic
├── repository/      # Spring Data JPA repositories
├── entity/          # JPA @Entity classes (mapped to PostgreSQL tables)
├── dto/             # Request/Response DTOs
│   └── ApiResponse.java  # Generic wrapper — use for all responses
└── HometaxBeApplication.java
```

### Response Convention

**All endpoints must use `ApiResponse<T>`** — never return raw objects:

```java
// Success
return ResponseEntity.ok(ApiResponse.success(data));

// Error
return ResponseEntity.badRequest().body(ApiResponse.error("오류 메시지"));
```

JSON shape:
```json
{ "success": true,  "data": { ... }, "message": null }
{ "success": false, "data": null,    "message": "오류 메시지" }
```

### Authentication

Session-based via Spring Session JDBC. Sessions are stored in PostgreSQL (tables auto-created by Spring Session). After login, all protected routes use the session cookie.

### Database

PostgreSQL with Hibernate DDL auto=`update`. Custom ENUM types defined in `docs/db.md` must be created manually via SQL before Hibernate can use them (Hibernate cannot create PostgreSQL custom ENUMs). Key ENUMs:

```sql
badge_variant, payment_type, invoice_type, invoice_direction, step_status, incentive_type
```

All tables use `BIGSERIAL` PKs and `created_at`/`updated_at` audit columns. See `docs/db.md` for full schema and `docs/api.md` for all API specifications.

### API Modules

| Module | Path prefix | Description |
|--------|-------------|-------------|
| Auth | `/api/v1/auth` | Login, logout, session extend, current user |
| Profile | `/api/v1/profile` | User info, password, notification settings |
| Dashboard | `/api/v1/dashboard` | Summary cards, recent notices |
| Inquiry | `/api/v1/inquiry` | Issuance history, certificate issuance |
| Payment | `/api/v1/payment` | Schedule, history, pay |
| Adjustment | `/api/v1/adjustment` | Year-end settlement, incentive applications |
| Business | `/api/v1/business` | Tax invoices (issued/received) |
| Notice | `/api/v1/notices` | Announcements list and detail |

### Data Types

- **Amounts:** `Long` (원 단위)
- **Dates:** `String "YYYY-MM-DD"`
- **Datetimes:** `String ISO 8601 "YYYY-MM-DDTHH:mm:ss"`
- **Paginated lists:** wrap in `{ content, totalElements, totalPages, currentPage }`
