# Web Platform for Games — Backend

Spring Boot microservices backend for a multiplayer games platform
(Tic-Tac-Toe, Hangman, Dots and Boxes, chat, statistics).

- **Frontend repository:** https://github.com/Petretooo/web-platform-for-games-client-side
- **Architecture & service ownership:** [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)
- **Smoke test (BAS-03):** [`docs/smoke-test/`](docs/smoke-test/)
- **Baseline (BAS-01):** [`docs/baseline/`](docs/baseline/)

## Prerequisites

| Tool | Version | How to get it |
|---|---|---|
| JDK | **25** (LTS) | `.java-version` pins 25; `local-stack.sh` uses `$JAVA_HOME`, else the Oracle JDK 25 path, else `java` on `PATH`. JDK 17 **cannot** run the jars (`maven.compiler.release=25`). |
| Maven | **3.10.0** | Not needed globally — use the Maven Wrapper: `./mvnw`. Pinned in `.mvn/wrapper/maven-wrapper.properties`. |
| Docker + Compose | current | For the local infrastructure (MySQL, Kafka, MongoDB, Neo4j). |
| Node.js | **24** | Only for the frontend repo (`.nvmrc` there). |

## Quick start (fresh checkout)

```bash
# 1. Infrastructure (MySQL, Kafka, MongoDB, Neo4j)
docker compose up -d

# 2. Check prerequisites
./local-stack.sh doctor

# 3. Build + start all 12 services (builds jars if missing, waits for
#    HTTP + Eureka registration, rolls back on partial failure)
./local-stack.sh start

# 4. Frontend (separate repo, separate terminal)
cd ../client-side
npm ci
npm start          # http://localhost:3000, proxied to the gateway
```

Then open http://localhost:3000 and sign up. The gateway is at
http://localhost:8080 and Eureka at http://localhost:8761.

## Commands

```bash
./local-stack.sh start    # start all services (idempotent)
./local-stack.sh stop     # stop only processes this script started
./local-stack.sh status   # port / PID / Eureka state per service
./local-stack.sh doctor   # prerequisite checks (Java, wrapper, Docker, jars)
./local-stack.sh restart  # stop, then start

./mvnw -B -ntp verify     # full build: tests + coverage gates (CI does this)
./mvnw -B -ntp package -DskipTests   # jars only (what local-stack.sh runs)
```

Logs: `/tmp/gaming-logs/<service>.log` · PIDs: `/tmp/gaming-pids/<service>.pid`
(override with `LOGS_DIR` / `PID_DIR`).

## Services & ports

| Service | Port | Store | Notes |
|---|---|---|---|
| eureka-server | 8761 | — | Service registry; start first |
| api-gateway | 8080 | — | JWT auth filter; all REST + WS traffic enters here |
| user-service | 8081 | MySQL `social_gaming_platform_user_service` | Users |
| security-service | 8085 | MySQL (same DB as user-service) | Auth / JWT issuance |
| hangman-service | 8082 | MySQL `social_gaming_platform_hangman_service` | Hangman rules, words, ranks |
| tictactoe-service | 8083 | MySQL `social_gaming_platform_tictactoe_service` | Tic-Tac-Toe rules |
| chat-service | 8084 | MongoDB `webplatformchat` | Chat rooms / messages |
| tictactoe-multiplayer-service | 8086 | in-memory | Live Tic-Tac-Toe rooms (STOMP) |
| hangman-multiplayer-service | 8087 | in-memory | Live Hangman rooms (STOMP) |
| data-aggregation-service | 8088 | MySQL `social_gaming_platofrm_stats` | Statistics |
| dots-and-boxes-service | 8089 | Neo4j | Dots and Boxes rules (graph) |
| dots-and-boxes-multiplayer-service | 8090 | in-memory | Live Dots and Boxes rooms (STOMP) |

Infrastructure (Docker Compose): MySQL 8 `:3306`, Kafka `:9092`,
MongoDB `:27017`, Neo4j `:7474` (browser) / `:7687` (Bolt).

## Environment variables

`local-stack.sh` supplies local dev defaults for the secrets below
(only when you have not set them). Real deployments must inject real
values; production (`APP_ENV=production`) refuses the dev defaults.

| Variable | Default | Used by |
|---|---|---|
| `JWT_SECRET` | dev default in `local-stack.sh` | gateway, security, user, game services |
| `INTERNAL_SERVICE_SECRET` | dev default in `local-stack.sh` | inter-service calls |
| `DB_PASSWORD` | `root` | MySQL root (compose only; services never use it) |
| `USER_SERVICE_DB_PASSWORD` | dev default in `local-stack.sh` | user-service (owns the user schema) |
| `HANGMAN_DB_PASSWORD` | dev default in `local-stack.sh` | hangman-service (own schema only) |
| `TICTACTOE_DB_PASSWORD` | dev default in `local-stack.sh` | tictactoe-service (own schema only) |
| `STATS_DB_PASSWORD` | dev default in `local-stack.sh` | data-aggregation-service (own schema only) |
| `NEO4J_PASSWORD` | `rootpass` | dots-and-boxes-service (host-side; compose uses `NEO4J_AUTH`) |
| `NEO4J_USERNAME` | `neo4j` | dots-and-boxes-service |
| `NEO4J_URI` | `bolt://localhost:7687` | dots-and-boxes-service |
| `MONGODB_URI` | `mongodb://localhost:27017/webplatformchat` | chat-service |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | game services (events) |
| `EUREKA_SERVICE_URL` | `http://localhost:8761/eureka` | all services |
| `APP_ENV` | `local` | secret guard (`local` / `production`) |
| `JWT_EXPIRATION` | `86400000` (ms) | security-service |
| `USER_SERVICE_DB_URL` / `HANGMAN_DB_URL` / `TICTACTOE_DB_URL` / `STATS_DB_URL` | per-service `jdbc:mysql://localhost:3306/...` | respective MySQL service |

## Troubleshooting

- **`doctor` says Docker is not running** — start Docker Desktop, then
  `docker compose up -d` and re-run `doctor`.
- **Neo4j container exits** — check `docker compose logs neo4j`. The
  compose file must set `NEO4J_AUTH` only; a bare `NEO4J_PASSWORD`
  is rejected by Neo4j 5 strict validation.
- **Service starts but never registers in Eureka** — check
  `/tmp/gaming-logs/<service>.log`; `local-stack.sh start` prints the
  last 20 lines on readiness failure and rolls back.
- **Port already in use** — `local-stack.sh` refuses to start a service
  on an occupied port and never kills unmanaged processes. Stop the
  other process first, or use `./local-stack.sh stop` for managed ones.
- **Jars missing** — `start` builds them with `./mvnw package
  -DskipTests`; if that fails, run it manually and read the error.
- **Wrong JDK** — `doctor` reports the Java version; point `JAVA_HOME`
  at a JDK 25 installation.
