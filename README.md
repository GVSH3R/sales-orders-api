# Sales Orders Management REST API

REST API built with **Java 21**, **Spring Boot 4.2**, **PostgreSQL 17**, and **Flyway** to create, list, inspect, and cancel sales orders, backed by an item catalog where later price changes never alter existing orders.

## Architecture

The project is organized by feature (`item/`, `order/`, `security/`, `common/`):

- **Controller:** handles HTTP requests and validation, checks scopes with `@PreAuthorize`, and returns DTO records and paginated responses (`PageResponse`).
- **Service:** runs business rules (batch catalog loading with no N+1 queries, price snapshots from the catalog, subtotal/IVA/total math with `BigDecimal` and `RoundingMode.HALF_UP`, optimistic locking via `@Version` on cancellations, injectable `Clock`).
- **Repository:** Spring Data JPA with `JpaSpecificationExecutor` for date-range filters, plus `FetchType.LAZY` and `@BatchSize` to avoid N+1 queries.
- **Flyway:** schema migrations in `src/main/resources/db/migration/` and optional dev seed data in `src/main/resources/db/seed/`.

## Requirements

- **With Docker (recommended):** Docker and Docker Compose (works on macOS Intel/Apple Silicon, Windows, and Linux).
- **Without Docker:** Java 21 and a PostgreSQL 17 instance (integration tests still need Docker for Testcontainers).

## Running with Docker Compose

Step-by-step instructions for macOS, Windows, and Linux, including how to create the secrets and get a token, are in [docs/RUNNING.md](docs/RUNNING.md). The short version:

The repository ships two Compose files:
- `docker-compose.yml`: PostgreSQL 17 and the API.
- `docker-compose.fullstack.yml`: the same services plus the Angular frontend, served by Nginx on `http://localhost:4321`. It expects the `sales-orders-web` repository to sit next to this one (or set `WEB_CONTEXT` to its path).

Compose needs two secrets. It refuses to start if either is missing: `APP_JWT_SECRET` (at least 32 bytes) and `DB_PASSWORD`. Put them in a `.env` file next to the Compose files (it is git-ignored and Compose reads it automatically), and select the full stack with `COMPOSE_FILE`:

```bash
APP_JWT_SECRET=<openssl rand -base64 48>
DB_PASSWORD=<openssl rand -hex 16>
COMPOSE_FILE=docker-compose.fullstack.yml
```

Then start everything with:

```bash
docker compose up --build
```

Without `COMPOSE_FILE`, Compose uses `docker-compose.yml` and starts only the API and the database. You can also export the two secrets in each terminal instead of using `.env`.

If `APP_JWT_SECRET` changes, previously issued tokens stop working. `DB_PASSWORD` is only set the first time PostgreSQL creates its volume; if you change it later, either reuse the original password or reset the volume with `docker compose down -v`.

This starts:
- PostgreSQL 17 on `localhost:5432` (`sales_orders`, user `sales_user`, password = `DB_PASSWORD`).
- The API on `http://localhost:8080` with dev seed data (`db/seed`), the dev token endpoint enabled, and timezone `America/Mexico_City`.
- With the full stack, the Angular app on `http://localhost:4321`. Its `/api` calls are proxied to the API inside the Docker network, so the browser never needs CORS.

Stop the stack with `docker compose down` (keeps the data) or `docker compose down -v` (deletes the database volume).

## Running Locally (without Docker)

1. Create a PostgreSQL database or adjust `DB_URL` and `DB_USERNAME`.
2. Export `DB_PASSWORD` and `APP_JWT_SECRET` (both required; the app fails fast on startup if missing):

```bash
export DB_PASSWORD="<your database password>"
export APP_JWT_SECRET="$(openssl rand -base64 48)"
export APP_AUTH_DEV_TOKEN_ENABLED=true          # optional: enables local token issuance at /api/auth/token
export FLYWAY_LOCATIONS="classpath:db/migration,classpath:db/seed" # optional: loads sample items
./gradlew bootRun
```

Other useful environment variables:
- `APP_TIMEZONE` (default `UTC`, e.g. `America/Mexico_City`).
- `APP_TAX_RATE` (default `0.16`).
- `MANAGEMENT_SERVER_PORT` (in production, expose Actuator and `/actuator/prometheus` on an internal port like `8081`).

## Testing and Code Quality

- **Formatting:** **Spotless** with Google Java Format (`./gradlew spotlessApply` to format, `spotlessCheck` runs inside `check`).
- **Static analysis:** **SpotBugs** (`effort = MAX`, `reportLevel = MEDIUM`, `ignoreFailures = false`).
- **Locked dependencies:** versioned `gradle.lockfile` (refresh with `./gradlew dependencies --write-locks`).
- **Fast unit tests (no Docker):** `SalesOrderServiceTest`, `ItemServiceTest`, and `RequestIdFilterTest` (JUnit 5 + Mockito + fixed `Clock`).
- **Integration tests (require Docker):** `SalesOrdersIntegrationTest` and `SalesOrdersApiApplicationTests` spin up real **PostgreSQL 17 with Testcontainers** (`@ServiceConnection`) and run real HTTP checks with **RestAssured**.

Run only the fast unit tests (no Docker):

```bash
./gradlew test --tests "com.example.salesorders.order.SalesOrderServiceTest" --tests "com.example.salesorders.item.ItemServiceTest" --tests "com.example.salesorders.common.RequestIdFilterTest"
```

Run the full check suite (Spotless + SpotBugs + unit tests + Testcontainers):

```bash
./gradlew check
```

## Security and Observability

- All `/api/items` and `/api/orders` endpoints require a valid `Bearer` JWT (Spring Security OAuth2 Resource Server) with scopes checked via `@PreAuthorize`: `items.read`, `items.write`, `orders.read`, `orders.write`, `orders.cancel`.
- The dev endpoint `POST /api/auth/token` is **disabled by default** (`app.auth.dev-token-enabled=false`) and only turned on in the Docker Compose files and tests.
- Actuator exposes Kubernetes probes (`/actuator/health/liveness`, `/actuator/health/readiness`), `/actuator/info`, and `/actuator/prometheus`, with `server.shutdown: graceful`.
- Business events (order created/cancelled, item created/updated, dev token issued) are logged via SLF4J to stdout with `requestId` in MDC and in the `X-Request-Id` header. Local output is plain text; for Datadog or Splunk JSON ingestion, set `LOGGING_STRUCTURED_FORMAT_CONSOLE=logstash`. The app ships no vendor agents and never logs tokens, secrets, or customer names.

## Database Schema

- `src/main/resources/db/migration/V1__create_sales_orders_schema.sql`: creates `items`, `sales_orders`, and `sales_order_items` (with `item_name` and `unit_price` snapshots).
- `src/main/resources/db/migration/V3__add_version_to_sales_orders.sql`: adds `version` for optimistic locking on concurrent cancellations.
- `src/main/resources/db/migration/V4__add_version_to_items.sql`: adds `version` so concurrent catalog price edits return `409` instead of overwriting each other.
- `src/main/resources/db/migration/V5__add_idempotency_to_sales_orders.sql`: adds `created_by` and `idempotency_key` with a unique index, used to make order creation retry-safe.
- `src/main/resources/db/seed/V2__seed_sample_items.sql`: inserts 4 sample items (only loaded when `classpath:db/seed` is in `FLYWAY_LOCATIONS`).

## Endpoints

### Item Catalog

- `GET /api/items?page=0&size=20` — paginated list (`content`, `page`, `size`, `totalElements`, `totalPages`). `size` is capped at 100 for all list endpoints.
- `GET /api/items/{id}` — get a single item by ID.
- `POST /api/items` — create an item (`{ "name": "...", "price": 100.00 }`).
- `PATCH /api/items/{id}` — update item name and/or price in the catalog without affecting past orders. Returns `409 Conflict` if another request changed the item at the same time; retry the request.

### Sales Orders

Each order returns: `id`, `createdAt` (`dd/MM/yyyy`), `cancelledAt` (`dd/MM/yyyy` or `null`), `customerName`, `items` (`itemId`, `name`, `price`, `quantity`), `subtotal`, `iva`, and `total`.

- `POST /api/orders` — create an order. Each item must send either a catalog `itemId` (uses the official catalog price; overriding it is rejected) or `name` + `price` for a manual item.
  - Send an optional `Idempotency-Key` header (unique per logical order, up to 255 characters). If a request is retried with the same key by the same user, the API returns the order created the first time instead of creating a duplicate. Two requests sent at the same moment with the same key may get `409` on one of them; retry it and the original order comes back.
- `GET /api/orders?page=0&size=20` — paginated list. Optional filters (`dd/MM/yyyy`):
  - `createdFrom`, `createdTo`
  - `cancelledFrom`, `cancelledTo`
- `GET /api/orders/{id}` — get an order by ID.
- `POST /api/orders/{id}/cancel` — cancel an order (`409 Conflict` if already cancelled or on concurrent modification).

## Postman Collection

Import `postman/sales-orders-api.postman_collection.json` into Postman. Run **Get dev JWT** first (with `docker compose up` running) and the token is saved automatically to `{{token}}`.

## Ecosystem Repositories

- **Web Client (Angular):** https://github.com/GVSH3R/sales-orders-web
- **Mobile Client (Flutter):** https://github.com/GVSH3R/sales-orders-flutter
