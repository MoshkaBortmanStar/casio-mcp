[English](./README.md) | **Русский**

# casio-mcp

Self-hosted бэкенд телеметрии здоровья и тренировок + сервер **Model Context Protocol (MCP)** для часов **Casio G-SHOCK DW-H5600** (модуль 3515 / 3516).

`casio-mcp` спроектирован как лёгкий сервис на Spring Boot + SQLite для Raspberry Pi в паре с Android-приложением BLE-синхронизации [**MoshkaBortmanStar/CasioBortman**](https://github.com/MoshkaBortmanStar/CasioBortman). Сервис сохраняет дневную телеметрию Lifelog (активность, внутридневной пульс, фазы сна, восстановление Nightly Recharge) и тренировки Activity Log, а затем предоставляет их локальным ИИ-агентам и ботам по протоколу Streamable HTTP MCP.

---

## Архитектура и модель безопасности

```mermaid
flowchart LR
    Watch["Casio G-SHOCK DW-H5600\n(Модуль 3515 / 3516)"] -->|BLE| App["CasioBortman\n(Android BLE-приложение)"]
    App -->|"HTTPS :8443\nAuthorization: Bearer <token>"| Nginx["Nginx Reverse Proxy\n(ТОЛЬКО location /casio/api/)"]
    Nginx -->|"http://127.0.0.1:8081/casio/api/*"| RestAPI["casio-mcp REST API\n(Constant-time SHA-256 Bearer auth,\nfail-closed)"]
    RestAPI --> SQLite[("SQLite (WAL)\n/var/lib/casio-mcp/casio.db")]

    Agents["Локальные ИИ-агенты / боты\n(Raspberry Pi)"] -->|"http://127.0.0.1:8081/casio/mcp\n(Streamable HTTP, только loopback,\nCASIOMCP_PROTECT_MCP=false по умолчанию)"| McpServer["casio-mcp MCP Server\n(7 инструментов Spring AI @Tool)"]
    McpServer --> SQLite
```

### Ключевые принципы безопасности
- **Сетевая изоляция:** `casio-mcp` слушает только `127.0.0.1:8081` (или публикует `127.0.0.1:8081:8081` в Docker). Nginx проксирует наружу по HTTPS (`:8443`) **только** `location /casio/api/`, оставляя `/casio/mcp` доступным исключительно на loopback-интерфейсе.
- **Constant-time SHA-256 Bearer-аутентификация (`BearerTokenAuthFilter`):** открытый токен никогда не хранится на сервере — в конфигурации задаётся только 64-символьный hex-дайджест SHA-256 (`CASIOMCP_TOKEN_SHA256`). Сравнение выполняется через `MessageDigest.isEqual(...)` для защиты от атак по времени.
- **Fail-closed по умолчанию:** если `CASIOMCP_TOKEN_SHA256` не задан или не является валидной 64-символьной hex-строкой, все защищённые эндпоинты возвращают `503 Service Unavailable`. При отсутствии или несовпадении токена возвращается `401 Unauthorized` с заголовком `WWW-Authenticate: Bearer`.
- **Опциональная защита MCP:** `CASIOMCP_PROTECT_MCP` по умолчанию равен `false` для локальных ИИ-агентов на том же хосте. Если потребуется проксировать `/casio/mcp` наружу, предварительно установите `CASIOMCP_PROTECT_MCP=true`, чтобы тот же фильтр SHA-256 Bearer защищал и MCP-запросы.
- **Публичный health-check:** без авторизации доступен только `GET /casio/api/v1/health`.

---

## Стек и структура кода

### Стек технологий
- **Язык и рантайм:** Kotlin `2.4.21`, JDK 21 с **виртуальными потоками (Virtual Threads)** (`spring.threads.virtual.enabled=true`).
- **Веб-фреймворк:** Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, встроенный Tomcat, синхронные MVC-контроллеры, Bean Validation).
- **Слой данных:** Spring Data JPA (`spring-boot-starter-data-jpa`) + Hibernate `SQLiteDialect` (`hibernate-community-dialects`, `ddl-auto: none`, `open-in-view: false`).
  - Строгое разделение JPA-сущностей (`entity/`) и транспортных моделей (`dto/`).
  - В `repository/` используются исключительно derived query-методы Spring Data — **ноль аннотаций `@Query`**.
- **База данных и миграции:** SQLite (`org.xerial:sqlite-jdbc`) с параметрами `journal_mode=WAL`, `synchronous=NORMAL`, `foreign_keys=on`, `busy_timeout=5000` и пулом HikariCP `maximum-pool-size=1` (исключает конфликты блокировок записи в SQLite). Схема управляется **Flyway**:
  - `V1__init_casio_lifelog.sql` — `sync_dumps`, `daily_activity`, `heart_rate_samples`, `sleep_sessions`, `nightly_recovery`.
  - `V2__add_workout_sessions.sql` — `workout_sessions`.
- **Конкурентность:** `kotlinx-coroutines-core` в `LifelogAnalyticsService` на базе виртуально-поточного `ExecutorCoroutineDispatcher` (`async` / `coroutineScope`) для параллельного чтения из нескольких таблиц с корректным закрытием через `@PreDestroy`.
- **MCP-сервер:** Spring AI `2.1.0` (`spring-ai-starter-mcp-server-webmvc`), `protocol: STREAMABLE`, `type: SYNC`, `mcp-endpoint: /casio/mcp`, регистрация `@Tool` / `@ToolParam` методов через `MethodToolCallbackProvider`.

### Структура пакетов (`src/main/kotlin/bortman/co/casiomcp/`)
```text
bortman.co.casiomcp
├── CasioMcpApplication.kt         # Точка входа; автоматически создаёт каталог под SQLite БД
├── config/
│   ├── CasioMcpProperties.kt      # @ConfigurationProperties("casiomcp")
│   ├── BearerTokenAuthFilter.kt   # Constant-time SHA-256 Bearer-фильтр (fail-closed)
│   └── McpToolConfig.kt           # Регистрация бина MethodToolCallbackProvider
├── controller/
│   ├── LifelogController.kt       # /casio/api/v1/{health, sync/lifelog, days/{date}}
│   ├── WorkoutController.kt       # /casio/api/v1/{sync/workouts, workouts, workouts/{workoutUid}}
│   └── ApiExceptionHandler.kt     # Структурированные JSON-ответы 400 / 404
├── dto/                           # Транспортные DTO и extension-мапперы entity -> DTO
├── entity/                        # JPA @Entity модели (6 таблиц)
├── repository/                    # Интерфейсы Spring Data JpaRepository (только derived-методы)
├── service/
│   ├── LifelogIngestionService.kt # SHA-256 дедупликация и неразрушающее слияние за день
│   ├── LifelogAnalyticsService.kt # Параллельные чтения на виртуальных потоках и агрегация пульса
│   ├── WorkoutIngestionService.kt # Идемпотентный пакетный upsert тренировок по workoutUid
│   └── WorkoutAnalyticsService.kt # Фильтрация тренировок и бакетизация кривой пульса
└── mcp/
    └── CasioHealthMcpToolService.kt # 7 зарегистрированных инструментов Spring AI @Tool
```

---

## REST API эндпоинты

Базовый префикс — `/casio/api/v1`. Все эндпоинты, кроме `GET /casio/api/v1/health`, требуют заголовок `Authorization: Bearer <token>`.

| Метод | Путь | Доступ | Назначение |
| :--- | :--- | :---: | :--- |
| `GET` | `/casio/api/v1/health` | Публичный | Проверка работоспособности: возвращает `status`, `database`, `storedDays` и `lastSyncAt`. |
| `POST` | `/casio/api/v1/sync/lifelog` | Bearer | Приём дневного дампа Lifelog (активность, шаги по часам, 7 зон активности, замеры пульса, сон, Nightly Recharge). |
| `GET` | `/casio/api/v1/days/{date}` | Bearer | Полная дневная сводка за дату `YYYY-MM-DD` (активность, сон, восстановление, число замеров пульса и тренировки за этот день). Возвращает `404`, если данных нет. |
| `POST` | `/casio/api/v1/sync/workouts` | Bearer | Пакетная синхронизация тренировок Activity Log (`{"workouts": [...]}`). Идемпотентный upsert по `workoutUid` (по умолчанию `DW-H5600-1_<startTime>`). |
| `GET` | `/casio/api/v1/workouts` | Bearer | Список сводок тренировок. Опциональные query-параметры: `fromDate`, `toDate` (`YYYY-MM-DD`), `sportType` (например, `GYM_WORKOUT`, `RUNNING`, `WALKING`, `INTERVAL_TIMER`). Без диапазона дат возвращает 20 последних тренировок. |
| `GET` | `/casio/api/v1/workouts/{workoutUid}` | Bearer | Полная детализация тренировки: 5 зон пульса, источники энергии (`carbsPct`/`fatPct`/`proteinPct`), сплиты по кругам (laps) и кривая пульса с шагом `?hrBucketSeconds=30`. |

### Идемпотентное слияние данных за один день (`POST /casio/api/v1/sync/lifelog`)
Часы Casio DW-H5600 утром отдают дамп со сном (`0x53`) и Nightly Recharge (`0x5A`), а вечером — дельта-дамп, в котором часто есть только обновлённые шаги, калории и внутридневной пульс без блоков сна и восстановления. `LifelogIngestionService` выполняет слияние без потери данных:
1. **Дедупликация по SHA-256:** вычисляется SHA-256 от декодированного `rawBase64` (либо от канонического JSON с отсортированными ключами, если `rawBase64` отсутствует). Повторный идентичный дамп возвращает `deduplicated: true` без изменения БД.
2. **Монотонное слияние активности:** сохраняется максимум (`maxOf`) для `steps`, `caloriesKcal`, `distanceMeters`, `activeCaloriesKcal` и каждого из 24 часов в `hourlySteps`; для `activityZones` выбирается более полная разбивка по суммарной длительности и шагам.
3. **Объединение замеров пульса:** `heartRateSamples` сохраняются с ключом `(reportDate, sampleTime)`, после чего `hrMinBpm` / `hrAvgBpm` / `hrMaxBpm` пересчитываются по всем накопленным замерам дня.
4. **Сохранение утреннего сна и Nightly Recharge:** если вечерний синк приходит с `sleep: null` или `recovery: null` (или с частичными `null`-полями в `recovery`), ранее сохранённые утренние фазы сна и метрики Nightly Recharge (ANS charge, HRV RMSSD, ночной пульс, частота дыхания) **полностью сохраняются**.

---

## Справочник MCP-инструментов

Эндпоинт Streamable HTTP: `http://127.0.0.1:8081/casio/mcp` (`protocol: STREAMABLE`, `type: SYNC`).

Все **7** зарегистрированных `@Tool`-методов в [`CasioHealthMcpToolService`](src/main/kotlin/bortman/co/casiomcp/mcp/CasioHealthMcpToolService.kt):

| Инструмент | Параметры | Назначение |
| :--- | :--- | :--- |
| `get_daily_health_summary` | `date` *(опц., `YYYY-MM-DD`)* | Полная сводка за день: шаги, калории, пульс (min/avg/max и пульс покоя), шаги по часам, 7 зон активности, кардионагрузка, фазы сна, Nightly Recharge и тренировки за этот день. Без `date` возвращает последний сохранённый день. |
| `get_sleep_and_recovery` | `date` *(опц., `YYYY-MM-DD`)* | Детальные фазы сна и сегменты таймлайна (`0x53`), а также телеметрия Nightly Recharge (`0x5A`: ANS charge/status, sleep charge, HRV RMSSD мс, средний пульс во сне, частота дыхания). Без `date` возвращает последний день со сном или восстановлением. |
| `get_heart_rate_timeline` | `date` *(обяз., `YYYY-MM-DD`)*, `bucketMinutes` *(опц., int ≥ 1, по умолчанию `15`)* | Внутридневная динамика пульса, агрегированная по интервалам в минутах (`windowStart`, `minBpm`, `avgBpm`, `maxBpm`, `sampleCount`). |
| `get_health_trends` | `fromDate` *(обяз., `YYYY-MM-DD`)*, `toDate` *(обяз., `YYYY-MM-DD`)* | Посуточные метрики и средние значения за включительный диапазон дат (шаги, калории, пульс покоя/сна, HRV RMSSD, длительность и оценка сна, ANS charge, кардионагрузка). |
| `get_workouts` | `fromDate` *(опц.)*, `toDate` *(опц.)*, `sportType` *(опц.)* | Список сводок тренировок (`GYM_WORKOUT`, `RUNNING`, `WALKING`, `INTERVAL_TIMER`): длительность, калории, дистанция, средний темп, пульс, кардионагрузка, источники энергии (%), 5 зон пульса и число кругов. Без дат — последние 20 тренировок. |
| `get_workout_details` | `workoutUid` *(обяз.)*, `hrBucketSeconds` *(опц., int ≥ 1, по умолчанию `30`)* | Подробности тренировки по `workoutUid`: 5 зон пульса, углеводы/жиры/белки (%), круги (laps) и кривая пульса с шагом `hrBucketSeconds`. |
| `get_sync_status` | *(нет)* | Покрытие БД и состояние синхронизации: всего дней в базе, самая ранняя и последняя даты, время последнего синка, модель часов и пропущенные даты за последние 7 дней. |

---

## Переменные окружения

Настройки описаны в [`application.yml`](src/main/resources/application.yml):

| Переменная | По умолчанию | Описание |
| :--- | :--- | :--- |
| `CASIOMCP_BIND_ADDRESS` | `127.0.0.1` | Адрес прослушивания (`0.0.0.0` внутри Docker-контейнера с пробросом только на `127.0.0.1` хоста). |
| `CASIOMCP_PORT` | `8081` | HTTP-порт сервиса. |
| `CASIOMCP_DB_PATH` | `./data/casio.db` | Путь к файлу БД SQLite (родительский каталог создаётся автоматически при старте). |
| `CASIOMCP_TOKEN_SHA256` | *(пусто — fail-closed)* | 64-символьный hex SHA-256 хеш Bearer-токена. Обязателен для `/casio/api/**`. |
| `CASIOMCP_PROTECT_MCP` | `false` | При `true` включает проверку того же SHA-256 Bearer-токена для `/casio/mcp`. |

---

## Локальная разработка и проверка

### 1. Сборка и запуск тестов
Требуется **JDK 21**.

```bash
./gradlew clean build
```

Запуск только тестов:

```bash
./gradlew test
```

### 2. Генерация 256-битного Bearer-токена и его SHA-256 хеша
Никогда не храните реальные токены или боевые хеши в репозитории. Сгенерируйте случайный 256-битный токен и передавайте на сервер только его SHA-256 дайджест:

```bash
# Сгенерировать случайный 256-битный Bearer-токен (секрет, прописывается в CasioBortman)
export CASIO_BEARER_TOKEN="$(openssl rand -hex 32)"

# Вычислить 64-символьный SHA-256 hex-хеш (прописывается на сервере в CASIOMCP_TOKEN_SHA256)
export CASIOMCP_TOKEN_SHA256="$(printf '%s' "$CASIO_BEARER_TOKEN" | shasum -a 256 | awk '{print $1}')"
# На Linux без shasum: printf '%s' "$CASIO_BEARER_TOKEN" | sha256sum | awk '{print $1}'

echo "Token (только для клиента): $CASIO_BEARER_TOKEN"
echo "SHA-256 (env сервера):      $CASIOMCP_TOKEN_SHA256"
```

### 3. Локальный запуск и проверка через `curl`

```bash
CASIOMCP_DB_PATH=/tmp/casio-local/casio.db \
CASIOMCP_TOKEN_SHA256="$CASIOMCP_TOKEN_SHA256" \
java -jar build/libs/casio-mcp-0.0.1-SNAPSHOT.jar
```

Во втором терминале:

```bash
# 1. Публичный health-check (200 OK)
curl -sS http://127.0.0.1:8081/casio/api/v1/health | jq .

# 2. Отправка дневного дампа Lifelog (200 OK)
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

# 3. Получение дневной сводки (200 OK)
curl -sS -H "Authorization: Bearer $CASIO_BEARER_TOKEN" \
  http://127.0.0.1:8081/casio/api/v1/days/2026-12-12 | jq .

# 4. Рукопожатие MCP Streamable HTTP (initialize -> получить Mcp-Session-Id)
SESSION_ID="$(curl -sS -D - -o /dev/null -X POST http://127.0.0.1:8081/casio/mcp \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-03-26","capabilities":{},"clientInfo":{"name":"local-curl","version":"1.0.0"}}}' \
  | awk 'tolower($1)=="mcp-session-id:" {gsub("\r",""); print $2}')"

# 5. Отправка notifications/initialized
curl -sS -i -X POST http://127.0.0.1:8081/casio/mcp \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -H "Mcp-Session-Id: $SESSION_ID" \
  -d '{"jsonrpc":"2.0","method":"notifications/initialized"}'

# 6. Список MCP-инструментов
curl -sS -X POST http://127.0.0.1:8081/casio/mcp \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -H "Mcp-Session-Id: $SESSION_ID" \
  -d '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'

# 7. Вызов инструмента
curl -sS -X POST http://127.0.0.1:8081/casio/mcp \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -H "Mcp-Session-Id: $SESSION_ID" \
  -d '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"get_daily_health_summary","arguments":{}}}'
```

---

## Развёртывание в Docker на Raspberry Pi

В репозитории есть multi-stage [`Dockerfile`](Dockerfile) (`eclipse-temurin:21-jdk-noble` → `eclipse-temurin:21-jre-noble`), [`deploy/docker-compose.yml`](deploy/docker-compose.yml) и конфиг [`deploy/nginx/casio-api-location.conf`](deploy/nginx/casio-api-location.conf).

Особенности конфигурации контейнера:
- Запуск от **непривилегированного пользователя** (`user: "${APP_UID}:${APP_GID}"`).
- Заданы `TMPDIR=/tmp`, `-Djava.io.tmpdir=/tmp` и `-Dorg.sqlite.tmpdir=/tmp`, чтобы нативная библиотека `sqlite-jdbc` корректно распаковывалась без root-прав.
- Ограничение памяти `mem_limit: 512m` и флаг JVM `-XX:MaxRAMPercentage=50.0` (оптимально для Raspberry Pi).
- Порт проброшен только на loopback: `127.0.0.1:8081:8081`.

### 1. Подготовка каталога данных на хосте (Raspberry Pi)
```bash
sudo mkdir -p /var/lib/casio-mcp
sudo chown "${USER}:${USER}" /var/lib/casio-mcp
sudo chmod 750 /var/lib/casio-mcp
```

### 2. Сборка образа и запуск контейнера
```bash
docker build -t casio-mcp:1.0 .
```

Создайте локальный файл `deploy/.env` (**никогда не коммитьте `.env` в git**; подставьте свой сгенерированный SHA-256 хеш):

```dotenv
APP_UID=1000
APP_GID=1000
CASIOMCP_TOKEN_SHA256=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef
CASIOMCP_PROTECT_MCP=false
```

Запустите сервис:

```bash
docker compose -f deploy/docker-compose.yml --env-file deploy/.env up -d
```

### 3. Конфигурация Nginx (ТОЛЬКО `location /casio/api/`)
Подключите [`deploy/nginx/casio-api-location.conf`](deploy/nginx/casio-api-location.conf) внутри вашего `server { ... }` блока на HTTPS `:8443`. Наружу проксируется только `/casio/api/`, а `/casio/mcp` остаётся недоступным извне:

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

> **Примечание:** если когда-нибудь потребуется открыть `/casio/mcp` через Nginx, раскомментируйте блок `location = /casio/mcp` в [`deploy/nginx/casio-api-location.conf`](deploy/nginx/casio-api-location.conf) и **обязательно предварительно** установите `CASIOMCP_PROTECT_MCP=true`, чтобы Bearer-аутентификация распространялась и на MCP-трафик.

---

## Связанный репозиторий

- [**MoshkaBortmanStar/CasioBortman**](https://github.com/MoshkaBortmanStar/CasioBortman) — Android BLE-приложение, подключающееся к Casio G-SHOCK DW-H5600, декодирующее Lifelog и Activity Log и синхронизирующее данные с `casio-mcp`.
