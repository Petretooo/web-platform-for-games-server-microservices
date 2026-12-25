# Bounded Contexts and Data Ownership (ARC-01)

The machine-readable source of truth for this map is `docs/context-map.json`, verified by
`ContextMapTest` in `game-commons` against the actual `application.yml` files. This document
explains the decisions behind it. Verified against the codebase on 2026-12-26.

## Contexts

| Context | Modules | Store | Source of truth |
|---|---|---|---|
| **Identity** | `user-service`, `security-service` | MySQL `social_gaming_platform_user_service` (owned by `user-service` only) | User id, username, email, password hash, roles and permissions. JWT issuance/validation policy lives in `security-service`, which persists nothing. |
| **Games** | `hangman-service`, `tictactoe-service`, `dots-and-boxes-service` | One store per game: MySQL `social_gaming_platform_hangman_service`, MySQL `social_gaming_platform_tictactoe_service`, Neo4j (dots-and-boxes) | Room state, capacity, turn and board; accepted moves and their idempotency results; hangman completion, rank and per-game statistics. |
| **Matchmaking (live play)** | `hangman-multiplayer-service`, `tictactoe-multiplayer-service`, `dots-and-boxes-multiplayer-service` | In-memory only | Nothing persisted. Live room state is re-derived from the owning game service on every broadcast. |
| **Chat** | `chat-service` | MongoDB `webplatformchat` | Chat rooms and message history. |
| **Analytics** | `data-aggregation-service` | MySQL `social_gaming_platofrm_stats` | Derived popularity counters only. Never a source of truth for games or identity. |
| **Platform** (supporting, not a bounded context) | `api-gateway`, `eureka-server`, `game-commons` | None | Routing and JWT enforcement (gateway), service discovery (Eureka), shared kernel (game-commons: error handling, JWT, STOMP protocol, `RoomStateMachine`, `EventEnvelope`). |

## Data ownership

Every persisted type has exactly one owning context (see `ownedData` in the manifest):

- **Identity** owns `User`, `Role`, `Permission` and the `UserRole` / `RolePermission` join
  tables. Other contexts reference users by **id only**; usernames shown in game/chat payloads
  are resolved over HTTP at read time, never copied into another context's store.
- **Games** owns all game and room aggregates, including `AcceptedMove` / `ProcessedMove`
  idempotency records and hangman's `GameCompletion` ledger. Hangman's `UserStats` and
  `Ranking` are player-facing statistics but live in the Games context today; they are a
  candidate for a future split into a dedicated player-stats context (see Open decisions).
- **Matchmaking** owns no data. The relay's in-memory lobby state is a cache of the game
  service's persisted room (GAME-13); if a relay restarts, state is rebuilt from the game
  service, never from the relay.
- **Chat** owns `Message` documents only.
- **Analytics** owns `Stats` rows only. They are derived from Kafka events and may be rebuilt
  by replay; they must never be read back as game or identity truth.

## Synchronous dependencies

The synchronous dependency graph is a DAG. Identity is the only context every other context
may call; analytics is called by nobody synchronously.

```mermaid
flowchart LR
    FE[Frontend] --> GW[api-gateway]
    GW --> US[user-service]
    GW --> SS[security-service]
    GW --> HS[hangman-service]
    GW --> TS[tictactoe-service]
    GW --> DB[dots-and-boxes-service]
    GW --> CS[chat-service]
    GW --> DA[data-aggregation-service]
    GW --> HM[hangman-multiplayer]
    GW --> TM[tictactoe-multiplayer]
    GW --> DM[dots-and-boxes-multiplayer]
    SS --> US
    HS --> US
    TS --> US
    DB --> US
    HM --> US
    HM --> HS
    TM --> US
    TM --> TS
    DM --> US
    DM --> DB
    CS --> US
    CS --> HS
    CS --> TS
    CS --> DB
```

Rules:

1. Game services call only `user-service` synchronously. They never call another game service.
2. Matchmaking relays call only `user-service` and their own game service, and persist nothing.
3. Chat calls `user-service` and the game services for membership checks only; it never writes
   outside its own store.
4. `game-commons` is a shared kernel: contexts may depend on it; it depends on no context and
   owns no data.

## Asynchronous dependencies

Cross-context data flows over Kafka (EVT-02 envelope, EVT-03 topic manifest):

- Game services publish `game.record.created` events on their per-game topics
  (`hangmanStatsDataTopic`, `ticTacToeStatsDataTopic`, `dotsAndBoxesStatsDataTopic`).
- `data-aggregation-service` consumes them into `Stats` and reports SUCCESS/FAILURE on
  `dataAggregationDataTopic`; game services listen to that status topic via `StatusListener`.
  This feedback loop is asynchronous only — no synchronous call to analytics exists.

## Business invariants and who enforces them

| Invariant | Enforced by | Ticket |
|---|---|---|
| Room capacity 2, turn order, board truth | Owning game service (locked / version-CAS) | GAME-11, GAME-12 |
| Room state transitions (CREATED → WAITING → READY → RUNNING → FINISHED / ABANDONED / EXPIRED) | Owning game service via `RoomStateMachine`; relays rebuild broadcasts from persisted state | GAME-13 |
| Duplicate `moveId` returns stored result; stale `expectedVersion` rejected | Owning game service | GAME-14 |
| Completion applied exactly once (stats, rank, outbox) | `GameCompletionService` in hangman-service | GAME-15 |
| Username/email uniqueness, role assignment | `user-service` | — |
| Event envelope, topic partitions/retention | Producers / `KafkaTopicConfig` | EVT-02, EVT-03 |

Relays must never re-decide any of these: they forward to the game service and broadcast its
answer. If a relay and a game service disagree, the game service wins.

## Forbidden cross-schema access

- No service may read or write another context's database, schema, collection or graph
  directly — no cross-schema joins, no shared JDBC/Mongo/Neo4j credentials. Each MySQL schema
  is owned by exactly one module (see the manifest's `modules` list).
- `security-service` must hold no datasource (DB-01 removed its JPA starters); it reaches user
  data only through `user-service` over HTTP.
- No synchronous call to `data-aggregation-service` from any other service.
- No synchronous call between different game services.
- Matchmaking relays must not persist room, game or player state.
- Chat must not write game or identity data; game services must not write chat data.
- Analytics must not be treated as a source of truth.
- `game-commons` must not own data or depend on any context's store, repository or client.

## Open decisions (recorded, not blocking)

- **Hangman stats/rank split:** `UserStats` / `Ranking` / `HangmanGameStats` live in
  `hangman-service`. If a second game needs player-facing stats, extract a player-stats
  context instead of duplicating the tables per game.
- **Matchmaking as a queue:** today "matchmaking" is room lobby/join/ready, not a queue.
  A future queue-based matchmaker would be a new context that writes only room membership
  intents to the game services, never game state.
- **Shared JWT secret:** `security-service` and `api-gateway` share `JWT_SECRET` as
  configuration, not data. Rotating it is a coordinated config change, not a data migration.
