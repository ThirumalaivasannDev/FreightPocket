# ShipShare (FreightPocket)

**ShipShare** is a full-stack container space (LCL / CBM) booking web application for small exporters and shipping consolidators. Providers list available cubic meter (CBM) space in partially filled containers, and exporters search, inspect, and book space with transactional capacity protection.

---

## Table of Contents

- [Features by Phase](#features-by-phase)
- [Tech Stack](#tech-stack)
- [Architecture & Package Structure](#architecture--package-structure)
- [Database Schema](#database-schema)
- [Core Business Rules](#core-business-rules)
- [Security Design](#security-design)
- [Endpoint Reference](#endpoint-reference)
- [Getting Started](#getting-started)
- [Running Tests](#running-tests)
- [Additional Documentation](#additional-documentation)
- [Roadmap (Upcoming Phases)](#roadmap-upcoming-phases)

---

## Features by Phase

| Phase | Module | Status | Highlights |
| --- | --- | --- | --- |
| Phase 0–1 | Setup & Data Model | Done | `User`, `Container`, `Booking` entities, enums, repositories, PostgreSQL integration, `@Version` optimistic locking |
| Phase 2 | Auth & Security | Done | Registration, BCrypt password hashing, email normalization, form login, CSRF-protected logout, role-based access |
| Phase 3 | Provider Container CRUD | Done | Create/list/edit/deactivate/delete containers, IDOR ownership checks, capacity recalculation formula, PRG flash messages |
| Phase 4 | Exporter Search & Details | Done | Dynamic JPA Specifications, `@EntityGraph` (no N+1), sort whitelist, 5/page pagination preserving filters, details progress bar |
| Phase 5 | Booking Engine | Done | Transactional booking creation, price snapshot, duplicate open-booking guard, status state machine, optimistic locking |
| Phase 6 | Global Error Handling & Email | Planned | `@ControllerAdvice`, custom error pages, email notifications |
| Phase 7 | UI Layout & Navbar | Planned | Shared Thymeleaf layout/fragments and responsive navigation |
| Phase 8 | Full Test Suite & Polish | Planned | Concurrency integration tests, broader MVC & service coverage |

---

## Tech Stack

- **Language & Framework:** Java 17, Spring Boot 3.4.5
- **Web & Views:** Spring Web MVC, Thymeleaf, `thymeleaf-extras-springsecurity6`, Bootstrap 5.3.3
- **Persistence:** Spring Data JPA / Hibernate 6, PostgreSQL
- **Security:** Spring Security 6 (session-based form login, BCrypt, CSRF enabled)
- **Validation & Boilerplate:** Jakarta Bean Validation, Lombok
- **Build & Test:** Maven, JUnit 5, Mockito, Spring Boot Test (`@DataJpaTest`, `@WebMvcTest`), Spring Security Test

---

## Architecture & Package Structure

Requests follow a strict unidirectional layered architecture:

```text
Browser ──► Spring Security Filter ──► Controller ──► Service ──► Repository ──► PostgreSQL
                                           ▲             │
                                           └─── DTOs ────┘
```

- **Controllers** handle HTTP binding, validation, redirects, and flash messages (no business logic).
- **Services** enforce ownership, capacity math, sorting whitelists, status transitions, and `@Transactional` boundaries.
- **Repositories** use derived queries, JPA Specifications, and `@EntityGraph` to avoid N+1 queries.
- **DTOs** isolate forms and views from JPA entities (prevents mass assignment and lazy-loading issues).

```text
src/main/java/com/shipshare/
├── ShipShareApplication.java
├── controller/
│   ├── AuthController.java              # /login, /register
│   ├── HomeController.java              # /, /access-denied
│   ├── ProviderDashboardController.java # /provider/dashboard
│   ├── ProviderContainerController.java # /provider/containers/**
│   ├── ProviderBookingController.java   # /provider/bookings/**
│   ├── ExporterDashboardController.java # /exporter/dashboard
│   ├── ExporterContainerController.java # /exporter/containers/**
│   └── ExporterBookingController.java   # /exporter/containers/{id}/book, /exporter/bookings/**
├── dto/
│   ├── RegisterDto.java
│   ├── ContainerFormDto.java
│   ├── ContainerViewDto.java
│   ├── ContainerSearchDto.java
│   ├── ContainerSearchResultDto.java
│   ├── ContainerDetailsDto.java
│   ├── BookingFormDto.java
│   └── BookingViewDto.java
├── entity/
│   ├── User.java
│   ├── Container.java
│   └── Booking.java
├── enums/
│   ├── Role.java                        # EXPORTER, PROVIDER
│   └── BookingStatus.java               # PENDING, CONFIRMED, REJECTED, CANCELLED
├── exception/
│   ├── DuplicateEmailException.java
│   ├── ResourceNotFoundException.java   # @ResponseStatus(404)
│   └── BusinessRuleException.java
├── repository/
│   ├── UserRepository.java
│   ├── ContainerRepository.java         # JpaSpecificationExecutor + @EntityGraph
│   └── BookingRepository.java           # @EntityGraph + ownership queries
├── security/
│   ├── SecurityConfig.java
│   ├── CustomUserDetails.java
│   └── CustomUserDetailsService.java
├── service/
│   ├── AuthService.java
│   ├── ContainerService.java
│   ├── ContainerSearchService.java
│   └── BookingService.java
└── specification/
    └── ContainerSpecifications.java     # Dynamic optional search predicates
```

---

## Database Schema

```mermaid
erDiagram
    USERS ||--o{ CONTAINERS : "lists (PROVIDER)"
    USERS ||--o{ BOOKINGS : "places (EXPORTER)"
    CONTAINERS ||--o{ BOOKINGS : "receives"

    USERS {
        bigint id PK
        varchar name
        varchar email UK
        varchar password
        varchar role
        varchar company_name
        timestamp created_at
    }

    CONTAINERS {
        bigint id PK
        bigint provider_id FK
        varchar origin
        varchar destination
        date departure_date
        varchar container_type
        numeric total_capacity_cbm
        numeric available_capacity_cbm
        numeric price_per_cbm
        boolean active
        timestamp created_at
        bigint version
    }

    BOOKINGS {
        bigint id PK
        bigint container_id FK
        bigint exporter_id FK
        numeric requested_cbm
        numeric total_price
        varchar status
        timestamp created_at
        timestamp updated_at
        bigint version
    }
```

**Design highlights:**
- Unidirectional `@ManyToOne(fetch = FetchType.LAZY)` from child entities (no `@OneToMany` collections on `User` or `Container`).
- `BigDecimal` (`NUMERIC`) for all CBM capacities and monetary amounts to avoid floating-point rounding errors.
- `@Version` on both `Container` and `Booking` for optimistic locking.
- Named constraints: `uk_users_email`, `fk_containers_provider`, `fk_bookings_container`, `fk_bookings_exporter`.

---

## Core Business Rules

### Container Capacity Protection (Phase 3)
- On creation: `availableCapacityCbm = totalCapacityCbm` and `active = true`.
- On edit:
  ```text
  booked = oldTotal - oldAvailable
  if newTotal < booked -> throw BusinessRuleException
  newAvailable = newTotal - booked
  ```
- On delete: blocked with `BusinessRuleException` if `bookingRepository.existsByContainer(container)` is `true` (provider should mark it inactive instead).

### Search Eligibility & Safety (Phase 4)
- Always enforced regardless of user filters: `active = true`, `departureDate >= max(today, chosenDate)`, `availableCapacityCbm > 0`.
- Sort whitelist: only `departureDate`, `pricePerCbm`, and `availableCapacityCbm` are allowed; anything else defaults to `departureDate`.
- Direction defaults to `asc`; negative page numbers are clamped to `0`; fixed page size of `5`.
- `@EntityGraph(attributePaths = "provider")` loads container providers in the same SQL query as results.

### Booking Rules & State Machine (Phase 5)
- Container must exist, be active, and not be departed (`departureDate >= today`).
- `requestedCbm` must be `> 0` and `<= availableCapacityCbm`.
- An exporter cannot hold two open bookings (`PENDING` or `CONFIRMED`) on the same container.
- `totalPrice = requestedCbm × pricePerCbm` (`RoundingMode.HALF_UP`, scale `2`) is stored as a **snapshot** on the booking.
- Creating a booking deducts `requestedCbm`; rejecting or cancelling restores it (capped at `totalCapacityCbm`).
- `ObjectOptimisticLockingFailureException` occurs at transaction **commit time** and is handled in controllers with a friendly flash message.

```text
                        ┌── Provider Confirm ──► CONFIRMED ── Exporter Cancel* ──► CANCELLED (final)
                        │                                     (*before departure)
[New Booking] ─► PENDING ├── Provider Reject ──► REJECTED (final, space restored)
                        │
                        └── Exporter Cancel ───► CANCELLED (final, space restored)
```

---

## Security Design

- **Role-based URL protection:**
  - Public: `/`, `/login`, `/register`, `/css/**`, `/js/**`, `/error`
  - `ROLE_PROVIDER`: `/provider/**`
  - `ROLE_EXPORTER`: `/exporter/**`
  - Any other route requires authentication.
- **Passwords:** Hashed with `BCryptPasswordEncoder`; emails are trimmed and lowercased on both registration and login.
- **CSRF:** Enabled globally. Every state-changing action (create, edit, delete, book, confirm, reject, cancel, logout) uses `POST` inside a Thymeleaf `th:action` form.
- **IDOR Prevention:** Every provider/exporter read/write queries by `(entityId, loggedInUser)` in the service layer and returns `404 Not Found` for both missing records and records owned by another user.
- **Privacy:** `ContainerSearchResultDto` and `ContainerDetailsDto` never expose provider emails or passwords. Exporter email is intentionally shown only in the provider's received-bookings view so the provider can contact the exporter.

---

## Endpoint Reference

### Public
| Method | Path | Description |
| --- | --- | --- |
| `GET` | `/` | Home page with role-aware dashboard link |
| `GET` | `/register` | Registration form |
| `POST` | `/register` | Create `EXPORTER` or `PROVIDER` account |
| `GET` | `/login` | Login form |
| `POST` | `/logout` | Logout (CSRF required) |
| `GET` | `/access-denied` | 403 error view |

### Provider (`ROLE_PROVIDER`)
| Method | Path | Description |
| --- | --- | --- |
| `GET` | `/provider/dashboard` | Provider dashboard |
| `GET` | `/provider/containers` | List own containers |
| `GET` | `/provider/containers/new` | Add container form |
| `POST` | `/provider/containers` | Create container |
| `GET` | `/provider/containers/{id}/edit` | Edit container form |
| `POST` | `/provider/containers/{id}` | Update container |
| `POST` | `/provider/containers/{id}/delete` | Delete container (if no bookings) |
| `GET` | `/provider/bookings` | View received bookings |
| `POST` | `/provider/bookings/{id}/confirm` | Confirm a `PENDING` booking |
| `POST` | `/provider/bookings/{id}/reject` | Reject a `PENDING` booking and restore capacity |

### Exporter (`ROLE_EXPORTER`)
| Method | Path | Description |
| --- | --- | --- |
| `GET` | `/exporter/dashboard` | Exporter dashboard |
| `GET` | `/exporter/containers` | Search & paginate available containers |
| `GET` | `/exporter/containers/{id}` | Container details & booking form |
| `POST` | `/exporter/containers/{id}/book` | Submit a booking request |
| `GET` | `/exporter/bookings` | View own bookings |
| `POST` | `/exporter/bookings/{id}/cancel` | Cancel a booking and restore capacity |

---

## Getting Started

### Prerequisites
- Java 17+
- Maven 3.8+ (or IntelliJ IDEA's bundled Maven)
- PostgreSQL running locally on port `5432` with a database named `shipshare`

### Configuration
Update [application.properties](src/main/resources/application.properties) with your local PostgreSQL credentials.

> **Security reminder:** Do not commit real database passwords to version control. Use an environment variable (e.g., `spring.datasource.password=${DB_PASSWORD}`) or a local untracked properties file before pushing to a remote repository.

### Run the Application
```bash
mvn spring-boot:run
```
Open `http://localhost:8080` in your browser.

### Load Optional Sample Data
1. Register a `PROVIDER` account using email `provider@test.com`.
2. Execute [docs/sample-data.sql](docs/sample-data.sql) in PostgreSQL (`psql`, pgAdmin, or IntelliJ Database console). This inserts 13 containers across sample routes (10 eligible, 1 full, 1 inactive, 1 past-dated) to test filtering, sorting, and pagination.

---

## Running Tests

### Unit & Security Tests (no database required)
```bash
mvn test -Dtest=AuthServiceTest,ContainerServiceTest,ContainerSearchServiceTest,BookingServiceTest,SecurityAccessTest,ProviderContainerSecurityTest,ExporterContainerSecurityTest,BookingSecurityTest
```

### Repository & Specification Tests (uses PostgreSQL, auto-rolls back)
```bash
mvn test -Dtest=DataModelSmokeTest,ContainerSpecificationsTest
```

### Capacity Integrity Check SQL (PostgreSQL)
```sql
SELECT
    c.id,
    c.total_capacity_cbm,
    c.available_capacity_cbm,
    c.total_capacity_cbm - COALESCE(
        SUM(b.requested_cbm) FILTER (WHERE b.status IN ('PENDING', 'CONFIRMED')), 0
    ) AS expected_available
FROM containers c
LEFT JOIN bookings b ON b.container_id = c.id
GROUP BY c.id, c.total_capacity_cbm, c.available_capacity_cbm
ORDER BY c.id;
```

---

## Additional Documentation

Interactive HTML study & architecture guides are available in the `docs/` folder:
- [docs/ShipShare-Phase1.html](docs/ShipShare-Phase1.html) — Phase 1 data model & interview guide
- [docs/ShipShare-Phase2.html](docs/ShipShare-Phase2.html) — Phase 2 security workflow & interview guide
- [docs/ShipShare-Phase3-4-Guide.html](docs/ShipShare-Phase3-4-Guide.html) — Interactive Phase 3 & 4 guide with animated request-flow simulator and capacity formula demo
- [docs/sample-data.sql](docs/sample-data.sql) — Manual PostgreSQL seed script for testing

---

## Roadmap (Upcoming Phases)

- **Phase 6:** Global `@ControllerAdvice` exception handler, custom error views, and email notifications.
- **Phase 7:** Shared Thymeleaf layout, header/navbar fragments, and UI polish.
- **Phase 8:** Expanded integration tests including multi-threaded optimistic-locking concurrency tests.
