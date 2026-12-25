# Event Envelope Contract (EVT-02)

Every Kafka `GameRecord` published by the three game producers (hangman, tic-tac-toe,
dots-and-boxes) and every status record reported by the data-aggregation service carries a
versioned event envelope alongside its payload fields. The envelope is the only versioned part
of the wire shape; payload fields (`gameTitle`, `gameMode`, `userId`, `endpoint`, `status`)
evolve additively and are unchanged.

The shared implementation is `com.platform.common.event.EventEnvelope` in `game-commons`.
Contract tests: `EventEnvelopeTest` (game-commons), the per-producer `GameRecordProducerServiceTest`
suites, and `LegacyGameRecordAdapterTest` (data-aggregation).

## Envelope fields

| Field | Type | Meaning |
|---|---|---|
| `eventId` | string (UUID) | Unique per published event. Two publishes of the same logical fact get different ids, so consumers can deduplicate on it. |
| `type` | string | Stable event type: `game.record.created` for creation records, `aggregation.status` for the aggregation service's SUCCESS/FAILURE reports. |
| `schemaVersion` | integer | Envelope version. Producers emit `1` (`EventEnvelope.CURRENT_SCHEMA_VERSION`); consumers accept versions 1..current and reject future versions. |
| `aggregateId` | string | The stable game/room key the event is about — the created room's `gameRoomId` or the created game's id. Never a user name or other PII. |
| `occurredAt` | string | ISO-8601 UTC instant the event occurred (string, so plain Jackson mappers without a Java-time module round-trip it). |
| `correlationId` | string (UUID) | Id of the root event of the causal chain. A root event correlates with itself (`correlationId == eventId`). |
| `causationId` | string (UUID) or `null` | Id of the event that directly caused this one; `null` for root events. |

## Rules

- **No PII.** The envelope carries ids and timestamps only. Producers publish `userId: null`;
  usernames, emails and words never enter the envelope.
- **Root events.** All current producers publish root events: `correlationId` is the event's own
  `eventId` and `causationId` is `null`. When a producer is later triggered by another event
  (e.g. an outbox relay), it must pass the causing event's id as `causationId` and the root id
  as `correlationId` via `EventEnvelope.create(type, aggregateId, correlationId, causationId)`.
- **Unique ids.** `eventId` is generated per publish (`UUID.randomUUID()`); producers must not
  reuse a cached envelope.
- **Versioning.** A breaking envelope change bumps `schemaVersion` and is consumed only after
  the consumer is updated. Consumers reject `schemaVersion > CURRENT_SCHEMA_VERSION` instead of
  silently misreading the record.

## Legacy records (pre-EVT-02)

Records published before this contract existed have no `envelope` field. They are handled by the
documented adapter `LegacyGameRecordAdapter` in the data-aggregation service, applied by
`GameRecordDeserializer` and `GameRecordSerde` after JSON deserialization:

- No envelope → a version-1 envelope is synthesized (`game.record.created`, `aggregateId` = the
  game title, generated `eventId`, `occurredAt` = receipt time). No payload field is changed.
- Envelope with missing `schemaVersion` (deserialized as 0) → treated as version 1.
- Missing `eventId`/`correlationId`/`occurredAt` → filled in.
- `schemaVersion` above the current version → rejected with `IllegalArgumentException`; the
  record is not counted.

## Topics and keys (unchanged)

- `hangmanStatsDataTopic` (key `HANGMAN`), `ticTacToeStatsDataTopic` (key `TICTACTOE`),
  `dotsAndBoxesStatsDataTopic` (key `DOTSANDBOXES`) — creation records.
- `dataAggregationDataTopic` (key `dataAggregationService`) — SUCCESS/FAILURE status records.
