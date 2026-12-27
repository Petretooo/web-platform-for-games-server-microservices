# Service configuration (INF-01)

Every Spring service declares the same property namespaces and four profiles.
The base `application.yml` holds only deployment-neutral settings (ports,
serializers, timeouts, rate limits) and **requires** every deployment
endpoint as an environment variable — there are no localhost defaults in the
base file. Profile files supply the values:

| Profile | Where localhost defaults live | Use |
|---|---|---|
| `local` (default) | `application-local.yml` — the **only** profile with localhost defaults | Host runs against `docker compose up -d` infrastructure (`./local-stack.sh`) |
| `compose` | `application-compose.yml` — compose service names (`mysql`, `kafka:29092`, `mongo`, `neo4j`, `eureka-server`) | Services running inside the compose network (INF-02) |
| `test` | `application-test.yml` — Eureka disabled, test origins | Hermetic tests: `--spring.profiles.active=test` |
| `prod` | `application-prod.yml` — **no defaults at all** | Production; missing variables fail startup with an unresolved-placeholder error, and `platform.app.env=production` enables the fail-closed guard in `game-commons` (`SecretStartupValidator`) |

`spring.profiles.default: local` in the base file means a bare
`java -jar …` behaves exactly as before; `local-stack.sh` also exports
`SPRING_PROFILES_ACTIVE=local` explicitly.

## Required variables

Secrets are required in every profile (no defaults since SEC-05):

| Variable | Used by |
|---|---|
| `JWT_SECRET` | api-gateway, security-service, chat, multiplayer services, game services |
| `INTERNAL_SERVICE_SECRET` | services with an internal-service guard (empty disables the guard) |
| `*_DB_PASSWORD` / `*_DB_USERNAME` | user-service, hangman-service, tictactoe-service, data-aggregation-service (DB-01 per-service users) |
| `PLATFORM_ALLOWED_ORIGINS` | browser-facing services (gateway, security, chat, multiplayer) — comma-separated, no wildcard |

Deployment endpoints (required outside `local`; `local` supplies localhost
defaults, `compose` supplies service-name defaults):

| Variable | Services |
|---|---|
| `EUREKA_SERVICE_URL` | all (e.g. `http://localhost:8761/eureka` locally) |
| `KAFKA_BOOTSTRAP_SERVERS` | hangman, tictactoe, dots-and-boxes, data-aggregation |
| `USER_SERVICE_DB_URL`, `HANGMAN_DB_URL`, `TICTACTOE_DB_URL`, `STATS_DB_URL` | the matching JDBC service |
| `MONGODB_URI` | chat-service |
| `NEO4J_URI`, `NEO4J_USERNAME`, `NEO4J_PASSWORD` | dots-and-boxes-service |
| `APPLICATION_DOMAIN` | api-gateway, user-service, security-service (Eureka instance hostname) |

Optional, with defaults in the base file: `APP_ENV` (`local`), client
timeouts (`platform.app.client.*`), gateway rate limits
(`PLATFORM_RATE_LIMIT_*`), Kafka topic sizing (`KAFKA_TOPIC_*`).

## Typed properties

`platform.app.*` is bound as typed `PlatformAppProperties` in game-commons
(durations, ints, origin lists) — see
`game-commons/src/main/java/com/platform/common/config/PlatformAppProperties.java`.
Deployment endpoints stay in their native Boot namespaces
(`spring.kafka.*`, `spring.datasource.*`, `spring.data.mongodb.*`,
`spring.neo4j.*`, `eureka.client.*`).

## Production guard

With `platform.app.env=production` (set by the `prod` profile), startup
refuses committed development secrets and any host-only endpoint
(`localhost`, `127.0.0.1`, `host.docker.internal`) in Eureka, Kafka, JDBC,
MongoDB, Neo4j or allowed-origins, listing every offending property.

## Frontend proxy

The Vite dev server proxies `/api` and the four WebSocket paths to the
gateway. The target defaults to `http://localhost:8080` (local dev only);
override with `GATEWAY_TARGET` for non-local runs. Playwright's
`E2E_BASE_URL` already overrides the frontend origin.

## Out of scope here

`k8s/config.yaml` still reaches backing services via `host.docker.internal`
and `APP_ENV=local` — that is the local-kind setup owned by INF-06, not a
production deployment.
