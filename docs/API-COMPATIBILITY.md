# API compatibility — API-01 (validated command and response DTOs)

What changed in the REST surface, and what clients can rely on. All
changes are in the backend; the frontend needs no changes.

## Rules now enforced on every REST controller

- **No persistence entities on the wire.** Controllers accept command
  DTOs and return response DTOs (immutable Java records) built by
  explicit mappers. JPA/Neo4j entities never leave a service.
- **Bean Validation everywhere.** Every `@RequestBody` is `@Valid` and
  every controller is `@Validated`, so `@PathVariable` / `@RequestParam`
  constraints apply too.
- **Field-level errors.** Invalid payloads return HTTP 400 with
  `{"status":400,"error":"Validation failed","fieldErrors":[{"field":...,"message":...}]}`
  (sorted by field). API-02 standardized this onto `ProblemDetail`.
- **No sensitive fields.** Password hashes, the Hangman secret word,
  room secret words, and the Dots and Boxes internal graph (boxes /
  players) never appear in responses. The only password-hash endpoint
  remains the internal `/api/v1/users/internal/**` (gateway-blocked).

## Wire shapes preserved

Field names, paths, status codes and response bodies are unchanged
except where noted below. In particular:

- `POST /api/auth/signin` → `JwtResponse` still serializes
  `accessToken`, `tokenType`, `userId`, `username`, and
  `authorities` as `[{"authority": "..."}]` objects.
- `GET /api/v1/users/{username}` / `/id/{id}` / `GET /api/v1/users`
  return `UserResponse` (`userId`, `username`, `email`, `roles` as
  `{roleId, role}` objects) instead of the `User` entity. The password
  hash was already `WRITE_ONLY` and stays absent.
- `POST /api/v1/users` now takes a `CreateUserCommand`
  (`username`, `email`, `password` only). Client-supplied `userId` /
  `roles` are ignored — the server generates the id and assigns
  `ROLE_USER` (SEC-06 behaviour, now enforced by the command shape).
- Hangman game responses keep `id`, `numberTries`, `hiddenWord`,
  `characters`, `users`, `gameStats` — minus `currentWord`, which was
  already `@JsonIgnore`-d. Game stats keep `id`, `isWordFound`,
  `wrongTries`, `gameStart`, `gameEnd`, `gameResult`, `gameId`.
- Tic-Tac-Toe game responses keep `id`, `winnerUsername`, `board`;
  room responses keep `gameRoomId`, `gameRoomName`, `gameTitle`,
  `active`, `firstUser`, `firstUserSymbol`, `secondUser`,
  `secondUserSymbol`. Dots and Boxes game responses keep `id`,
  `winnerUsername`; room responses keep all previously serialized
  fields except the embedded `game`.
- `GET /api/v1/words` returns `WordPageResponse` (`words` as
  `{wordId, wordName, levelDifficulty}`, `pageCount`).
- `GET /api/v1/stats` returns `StatsDto` (`gameTitle`, `gameMode`,
  `popularityCounter`) — unchanged shape, now an immutable record.

## Deliberate removals

- **HATEOAS `_links` / self-links** on hangman game and word responses
  are gone. The links were hardcoded `http://localhost:8080/...`
  URLs that did not match the controller mappings, and no client
  reads them.

## Error model (API-02)

Every REST service (and the gateway) answers failures with an RFC 7807
`ProblemDetail` (`application/problem+json`), built by one shared
`@RestControllerAdvice` in `game-commons` (local copies in
`security-service` and the reactive gateway):

```json
{
  "type": "/errors/validation",
  "title": "Validation failed",
  "status": 400,
  "detail": "One or more request fields are invalid.",
  "instance": "/api/auth/signup",
  "requestId": "…",
  "fieldErrors": [{ "field": "email", "message": "must be a well-formed email address" }]
}
```

- `type` is a stable slug: `validation`, `bad-request`, `unauthorized`,
  `forbidden`, `not-found`, `method-not-allowed`, `conflict`,
  `unsupported-media-type`, `service-unavailable`, `internal-error`.
- `detail` is safe to show users: domain messages for 400/404, generic
  text for 401/403/409/503/500. Causes and stack traces stay in the
  server log, correlated by `requestId`.
- `requestId` is also returned as the `X-Request-Id` response header;
  a client-supplied id is echoed when it is a safe token.
- Mapping: validation → 400 (with `fieldErrors`), bad JSON / bad
  parameter → 400, missing entity / unknown path → 404, duplicate
  username/email → 409, upstream service failure → 503, bad
  credentials → 401, wrong principal → 403, anything else → 500.
- **Deliberate change:** a taken username on `POST /api/auth/signup`
  is now 409 (was 400 with a `ResponseMessage` body). The frontend
  reads `detail` from ProblemDetail bodies.

## Validation highlights

- Auth: username ≤ 20, email ≤ 50 and well-formed, password 8–100.
- User creation: same bounds; password must still be a BCrypt hash
  (checked in the service).
- Room creation / join / leave: room name ≤ 100, ids required.
- Hangman / Tic-Tac-Toe / Dots moves: single-letter tries, non-empty
  sender/message, board `squares` ≤ 9.
- Word creation: `page` ≥ 1, `level` ≥ 1, word name required.
- Word pages: `page` ≥ 1.

## HTTP semantics and pagination (API-03)

- **No more null 200s.** A missing user, game room, or game stats row
  is a 404 `ProblemDetail` (API-02). The user-service internal
  credential lookups behave the same, and security-service treats a
  404 from user-service as "no such user" (free username / unknown
  login), not as an upstream outage.
- **Read-only GETs.** Closing a room (`/gameroom/{roomId}/username/{username}`)
  in the tic-tac-toe and dots-and-boxes multiplayer APIs is now `PUT`
  (was `GET`); no GET endpoint mutates state.
- **Creates return `Location`.** Every 201 now carries the resource
  URI (`/api/v1/games/{game}/{id}`, `/api/v1/multiplayer/{game}/{roomId}`,
  `/api/v1/words/{wordName}`, `/api/v1/users/{userId}`); bodies are
  unchanged.
- **Bounded lists.** Every list endpoint accepts `page` (1-based,
  default 1) and `size` (default 20, max 100) and returns one page;
  out-of-range pages return an empty list. The hangman word pool keeps
  its existing `page`-only contract (10 words per page, sorted by
  name), and the rank lists stay bounded to the top 10, sorted by
  score.

## Out of scope

STOMP/WebSocket relay controllers (`chat`, `*-multiplayer-service`)
are not REST controllers and keep their existing DTOs; their secret
words are already `@JsonIgnore`-d. API-04 (OpenAPI) builds on this.
