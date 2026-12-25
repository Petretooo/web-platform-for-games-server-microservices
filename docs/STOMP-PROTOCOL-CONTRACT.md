# STOMP Protocol Contract (RT-01)

The wire contract shared by the four STOMP services — hangman, tictactoe,
dots-and-boxes and chat — and the frontend. The machine-readable fixtures in
[`docs/stomp-contract/fixtures.json`](stomp-contract/fixtures.json) are the
single source of truth both sides' tests validate against: the backend
`StompContractFixturesTest` suites (one per STOMP service) check the fixtures
against the live `@MessageMapping` destinations and DTOs, and the frontend
`stompContract.test.js` checks them against the destination helpers in
`src/app/constants/websocket.js` and the constants in
`src/app/utils/stompContract.js`. The backend constants live in
`game-commons`' `com.platform.common.stomp.StompProtocol`.

## Version

- **Protocol version 1.** Payloads without a `version` field are version 1.
- Version 1 keeps the existing wire shapes: payloads are bare DTOs, not
  wrapped in an envelope. The `version`, `sequence` and `actor` fields are
  reserved for the envelope RT-03 will introduce on reconnect; until then
  they are optional and unknown fields are ignored on both sides.
- A payload carrying a `version` other than 1 is dropped by the frontend
  broadcast gate (`parseBroadcast`) instead of being applied. The backend
  ignores unknown fields (`@JsonIgnoreProperties(ignoreUnknown = true)` on
  every STOMP-facing DTO), so a future envelope field never breaks
  deserialization.

## Destinations

Clients connect over SockJS to `/<gameKey>-ws` (chat: `/chat-ws`). Sends go
to `/app/message/...` (the broker strips the `/app` prefix before dispatch);
subscribes go to the topic destinations below. `{gameRoomId}` / `{roomId}`
is the room the client joined.

| Service | Endpoint | Send | Subscribe |
|---|---|---|---|
| hangman | `/hangman-ws` | `/app/message/hangman/{gameRoomId}`, `/app/message/hangman/lobby/{gameRoomId}` | `/hangman/{gameRoomId}`, `/hangman/public/lobby/{gameRoomId}` |
| tictactoe | `/tictactoe-ws` | `/app/message/tictactoe/{gameRoomId}`, `/app/message/tictactoe/lobby/{gameRoomId}` | `/tictactoe/{gameRoomId}`, `/tictactoe/public/lobby/{gameRoomId}` |
| dots-and-boxes | `/dotsandboxes-ws` | `/app/message/dotsandboxes/{gameRoomId}`, `/app/message/dotsandboxes/lobby/{gameRoomId}` | `/dotsandboxes/{gameRoomId}`, `/dotsandboxes/public/lobby/{gameRoomId}` |
| chat | `/chat-ws` | `/app/message/{roomId}` | `/chatroom/{roomId}` |

User-specific destinations under `/user` are scoped to the connected
principal by the broker.

## Message types

Every room payload carries a `status` field from the room vocabulary
`JOIN`, `MESSAGE`, `LEAVE`. Lobby payloads carry `senderStatus` from the
lobby vocabulary `JOIN`, `READY`. Inbound and broadcast shapes per service
are given by the fixtures; the field names differ per game (hangman uses
`userId`/`senderName`, tictactoe and dots-and-boxes use `senderId`, lobby
payloads use `senderUsername`, chat uses `senderName`).

### Snapshot vs delta

- **Chat `JOIN`** is a snapshot: the full persisted history (up to 50
  messages) replaces the visible history.
- **Chat `MESSAGE`** is a delta: the single new message is appended, and a
  delta whose server `id` is already visible is skipped (reconnect replays).
- **Chat `LEAVE`** carries no messages; history is preserved.
- **Game broadcasts** are snapshots of the authoritative state after a move
  (hangman result, tictactoe squares, dots-and-boxes game details). The
  frontend re-fetches the canonical snapshot (REST) after a broadcast
  instead of trusting the broadcast alone.
- **Lobby broadcasts** are snapshots of the two lobby slots.

### Actor and sequence

Sender identity is server-bound from the verified principal (SEC-02), never
trusted from the payload: the handlers overwrite `userId`/`senderName`/
`senderId`/`senderUsername` from the STOMP session principal, and chat
nulls `receiverName`. The reserved `actor` field, when RT-03 introduces the
envelope, will carry this server-bound identity. `sequence` is reserved
for RT-03 ordering/replay on reconnect; version 1 payloads have no
sequence and clients must not assume ordering beyond the broker's
per-destination delivery.

## Errors and unknown event types

- An unknown `status` fails enum deserialization before any handler runs:
  the sender receives a STOMP `ERROR` frame and nothing is broadcast.
- An unknown lobby `senderStatus` is a no-op: the lobby is left untouched
  and the message is broadcast back unchanged.
- The frontend drops malformed JSON, non-object payloads, unsupported
  `version` values and unknown `status`/`senderStatus` values
  (`parseBroadcast` returns null) and keeps its current state. Unknown
  extra fields are ignored.
- A rejected send (e.g. chat text over the limit) arrives as a STOMP error
  frame; the chat room surfaces it instead of failing silently.

## Authorization

Enforced by `StompChannelInterceptor` (game-commons) on every frame:

- `CONNECT` requires `Authorization: Bearer <JWT>`; the token never travels
  in the URL. The verified principal is bound to the session.
- `SUBSCRIBE` is restricted to broker destinations (or `/user/`).
- `SEND` is restricted to `/app/` destinations.
- When a `RoomMembershipChecker` is present, the room id in the last
  destination segment must belong to the principal, for both `SEND` and
  `SUBSCRIBE`.

## Size limits

- STOMP `SEND` payloads are capped at **16,384 bytes**
  (`StompProtocol.MAX_SEND_PAYLOAD_BYTES`); oversized frames are rejected
  before any handler sees them.
- Chat text is additionally capped at **500 characters** (CHAT-05),
  enforced server-side and mirrored in the frontend for feedback.
- Chat history on `JOIN` is capped at 50 messages; chat history paging is
  capped at 100 messages per page.
