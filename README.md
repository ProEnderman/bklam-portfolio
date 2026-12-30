# BKLAM

A multi-tenant CRM and operations platform for restaurants and leisure venues: orders, stock, bookings with
rule-based pricing, loyalty, analytics and demand forecasting.

The backend is a Java 17 / Spring Boot application on PostgreSQL. Forecasting runs in a separate Python / FastAPI
service. A React single-page application is the staff interface, and an optional NestJS service handles
Telegram-based payment links.

> This is a portfolio edition. It contains no production configuration, customer data or credentials.
> All demo accounts and data are generated locally. The user interface is mostly in Russian.

![Booking analytics dashboard with synthetic data](docs/screenshots/booking-analytics.png)

## Contents

- [Business goals](#business-goals)
- [Functionality](#functionality)
- [Architecture](#architecture)
- [Technology](#technology)
- [Getting started](#getting-started)
- [API](#api)
- [Testing](#testing)
- [Security design](#security-design)
- [Repository layout](#repository-layout)
- [Known limitations](#known-limitations)
- [Licensing](#licensing)

## Business goals

Venues that combine a restaurant with time-based services such as karaoke, bowling or VR usually track kitchen
orders, bookings and guests in separate tools. BKLAM brings them together so that:

- staff work with orders, tables, stock and bookings in one system;
- prices for time-based services follow explicit tariff rules instead of manual calculation;
- managers see revenue, cancellations, retention and resource load for both sides of the business;
- short-term planning can use forecasts built from the venue's own history.

## Functionality

### CRM and restaurant management

- **Restaurants and access:** platform administrators manage restaurants and their admins. Three roles
  (`HEAD_ADMIN`, `ADMIN`, `REGULAR_WORKER`) are refined with individual permissions and reusable permission templates.
- **Menu and stock:** dishes, categories, option groups, recipes, ingredients, stock movements and Excel import.
- **Hall:** a visual hall editor with zones and tables, plus table reservations.
- **Staff:** shifts, shift templates, swap requests and an activity log.
- **Loyalty:** guest profiles, bonus accounts, tiers, campaigns, segments, RFM snapshots, missions and personal offers.

### Booking and order management

- **Orders:** create, edit, close and cancel, with recipe-based stock deduction, bill splitting and payment marks.
- **Guest ordering:** a QR menu and a Telegram web-app storefront.
- **Bookings:** activities and shared resources, availability checks, a calendar, grouped booking orders and staff notifications.
- **Pricing:** tariff plans with calendars, weekend and special-date modifiers, time-based rules and a stored price breakdown.

![Tariff plans](docs/screenshots/tariff-plans.png)

### Business analytics and forecasting

- **Restaurant analytics:** revenue, average check, and sales by category, dish and employee.
- **Booking analytics:** revenue, cancellations, idle time, revenue per resource hour, LTV and cohort retention.
- **Export:** multi-sheet Excel reports.
- **Forecasts:** revenue, bookings, cancellation rate, utilization and average check, by day or by month.

![Restaurant analytics with synthetic data](docs/screenshots/restaurant-analytics.png)

## Architecture

```mermaid
flowchart LR
    staff([Staff browser]) --> web[React SPA<br/>Vite, :3000]
    guest([Guest: QR or Telegram]) --> web
    web -->|REST, cookies + CSRF| api[Spring Boot API<br/>:8080]
    api -->|JDBC, row-level security| db[(PostgreSQL 16)]
    api -->|internal JWT| fc[FastAPI forecasting<br/>:8090]
    fc -->|internal JWT<br/>/api/internal/forecast-data| api
    api -->|proxied requests| pay[NestJS payment links<br/>:3001, optional]
    pay --> paydb[(PostgreSQL<br/>telegram_payments)]
    pay --> redis[(Redis<br/>BullMQ queue)]
    pay -.-> tg[Telegram API]
    api -.-> mail[SMTP2GO email API]
```

Design decisions worth a look in the code:

- **Tenant isolation in the database.** `TenantAwareDataSource` sets the current restaurant for each transaction and
  PostgreSQL row-level security policies enforce it, so a missing filter in a query does not expose another tenant.
- **Transactional outbox.** Closing an order writes an event in the same transaction. A dispatcher claims events with
  `SKIP LOCKED` and applies loyalty accruals with an idempotency guard.
- **Forecasting has no database access.** The Python service reads history only through an internal Java API,
  authenticated with short-lived JWTs. In Docker Compose it is not attached to the database network.
- **Single-run scheduled jobs.** ShedLock prevents several backend instances from running the same job.

### Forecasting service

`forecasting/` is a FastAPI application that:

1. loads daily series for one tenant from the Java backend;
2. backtests baseline, SARIMA, SARIMAX, Prophet, ensemble and two-stage candidates on rolling folds;
3. selects a model per metric and falls back to a baseline when history is short or no model beats it;
4. returns point forecasts with intervals, plus monthly rollups and accuracy monitoring.

Selected specifications and run history are created at runtime and are not committed. No pre-trained models are included.

## Technology

| Area | Stack |
|---|---|
| Backend | Java 17, Spring Boot 3.5, Spring Security, Spring Data JPA, Flyway, Bucket4j, ShedLock, Apache POI |
| Forecasting | Python 3.11, FastAPI, pandas, statsmodels, Prophet |
| Frontend | React 18, TypeScript, Vite, Vitest |
| Payment links | Node.js 20, NestJS 10, Prisma, BullMQ |
| Data | PostgreSQL 16, Redis 7 |
| Tooling | Docker Compose, Gradle, Testcontainers, pytest, GitHub Actions |

## Getting started

### Run everything with Docker

Requirements: Docker with Compose v2. The demo data script also needs `bash`, `curl`, `python3` and `psql` on the host.

```bash
./scripts/init-env.sh --demo      # creates .env with random secrets and prints the demo password
docker compose up --build
```

Open http://localhost:3000 (not `127.0.0.1`, which the default CORS settings reject) and sign in with the printed password as one of the demo users:

| User | Role |
|---|---|
| `headadmin-primary@local.test` | `HEAD_ADMIN` |
| `admin@demo.test` | `ADMIN` of the demo restaurant |
| `worker@demo.test` | `REGULAR_WORKER` |

Sign-in uses a one-time code. `--demo` activates the `demo` Spring profile, in which the code is written to the backend
log instead of being emailed:

```bash
docker compose logs backend | grep "DEV ONLY"
```

Fill the demo restaurant with synthetic orders and bookings (this takes about a minute):

```bash
BOOKING_COUNT=2500 ORDER_COUNT=2000 ./scripts/seed-full-analytics-demo.sh
```

Stop the stack with `docker compose down`. Add `-v` to delete its data as well.

### Run services on the host

Requirements: Java 17, Python 3.11, Node.js 20, `psql`, and Docker for PostgreSQL and Redis.

```bash
./scripts/init-env.sh --demo
docker compose up -d postgres redis
./gradlew devBootRun                       # API on :8080, applies database migrations

cd forecasting && ./start.sh               # forecasting on :8090
cd frontend && npm ci && npm run dev       # UI on :3000
```

Run the last two in separate terminals. `start-all.sh` starts all services together. The payment service is optional
and needs its own configuration, described in `telegram-payment-service/env.example`.

### Configuration

All settings come from environment variables, documented in [`.env.example`](.env.example). `./scripts/init-env.sh`
without `--demo` generates secrets but leaves demo accounts, data generators and logged sign-in codes disabled. Signing in
then needs an SMTP2GO API key.

## API

With the backend running outside the production profile:

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI document: http://localhost:8080/api-docs
- Postman collections: `docs/collections/rms-portfolio.postman_collection.json` and `postman_collection.json`

## Testing

| Scope | Command |
|---|---|
| Backend unit and integration tests (integration tests need Docker) | `./gradlew test` |
| Forecasting | `cd forecasting && pip install -r requirements-dev.txt && pytest tests` |
| Frontend | `cd frontend && npm ci && npm test && npm run build` |
| Payment service build | `cd telegram-payment-service && npm ci && npx prisma generate && npm run build` |
| End-to-end API check on a fresh local stack | `./qa_test.sh` |

The forecasting tests need `APP_ENV=dev`, `ALLOW_INSECURE_DEV_SECRETS=true` and `FORECAST_INTERNAL_JWT_SECRET_B64` set
to any base64 value of at least 32 bytes. `.github/workflows/ci.yml` shows the full setup.

`qa_test.sh` creates tenants, users and orders, and needs the demo setup (`init-env.sh --demo`) on a fresh, disposable
database. It makes more requests than the default rate limits allow, so first raise the limits in `.env`, for example
`RATE_LIMIT_AUTH=100000`, and likewise `RATE_LIMIT_PUBLIC`, `RATE_LIMIT_LOYALTY`, `RATE_LIMIT_WRITE` and `RATE_LIMIT_STANDARD`.

## Security design

- Passwords are hashed with bcrypt, and sign-in needs a second one-time code. Codes expire and attempts are limited.
- Access and refresh tokens are stored in cookies, with CSRF protection and per-group rate limits.
- Every service validates its secrets at startup and refuses missing, short or placeholder values.
- Development-only features (demo accounts, data generators, sign-in codes in the log, virtual time) need an explicitly
  active development profile. If one is switched on in production, or with no profile set, the backend refuses to start.
- Migrations create demo accounts without a usable password.
- Logs do not contain passwords or rejected input values, and contain sign-in codes only in a development profile. Emails
  and phone numbers are masked, also inside exception messages.
- Compose publishes ports on `127.0.0.1` only and has no default database password.

For a real deployment, connect the application as the non-superuser `app_tenant` role: PostgreSQL superusers bypass
row-level security. Compose uses the superuser for convenience and is intended for local use only.

## Repository layout

```text
src/                        Spring Boot backend, Flyway migrations and tests
forecasting/                FastAPI forecasting service and tests
frontend/                   React application
telegram-payment-service/   NestJS service for Telegram payment links
docker/, docker-compose.yml Local container setup
scripts/                    Environment setup, demo data, backup and verification helpers
docs/                       Postman collection and screenshots
```

## Known limitations

- Online payment through Telegram is disabled in the UI by default and needs real Telegram API credentials and a bank bot.
- Rate limits are held in memory, so they apply per backend instance.
- The Compose frontend runs the Vite development server. There is no production web server configuration.
- The payment service has no automated tests, and `npm run lint` has no ESLint configuration in either Node.js project.
- The backend uses Spring Boot 3.5, the last 3.x line. Moving to 4.x is a separate migration.
- Interface text and many code comments are in Russian.

## Licensing

No open-source license has been granted for this project's own code; all rights are reserved by the author.

The Gradle Wrapper files (`gradlew`, `gradlew.bat`, `gradle/wrapper/`) are distributed by the Gradle project under the
Apache License 2.0, and their notices are kept. Other third-party libraries are downloaded by the package managers and
remain under their own licenses. They are listed in `build.gradle`, `forecasting/requirements.txt`,
`frontend/package.json` and `telegram-payment-service/package.json`.
