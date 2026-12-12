**English** | [Русский](./README.ru.md)

# casio-mcp

Self-hosted health & workout telemetry backend and **Model Context Protocol (MCP)** server for the **Casio G-SHOCK DW-H5600** (Module 3515 / 3516).

Designed as a lightweight, Raspberry Pi-friendly Spring Boot + SQLite service paired with the companion Android BLE sync application [**MoshkaBortmanStar/CasioBortman**](https://github.com/MoshkaBortmanStar/CasioBortman), `casio-mcp` stores daily Lifelog telemetry (activity, intraday heart rate, sleep stages, Nightly Recharge recovery) and Activity Log workouts, then exposes them to local AI agents and bots over Streamable HTTP MCP.

---

## Architecture & Security Model

```mermaid
flowchart LR
    Watch["Casio G-SHOCK DW-H5600\n(Module 3515 / 3516)"] -->|BLE| App["CasioBortman\n(Android BLE App)"]
    App -->|"HTTPS :8443\nAuthorization: Bearer <token>"| Nginx["Nginx Reverse Proxy\n(location /casio/api/ ONLY)"]
    Nginx -->|"http://127.0.0.1:8081/casio/api/*"| RestAPI["casio-mcp REST API\n(Constant-time SHA-256 Bearer auth,\nfail-closed)"]
    RestAPI --> SQLite[("SQLite (WAL)\n/var/lib/casio-mcp/casio.db")]

    Agents["Local AI Agents / Bots\n(Raspberry Pi)"] -->|"http://127.0.0.1:8081/casio/mcp\n(Streamable HTTP, loopback-only,\nCASIOMCP_PROTECT_MCP=false by default)"| McpServer["casio-mcp MCP Server\n(7 Spring AI @Tool endpoints)"]
    McpServer --> SQLite
```

### Security Highlights
- **Network isolation:** `casio-mcp` binds to `127.0.0.1:8081` (or publishes `127.0.0.1:8081:8081` in Docker). Nginx proxies **only** `location /casio/api/` over HTTPS (`:8443`), keeping `/casio/mcp` strictly loopback-only unless explicitly exposed.
- **Constant-time SHA-256 Bearer auth (`BearerTokenAuthFilter`):** Plaintext tokens are never stored in environment variables or config files — only the 64-character hex SHA-256 digest (`CASIOMCP_TOKEN_SHA256`). Verification uses `MessageDigest.isEqual(...)` to avoid timing leaks.
- **Fail-closed by default:** If `CASIOMCP_TOKEN_SHA256` is unset or not a valid 64-char hex digest, all protected endpoints return `503 Service Unavailable`. Missing or invalid Bearer tokens return `401 Unauthorized` with `WWW-Authenticate: Bearer`.
- **Optional MCP protection:** `CASIOMCP_PROTECT_MCP` defaults to `false` for local loopback AI agents. Set `CASIOMCP_PROTECT_MCP=true` before ever proxying `/casio/mcp` externally so the same SHA-256 Bearer filter protects MCP calls.
- **Public health probe:** Only `GET /casio/api/v1/health` is unauthenticated.

---

## Tech Stack & Code Structure

### Stack
- **Language & Runtime:** Kotlin `2.4.21`, JDK 21 with **Virtual Threads** (`spring.threads.virtual.enabled=true`).
- **Web Framework:** Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, embedded Tomcat, synchronous MVC controllers, Bean Validation).
- **Persistence:** Spring Data JPA (`spring-boot-starter-data-jpa`) + Hibernate `SQLiteDialect` (`hibernate-community-dialects`, `ddl-auto: none`, `open-in-view: false`).
  - Strict separation between JPA persistence models (`entity/`) and transport models (`dto/`).
  - Pure Spring Data derived query methods in `repository/` — **zero `@Query` annotations**.
- **Database & Migrations:** SQLite (`org.xerial:sqlite-jdbc`) configured with `journal_mode=WAL`, `synchronous=NORMAL`, `foreign_keys=on`, `busy_timeout=5000`, and HikariCP `maximum-pool-size=1` (avoiding SQLite write lock contention). Managed by **Flyway**:
  - `V1__init_casio_lifelog.sql` — `sync_dumps`, `daily_activity`, `heart_rate_samples`, `sleep_sessions`, `nightly_recovery`.
  - `V2__add_workout_sessions.sql` — `workout_sessions`.
- **Concurrency:** `kotlinx-coroutines-core` inside `LifelogAnalyticsService` using a virtual-thread `ExecutorCoroutineDispatcher` (`async` / `coroutineScope`) for concurrent multi-table analytics reads, cleanly shut down via `@PreDestroy`.
- **MCP Server:** Spring AI `2.1.0` (`spring-ai-starter-mcp-server-webmvc`), `protocol: STREAMABLE`, `type: SYNC`, `mcp-endpoint: /casio/mcp`, exposing `@Tool` / `@ToolParam` methods via `MethodToolCallbackProvider`.

### Package Layout (`src/main/kotlin/bortman/co/casiomcp/`)
```text
bortman.co.casiomcp
├── CasioMcpApplication.kt         # Entry point; ensures parent directory for SQLite DB exists
├── config/
│   ├── CasioMcpProperties.kt      # @ConfigurationProperties("casiomcp")
│   ├── BearerTokenAuthFilter.kt   # Constant-time SHA-256 Bearer filter (fail-closed)
│   └── McpToolConfig.kt           # MethodToolCallbackProvider bean registration
├── controller/
│   ├── LifelogController.kt       # /casio/api/v1/{health, sync/lifelog, days/{date}}
│   ├── WorkoutController.kt       # /casio/api/v1/{sync/workouts, workouts, workouts/{workoutUid}}
│   └── ApiExceptionHandler.kt     # Structured 400 / 404 JSON error responses
├── dto/                           # Request/response DTOs and entity-to-DTO extension mappers
├── entity/                        # JPA @Entity classes (6 tables)
├── repository/                    # Spring Data JpaRepository interfaces (derived queries only)
├── service/
│   ├── LifelogIngestionService.kt # SHA-256 dedup & non-destructive same-day merge
│   ├── LifelogAnalyticsService.kt # Virtual-thread coroutine fan-out queries & HR bucketing
│   ├── WorkoutIngestionService.kt # Idempotent batch upsert by workoutUid
│   └── WorkoutAnalyticsService.kt # Workout filtering & configurable HR curve bucketing
└── mcp/
    └── CasioHealthMcpToolService.kt # 7 registered Spring AI @Tool methods
```

---

## REST API Endpoints

All endpoints live under `/casio/api/v1`. Every endpoint except `GET /casio/api/v1/health` requires `Authorization: Bearer <token>`.

| Method | Path | Auth | Description |
| :--- | :--- | :---: | :--- |
| `GET` | `/casio/api/v1/health` | Public | Health check returning `status`, `database`, `storedDays`, and `lastSyncAt`. |
| `POST` | `/casio/api/v1/sync/lifelog` | Bearer | Ingests a daily Lifelog dump (activity, hourly steps, 7 activity zones, HR samples, sleep, Nightly Recharge). |
| `GET` | `/casio/api/v1/days/{date}` | Bearer | Returns the full daily health summary for `YYYY-MM-DD` (activity, sleep, recovery, HR sample count, and workouts for that day). Returns `404` if no data exists. |
| `POST` | `/casio/api/v1/sync/workouts` | Bearer | Batch-syncs Activity Log workouts (`{"workouts": [...]}`). Idempotent upsert keyed by `workoutUid` (defaults to `DW-H5600-1_<startTime>`). |
| `GET` | `/casio/api/v1/workouts` | Bearer | Lists workout summaries. Optional query params: `fromDate`, `toDate` (`YYYY-MM-DD`), `sportType` (e.g. `GYM_WORKOUT`, `RUNNING`, `WALKING`, `INTERVAL_TIMER`). Defaults to the latest 20 workouts when dates are omitted. |
| `GET` | `/casio/api/v1/workouts/{workoutUid}` | Bearer | Returns full workout details including 5 HR zones, energy sources (`carbsPct`/`fatPct`/`proteinPct`), lap splits, and HR curve bucketed by optional `?hrBucketSeconds=30`. |

### Idempotent Same-Day Lifelog Merge (`POST /casio/api/v1/sync/lifelog`)
Casio DW-H5600 watches deliver morning dumps containing Sleep (`0x53`) and Nightly Recharge (`0x5A`), followed by evening delta dumps that often carry only updated steps, calories, and intraday heart rate samples while omitting sleep and recovery blocks. `LifelogIngestionService` handles this non-destructively:
1. **SHA-256 Deduplication:** Computes SHA-256 over decoded `rawBase64` bytes (or canonical key-sorted JSON when `rawBase64` is absent). Identical dumps return `deduplicated: true` without mutating state.
2. **Monotonic Activity Merge:** Retains `maxOf` for `steps`, `caloriesKcal`, `distanceMeters`, `activeCaloriesKcal`, and each of the 24 `hourlySteps` slots; keeps the richer `activityZones` breakdown by total duration/steps.
3. **Heart Rate Union:** Upserts intraday `heartRateSamples` by `(reportDate, sampleTime)` and recalculates `hrMinBpm` / `hrAvgBpm` / `hrMaxBpm` across all stored samples for the day.
4. **Sleep & Nightly Recharge Preservation:** If an evening sync sends `sleep: null` or `recovery: null` (or partial null fields inside `recovery`), existing morning sleep stages and Nightly Recharge telemetry (ANS charge, HRV RMSSD, nocturnal HR, breathing rate) are **preserved intact**.

---

## MCP Tools Reference

Streamable HTTP endpoint: `http://127.0.0.1:8081/casio/mcp` (`protocol: STREAMABLE`, `type: SYNC`).

All **7** registered `@Tool` methods in [`CasioHealthMcpToolService`](src/main/kotlin/bortman/co/casiomcp/mcp/CasioHealthMcpToolService.kt):

| Tool Name | Parameters | Purpose |
| :--- | :--- | :--- |
| `get_daily_health_summary` | `date` *(optional, `YYYY-MM-DD`)* | Returns the full daily snapshot (steps, calories, HR min/avg/max & resting HR, hourly steps, 7 activity zones, cardio load, sleep phases, Nightly Recharge, and that day's workouts). Defaults to the latest stored date. |
| `get_sleep_and_recovery` | `date` *(optional, `YYYY-MM-DD`)* | Returns detailed sleep stage durations & `0x53` timeline segments plus Nightly Recharge (`0x5A`: ANS charge/status, sleep charge, HRV RMSSD ms, nocturnal HR, breathing rate). Defaults to the latest date with sleep or recovery data. |
| `get_heart_rate_timeline` | `date` *(required, `YYYY-MM-DD`)*, `bucketMinutes` *(optional, int ≥ 1, default `15`)* | Returns intraday heart rate aggregated into fixed minute buckets (`windowStart`, `minBpm`, `avgBpm`, `maxBpm`, `sampleCount`). |
| `get_health_trends` | `fromDate` *(required, `YYYY-MM-DD`)*, `toDate` *(required, `YYYY-MM-DD`)* | Returns day-by-day metrics and period averages (steps, calories, resting/sleep HR, HRV RMSSD, sleep duration/score, ANS charge, cardio load) across an inclusive date range. |
| `get_workouts` | `fromDate` *(optional)*, `toDate` *(optional)*, `sportType` *(optional)* | Lists Activity Log workout summaries (`GYM_WORKOUT`, `RUNNING`, `WALKING`, `INTERVAL_TIMER`) with duration, calories, distance, pace, HR stats, cardio load, energy source %, 5 HR zones, and lap count. Defaults to the latest 20 workouts. |
| `get_workout_details` | `workoutUid` *(required)*, `hrBucketSeconds` *(optional, int ≥ 1, default `30`)* | Returns complete workout details: 5 HR zones, carbs/fat/protein %, lap splits, and the heart-rate curve bucketed to `hrBucketSeconds`. |
| `get_sync_status` | *(none)* | Returns database coverage and sync health: total stored days, earliest/latest stored dates, last sync timestamp, watch model, and missing dates within the latest 7-day window. |

---

## Configuration

All runtime settings are configured via environment variables (see [`application.yml`](src/main/resources/application.yml)):

| Environment Variable | Default | Description |
| :--- | :--- | :--- |
| `CASIOMCP_BIND_ADDRESS` | `127.0.0.1` | Server bind address (`0.0.0.0` inside Docker container, published to `127.0.0.1` on host). |
| `CASIOMCP_PORT` | `8081` | HTTP listening port. |
| `CASIOMCP_DB_PATH` | `./data/casio.db` | Path to the SQLite database file (parent directories are created automatically on startup). |
| `CASIOMCP_TOKEN_SHA256` | *(empty — fail-closed)* | 64-character hex SHA-256 digest of the Bearer token. Required for `/casio/api/**`. |
| `CASIOMCP_PROTECT_MCP` | `false` | When `true`, enforces the same SHA-256 Bearer token check on `/casio/mcp`. |

---

## Local Development & Verification

### 1. Build & Run Tests
Requires **JDK 21**.

```bash
./gradlew clean build
```

Run only the test suite:

```bash
./gradlew test
```

### 2. Generate a 256-bit Bearer Token & SHA-256 Digest
Never commit or hardcode real tokens or production hashes. Generate a fresh 256-bit random token and store only its SHA-256 hash on the server:

```bash
# Generate a random 256-bit Bearer token (keep this secret; configure it in CasioBortman)
export CASIO_BEARER_TOKEN="$(openssl rand -hex 32)"

# Compute its 64-char SHA-256 hex digest (configure this on the server as CASIOMCP_TOKEN_SHA256)
export CASIOMCP_TOKEN_SHA256="$(printf '%s' "$CASIO_BEARER_TOKEN" | shasum -a 256 | awk '{print $1}')"
# On Linux without shasum, use: printf '%s' "$CASIO_BEARER_TOKEN" | sha256sum | awk '{print $1}'

echo "Token (client only):  $CASIO_BEARER_TOKEN"
echo "SHA-256 (server env): $CASIOMCP_TOKEN_SHA256"
```

### 3. Run Locally & Smoke-Test with `curl`

```bash
CASIOMCP_DB_PATH=/tmp/casio-local/casio.db \
CASIOMCP_TOKEN_SHA256="$CASIOMCP_TOKEN_SHA256" \
java -jar build/libs/casio-mcp-0.0.1-SNAPSHOT.jar
```

In a second terminal:

```bash
# 1. Public health check (200 OK)
curl -sS http://127.0.0.1:8081/casio/api/v1/health | jq .

# 2. Sync a daily lifelog snapshot (200 OK)
curl -sS -X POST http://127.0.0.1:8081/casio/api/v1/sync/lifelog \
  -H "Authorization: Bearer $CASIO_BEARER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "reportDate": "2026-12-12",
    "capturedAt": "2026-12-12T20:30:00+03:00",
    "timezoneOffsetMinutes": 180,
    "watchModel": "DW-H5600-1",
    "steps": 10420,
    "stepGoal": 10000,
    "distanceMeters": 7800,
    "caloriesKcal": 2410,
    "activeCaloriesKcal": 710,
    "hrMinBpm": 51,
    "hrAvgBpm": 73,
    "hrMaxBpm": 152,
    "restingHrBpm": 53,
    "cardioLoad": 68,
    "cardioLoadStatus": "PRODUCTIVE",
    "hourlySteps": [0,0,0,0,0,0,0,500,1200,900,600,400,1100,800,500,700,1120,1500,1100,0,0,0,0,0],
    "activityZones": [{"zoneIndex": 1, "label": "Moderate walking", "durationSeconds": 4200, "steps": 5400}],
    "heartRateSamples": [
      {"sampleTime": "2026-12-12T08:05:00+03:00", "bpm": 64},
      {"sampleTime": "2026-12-12T18:10:00+03:00", "bpm": 148}
    ],
    "sleep": {
      "sleepStart": "2026-12-11T23:10:00+03:00",
      "sleepEnd": "2026-12-12T06:50:00+03:00",
      "durationMinutes": 460,
      "sleepScore": 86,
      "deepMinutes": 102,
      "lightMinutes": 238,
      "remMinutes": 108,
      "awakeMinutes": 12,
      "segments": [{"stage": "DEEP", "startOffsetSeconds": 1200, "durationSeconds": 6120}]
    },
    "recovery": {
      "rechargeStatus": "GOOD",
      "rechargeScore": 82,
      "ansCharge": 4.8,
      "ansStatus": "ABOVE_NORMAL",
      "sleepCharge": 86,
      "hrAvgSleepBpm": 52,
      "hrvRmssdMs": 72,
      "breathingRatePerMin": 13.4
    }
  }' | jq .

# 3. Fetch stored daily summary (200 OK)
curl -sS -H "Authorization: Bearer $CASIO_BEARER_TOKEN" \
  http://127.0.0.1:8081/casio/api/v1/days/2026-12-12 | jq .

# 4. MCP Streamable HTTP handshake (initialize -> capture Mcp-Session-Id)
SESSION_ID="$(curl -sS -D - -o /dev/null -X POST http://127.0.0.1:8081/casio/mcp \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-03-26","capabilities":{},"clientInfo":{"name":"local-curl","version":"1.0.0"}}}' \
  | awk 'tolower($1)=="mcp-session-id:" {gsub("\r",""); print $2}')"

# 5. Send notifications/initialized
curl -sS -i -X POST http://127.0.0.1:8081/casio/mcp \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -H "Mcp-Session-Id: $SESSION_ID" \
  -d '{"jsonrpc":"2.0","method":"notifications/initialized"}'

# 6. List MCP tools
curl -sS -X POST http://127.0.0.1:8081/casio/mcp \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -H "Mcp-Session-Id: $SESSION_ID" \
  -d '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'

# 7. Call a tool
curl -sS -X POST http://127.0.0.1:8081/casio/mcp \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -H "Mcp-Session-Id: $SESSION_ID" \
  -d '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"get_daily_health_summary","arguments":{}}}'
```

---

## Docker & Raspberry Pi Deployment

The repository ships a multi-stage [`Dockerfile`](Dockerfile) (`eclipse-temurin:21-jdk-noble` → `eclipse-temurin:21-jre-noble`), [`deploy/docker-compose.yml`](deploy/docker-compose.yml), and [`deploy/nginx/casio-api-location.conf`](deploy/nginx/casio-api-location.conf).

Key container hardening details:
- Runs as a **non-root UID/GID** (`user: "${APP_UID}:${APP_GID}"`).
- Sets `TMPDIR=/tmp`, `-Djava.io.tmpdir=/tmp`, and `-Dorg.sqlite.tmpdir=/tmp` so `sqlite-jdbc` can extract its native library cleanly under an unprivileged user.
- Caps memory with `mem_limit: 512m` and JVM flag `-XX:MaxRAMPercentage=50.0` (well suited for Raspberry Pi).
- Publishes `127.0.0.1:8081:8081` only on loopback.

### 1. Prepare Host Data Directory (Raspberry Pi)
```bash
sudo mkdir -p /var/lib/casio-mcp
sudo chown "${USER}:${USER}" /var/lib/casio-mcp
sudo chmod 750 /var/lib/casio-mcp
```

### 2. Build Image & Start Container
```bash
docker build -t casio-mcp:1.0 .
```

Create a local `deploy/.env` file (**never commit `.env` to git**; use your freshly generated SHA-256 digest):

```dotenv
APP_UID=1000
APP_GID=1000
CASIOMCP_TOKEN_SHA256=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef
CASIOMCP_PROTECT_MCP=false
```

Start the stack:

```bash
docker compose -f deploy/docker-compose.yml --env-file deploy/.env up -d
```

### 3. Nginx Reverse Proxy (`location /casio/api/` ONLY)
Include [`deploy/nginx/casio-api-location.conf`](deploy/nginx/casio-api-location.conf) inside your HTTPS `:8443` `server { ... }` block. Only `/casio/api/` is exposed to the internet; `/casio/mcp` remains unreachable externally:

```nginx
location /casio/api/ {
    proxy_pass http://127.0.0.1:8081;
    proxy_http_version 1.1;

    proxy_set_header Host              $host;
    proxy_set_header X-Real-IP         $remote_addr;
    proxy_set_header X-Forwarded-For   $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Host  $host;

    proxy_connect_timeout 10s;
    proxy_send_timeout    120s;
    proxy_read_timeout    120s;
}
```

> **Note:** If you ever decide to expose `/casio/mcp` through Nginx, uncomment the `location = /casio/mcp` block in [`deploy/nginx/casio-api-location.conf`](deploy/nginx/casio-api-location.conf) and **first** set `CASIOMCP_PROTECT_MCP=true` so Bearer authentication is enforced on MCP traffic as well.

---

## Companion Repository

- [**MoshkaBortmanStar/CasioBortman**](https://github.com/MoshkaBortmanStar/CasioBortman) — Android BLE application that connects directly to the Casio G-SHOCK DW-H5600, decodes Lifelog & Activity Log telemetry, and syncs it to `casio-mcp`.
