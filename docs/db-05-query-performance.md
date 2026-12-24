# DB-05 — JPA fetch plans and transaction scope

Scope: user-service, hangman-service, tictactoe-service, data-aggregation-service.
Prerequisites: DB-03, OBS-02.

## Audit findings (before)

Every service implementation was class-level `@Transactional` (read-write), so pure
reads held write-capable transactions and flushed on exit. List endpoints loaded
entities with LAZY/EAGER associations and let the mapping code trigger one extra
query per row per association (classic N+1):

| Endpoint path | Before (queries for N rows) | Cause |
|---|---|---|
| `GET /users` (user-service) | `1 + N` | `findAll()` + LAZY `User.roles` loaded while mapping to `UserResponse` |
| `GET /rooms` (hangman) | `1 + 2N` | `findByActiveTrue()` + EAGER `firstUserGame` / `secondUserGame` |
| `GET /rooms` (tictactoe) | `1 + 2N` | `findByActiveTrue()` + EAGER `game` and `game.users` |
| `GET /games` (tictactoe) | `1 + N` | `findAll()` + EAGER `TicTacToeGame.users` |
| `HangmanGameStats` loads | `1 + N` | EAGER `HangmanGameStats.game`, never serialized, only read inside service transactions |

Remote `user-service` lookups (`UserServiceClient`) also ran inside write
transactions in the join/close paths. Read paths that fetched users remotely
(e.g. `RankServiceImpl.getMonthlyRankings`) were read-write too.

## Changes

### Transaction scope

- Every service class is now `@Transactional(readOnly = true)` by default.
- Writers are explicitly `@Transactional` (read-write) at method level:
  user create/remove; stats save; alphabet set/save; hangman game
  submit/create/delete; hangman room create/delete/getRoomInfo/toGameRoomInfoDto/
  recordTry/changeGameForUser/join/leave; game-stats save/delete/update;
  multiplayer recordTry; rank save/remove; user-stats save/update/remove;
  word save/delete; tictactoe game create/delete/updateWinner; tictactoe room
  create/delete/join/leave/close.
- `HangmanGameRoomServiceImpl.getRoomInfo` / `toGameRoomInfoDto` deliberately
  stay read-write: resolving a room creates games and stats rows as a side
  effect. `getAllRooms` / `getRoom` are read-only.
- Read-only reads no longer take write locks or flush; remote lookups on read
  paths (rankings, room info) now run in read-only transactions. Write paths
  still call `user-service` before persisting their own rows, so no row lock
  is held while waiting on the remote call in the common case; fully moving
  those lookups out of the transaction would require a separate
  non-transactional fetch bean and is left as a follow-up.

### Fetch plans

- `UserRepository.findAllWithRoles()` — `LEFT JOIN FETCH u.roles`.
- `HangmanGameRoomRepository.findActiveWithGames()` — fetch-joins both
  player games.
- `TicTacToeGameRoomRepository.findActiveWithGameAndUsers()` — fetch-joins
  `game` and `game.users`.
- `TicTacToeGameRepository.findAllWithUsers()` — fetch-joins `users`.
- `HangmanGameStats.game` changed EAGER → LAZY (never serialized; only read
  inside service transactions).
- Remaining EAGER associations are intentional: `HangmanGame.characters` /
  `users` are serialized in game payloads, and room→game links are needed on
  single-entity loads. The list endpoints above no longer pay per-row cost
  for them.

After: each list endpoint issues **1 query** regardless of row count.

## Verification

- `TransactionScopeTest` in each module asserts via
  `AnnotationTransactionAttributeSource` that reads are read-only and writers
  are read-write, so a future blanket `@Transactional` fails the build.
- Existing service tests updated to the new fetch-join repository methods.
- `./mvnw verify` green (see commit).

## Query counts and p95 — measurement status

Query counts above are structural (derived from fetch types and the queries
each association triggers), not live measurements. **p95 latency was not
measured locally**: Docker is unavailable on the development machine, so the
Testcontainers-backed integration tests and the full stack cannot run there.
To measure in CI / on a Docker host:

1. Start the stack (`local-stack.sh`), seed N rooms/games/users.
2. Enable `spring.jpa.properties.hibernate.generate_statistics=true` (or count
   statements via the MySQL general/slow log) and hit the list endpoints
   above repeatedly; record statement count per request and p95 response time
   before/after on the same seed.
3. Expect statement count to drop from `1 + kN` to `1` per list endpoint;
   p95 should fall with it, but the number must come from that run — do not
   quote a p95 from this document.
