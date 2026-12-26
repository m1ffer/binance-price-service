# Binance Price Service

A REST service built with Spring Boot 3 and Java 21 that polls the Binance API on a schedule for configured trading pairs (e.g., `BNBUSDT`, `BTCUSDT`), stores average prices in PostgreSQL, and exposes an API for listing tracked symbols, retrieving latest quotes and cursor-paginated history, computing range statistics, and analyzing price trends.

---

## Tech Stack

* **Language:** Java 21 (LTS)
* **Framework:** Spring Boot 3.5 (Spring Web, Spring Data JPA, Validation)
* **Database:** PostgreSQL 17
* **Migrations:** Flyway
* **Documentation:** Springdoc OpenAPI 2.10 (OpenAPI 3.1, Swagger UI)
* **Testing:** JUnit 5, Mockito, WireMock, Testcontainers (PostgreSQL 17)
* **Containerization:** Docker, Docker Compose
* **CI:** GitHub Actions (build and test execution on push)

---

## Running the Application

### Option 1: Using Docker Compose

1. *(Optional)* Create a `.env` file if you want to customize default ports, symbols, or connection settings (everything is preconfigured and works out of the box without it):
   ```bash
   cp .env.example .env
   ```

2. Build and start the containers:
   ```bash
   docker compose up --build -d
   ```

3. View service logs:
   ```bash
   docker compose logs -f app
   ```

4. Stop the containers:
   ```bash
   docker compose down
   ```

---

### Option 2: Running Locally Without Docker

If you already have a local PostgreSQL server running:

1. Make sure the database exists (Flyway will create all tables and constraints automatically on startup):
   ```sql
   CREATE DATABASE prices_db;
   ```

2. Start the service using Maven:
   ```bash
   mvn spring-boot:run
   ```

> By default, the service connects to `localhost:5432/prices_db` with username and password `postgres/postgres`.  
> Any variable from the configuration table can be selectively overridden via launch arguments — pass only what differs from the default:
> ```bash
> # Example of selectively overriding the database password and port:
> mvn spring-boot:run -Dspring-boot.run.arguments="--POSTGRES_PASSWORD=secret --POSTGRES_PORT=5433"
> ```

---

## Configuration & Environment Variables

Application configuration is controlled via environment variables:

| Variable | Description | Default Value |
|---|---|---|
| `BINANCE_BASE_URL` | Base URL of the Binance API | `https://api.binance.com` |
| `BINANCE_POLL_INTERVAL` | Exchange polling interval in ISO-8601 duration format | `PT30S` |
| `BINANCE_SYMBOLS` | Comma-separated list of trading pairs to track | `BNBUSDT,BTCUSDT` |
| `APPLICATION_PORT` | External application port (in Docker) | `8080` |
| `POSTGRES_HOST` | Database host | `db` (in Docker) / `localhost` |
| `POSTGRES_PORT` | Database port | `5432` |
| `POSTGRES_DB` | Database name | `prices_db` |
| `POSTGRES_USER` | Database username | `postgres` |
| `POSTGRES_PASSWORD` | Database password | `postgres` |
| `APP_LOG_LEVEL` | Application logging level | `INFO` |

---

## REST API

After starting the application, interactive documentation is available at:
* **Swagger UI:** `http://localhost:8080/swagger-ui.html`
* **OpenAPI specification (JSON):** `http://localhost:8080/v3/api-docs`

All query parameters are trimmed by a request filter, and blank values are treated as omitted. Symbol names, algorithm names, and sort direction are case-insensitive. Timestamps are truncated to microsecond precision to match PostgreSQL `TIMESTAMPTZ`.

---

### Endpoints

#### 1. List tracked symbols
Returns all trading symbols currently tracked by the service, sorted alphabetically.

* **HTTP method:** `GET /api/v1/prices/symbols`
* **Parameters:** none.
* **Example request:**
  ```bash
  curl "http://localhost:8080/api/v1/prices/symbols"
  ```
* **Example response (200 OK):**
  ```json
  [
    {
      "name": "BNBUSDT"
    },
    {
      "name": "BTCUSDT"
    }
  ]
  ```

---

#### 2. Latest prices
Returns the most recent recorded price for each requested symbol, or for all tracked symbols when omitted.

* **HTTP method:** `GET /api/v1/prices/latest`
* **Query parameters:**
  * `symbols` *(optional)* — repeated list of tracked symbol names (case-insensitive, max 100 items, max 20 characters each). Duplicate names across cases are deduplicated.
* **Example request:**
  ```bash
  curl "http://localhost:8080/api/v1/prices/latest?symbols=BTCUSDT&symbols=BNBUSDT"
  ```
* **Example response (200 OK):**
  ```json
  [
    {
      "symbol": "BNBUSDT",
      "price": 699.06658204,
      "fetchedAt": "2026-11-03T15:23:19.123456Z"
    },
    {
      "symbol": "BTCUSDT",
      "price": 91250.45120000,
      "fetchedAt": "2026-11-03T15:23:18.987654Z"
    }
  ]
  ```

---

#### 3. Price history page
Returns a cursor-paginated list of recorded prices for the specified symbol and optional inclusive time range `[from, to]`.

* **HTTP method:** `GET /api/v1/prices`
* **Query parameters:**
  * `symbol` *(required)* — tracked symbol name (case-insensitive, max 20 characters).
  * `from` *(optional)* — start of the range in ISO-8601 UTC format (`0000-01-01T00:00:00Z` to `9999-12-31T23:59:59Z`, must not be in the future).
  * `to` *(optional)* — end of the range in ISO-8601 UTC format (same bounds, must not be before `from`).
  * `cursor` *(optional)* — pagination cursor timestamp in ISO-8601 UTC format from the previous response's `nextCursor` (same bounds, must be within `[from, to]` when bounds are provided).
  * `size` *(optional)* — maximum number of items per page, integer from `1` to `100` (default: `20`).
  * `direction` *(optional)* — sort order by `fetchedAt`: `ASC` or `DESC`, case-insensitive (default: `DESC`).
* **Example request:**
  ```bash
  curl "http://localhost:8080/api/v1/prices?symbol=BNBUSDT&from=2026-11-01T00:00:00Z&to=2026-11-03T23:59:59Z&size=2&direction=DESC"
  ```
* **Example response (200 OK):**
  ```json
  {
    "items": [
      {
        "symbol": "BNBUSDT",
        "price": 699.06658204,
        "fetchedAt": "2026-11-03T15:23:19.123456Z"
      },
      {
        "symbol": "BNBUSDT",
        "price": 699.08968942,
        "fetchedAt": "2026-11-03T15:22:48.654321Z"
      }
    ],
    "nextCursor": "2026-11-03T15:22:48.654321Z",
    "size": 2,
    "hasNext": true
  }
  ```

---

#### 4. Price statistics
Computes average (`NUMERIC(18, 8)`), minimum, maximum, actual time bounds, and record count for the specified symbol over the inclusive range `[from, to]`. When no records match, `count` is `0` and all nullable fields are `null`.

* **HTTP method:** `GET /api/v1/prices/statistics`
* **Query parameters:**
  * `symbol` *(required)* — tracked symbol name (case-insensitive, max 20 characters).
  * `from` *(required)* — start of the range in ISO-8601 UTC format (`0000-01-01T00:00:00Z` to `9999-12-31T23:59:59Z`, must not be in the future).
  * `to` *(optional)* — end of the range in ISO-8601 UTC format (same bounds, must not be before `from`).
* **Example request:**
  ```bash
  curl "http://localhost:8080/api/v1/prices/statistics?symbol=BNBUSDT&from=2026-11-01T00:00:00Z&to=2026-11-03T23:59:59Z"
  ```
* **Example response (200 OK):**
  ```json
  {
    "symbol": "BNBUSDT",
    "firstDate": "2026-11-01T00:00:12.345678Z",
    "lastDate": "2026-11-03T23:59:41.987654Z",
    "average": 698.84510291,
    "min": 691.12000000,
    "max": 705.43000000,
    "count": 535
  }
  ```

---

#### 5. Price trend
Analyzes price dynamics for the specified symbol over `[from, to]` using a selectable algorithm.  
Possible values of `details.trend`:
* `UPWARD` — price trend is rising.
* `DOWNWARD` — price trend is falling.
* `FLAT` — price trend is effectively flat (within the algorithm's threshold).
* `UNKNOWN` — insufficient data points to determine a trend (0 or 1 record).

Available algorithms (case-insensitive):
* `first_last` *(default)* — compares the earliest and latest prices in the range.
* `linear_regression` — computes slope via PostgreSQL `REGR_SLOPE` and signed relative percentage change over the actual duration (`FLAT` threshold: `±0.1%`).

* **HTTP method:** `GET /api/v1/prices/trend`
* **Query parameters:**
  * `symbol` *(required)* — tracked symbol name (case-insensitive, max 20 characters).
  * `from` *(required)* — start of the range in ISO-8601 UTC format (`0000-01-01T00:00:00Z` to `9999-12-31T23:59:59Z`, must not be in the future).
  * `to` *(optional)* — end of the range in ISO-8601 UTC format (same bounds, must not be before `from`).
  * `algorithm` *(optional)* — trend algorithm name (case-insensitive, max 100 characters, default: `first_last`).
* **Example request (default `first_last`):**
  ```bash
  curl "http://localhost:8080/api/v1/prices/trend?symbol=BNBUSDT&from=2026-11-03T00:00:00Z&to=2026-11-03T23:59:59Z"
  ```
* **Example response (200 OK):**
  ```json
  {
    "symbol": "BNBUSDT",
    "algorithm": "FIRST_LAST",
    "details": {
      "count": 2,
      "trend": "DOWNWARD",
      "firstDate": "2026-11-03T00:00:15.100000Z",
      "lastDate": "2026-11-03T23:59:42.200000Z",
      "first": 702.15000000,
      "last": 699.06658204
    }
  }
  ```
* **Example request (`linear_regression`):**
  ```bash
  curl "http://localhost:8080/api/v1/prices/trend?symbol=BNBUSDT&from=2026-11-03T00:00:00Z&algorithm=linear_regression"
  ```
* **Example response (200 OK):**
  ```json
  {
    "symbol": "BNBUSDT",
    "algorithm": "LINEAR_REGRESSION",
    "details": {
      "count": 18,
      "trend": "FLAT",
      "firstDate": "2026-11-03T00:00:15.100000Z",
      "lastDate": "2026-11-03T00:01:49.500000Z",
      "slope": -0.0005289930287420183,
      "relativeChangePercent": -0.01
    }
  }
  ```

---

## Error Handling

All error responses use RFC 9457 `application/problem+json` format with English messages regardless of `Accept-Language`.

Validation errors (missing required fields, invalid ISO-8601 format, inverted `to < from` range, cursor outside `[from, to]`, unsupported date bounds, invalid enum values, or size/length violations) return `400 Bad Request` with an `errors` array:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Validation failed",
  "instance": "/api/v1/prices/statistics",
  "errors": [
    "Parameter 'to' must not be before 'from'"
  ]
}
```

Unknown tracked symbols or trend algorithms also return `400 Bad Request`:
```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Unknown symbol: DOGEUSDT",
  "instance": "/api/v1/prices/latest"
}
```

Unknown routes return `404 Not Found` and unexpected exceptions return `500 Internal Server Error` with a generic `"Unexpected server error"` detail (without leaking internal messages).

---

## Architectural Decisions

* **Financial & timestamp precision:** Prices use `BigDecimal` stored as `NUMERIC(18, 8)` with Jackson `write-bigdecimal-as-plain: true` to avoid scientific notation such as `6.99E2`. Timestamps are rounded/truncated to microsecond precision (`TIMESTAMPTZ`) to stay consistent with PostgreSQL.
* **Composite unique constraint & keyset pagination:** The unique constraint `(symbol, fetched_at)` prevents duplicate records and aligns with cursor-based pagination queries (`ASC`/`DESC`) without `OFFSET` drift.
* **Pluggable trend algorithms:** Trend calculation follows a strategy pattern (`Algorithm` + `AlgorithmsProvider`) with dedicated read-only repositories (`FirstLastRepository`, `LinearRegressionRepository`), making new algorithms straightforward to add without modifying `PriceService`.
* **Isolated OpenAPI contract:** All Swagger/OpenAPI metadata lives inside `api/swagger` (`PriceApi` interface + `OpenApiConfiguration`), keeping DTOs and `PriceController` free of Swagger annotations while flattening query DTOs via `springdoc.default-flat-param-object=true`.
* **Database schema versioning:** Schema structure and constraints are managed by Flyway migrations, with Hibernate `ddl-auto` set to strict `validate`.
* **Controlled scheduling & rate-limit handling:** The polling scheduler is isolated in `SchedulingConfiguration` via `@ConditionalOnBooleanProperty(name = "scheduler.enabled")` so integration tests can disable background polling. `BinancePriceClient` separates rate limits (`429`/`418` with `Retry-After` pause), client errors (`4xx` → `ApiException`), and transient failures (`5xx`/timeouts → `TransientException`).
* **Isolated testing:** Integration tests run against real PostgreSQL 17 via Testcontainers with Flyway migrations applied, while Binance HTTP calls are stubbed with WireMock.
* **Standardized error handling & normalization:** Exception handling builds on `ProblemDetail` and `ResponseEntityExceptionHandler` with a fixed English `LocaleResolver`, and `QueryParamNormalizeFilter` trims/drops blank query parameters before binding.

---

## Testing

* **Run unit tests:**
  ```bash
  mvn test
  ```
* **Run all tests including integration tests (requires Docker for Testcontainers):**
  ```bash
  mvn verify
  ```
