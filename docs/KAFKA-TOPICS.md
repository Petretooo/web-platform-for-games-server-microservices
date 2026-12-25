# Kafka Topics Contract (EVT-03)

Every Kafka topic in the platform is provisioned explicitly by `KafkaTopicConfig` in
`data-aggregation-service` (Spring Kafka admin auto-registration). Nothing relies on implicit
topic creation. The machine-readable manifest is `docs/kafka-topics.json`; `KafkaTopicManifestTest`
verifies the provisioned `NewTopic` beans match the manifest's local profile, and the
`application-prod.yml` profiles carry the prod profile.

## Topics

| Topic | Category | Producer | Consumer | Key |
|---|---|---|---|---|
| `hangmanStatsDataTopic` | lifecycle + analytics | hangman-service | data-aggregation-service | `aggregateId` (game/room id) |
| `ticTacToeStatsDataTopic` | lifecycle + analytics | tictactoe-service | data-aggregation-service | `aggregateId` (room id) |
| `dotsAndBoxesStatsDataTopic` | lifecycle + analytics | dots-and-boxes-service | data-aggregation-service | `aggregateId` (room id) |
| `dataAggregationDataTopic` | status | data-aggregation-service | status consumers | constant `dataAggregationService` |

The per-game topics carry the `game.record.created` lifecycle events (EVT-02) that the
aggregation service counts into stats — one topic per game, so a game can be scaled or
retained independently. The status topic carries the SUCCESS/FAILURE acknowledgements the
aggregation service reports per persisted event.

## Key strategy and ordering

Records are keyed by the stable `aggregateId` (the created room's `gameRoomId` or the created
game's id). Kafka hashes the key to a partition, so:

- **Same-room ordering:** every record for the same room lands on the same partition and is
  consumed in publish order. Tested by the per-producer key-capture tests and by the
  Docker-gated `DataAggregationIntegrationTest` ordering test.
- **Parallelism:** different rooms hash to different partitions, so the aggregation topology
  can consume them in parallel.

The legacy no-aggregate overloads of the producers fall back to the constant game-title key;
all production call sites pass the real aggregate id. Status records keep the constant
`dataAggregationService` key, so the single-partition status topic is sufficient.

## Partitions, replication and retention

| Environment | Per-game topics | Status topic | Retention (per-game / status) |
|---|---|---|---|
| local | 3 partitions, replication 1 | 1 partition, replication 1 | 7 days / 1 day |
| prod | 6 partitions, replication 3 | 1 partition, replication 3 | 30 days / 7 days |

All topics use `cleanup.policy=delete`. Values are driven by `kafka.topics.*` properties:
local defaults in `data-aggregation-service/src/main/resources/application.yml`, prod overrides
in `application-prod.yml`. Kafka Streams internal topics inherit
`spring.kafka.streams.properties.default.replication.factor` (1 local, 3 prod).

## Implicit topic creation

- **Prod:** disabled on every producer via
  `spring.kafka.producer.properties.auto.create.topics.enable: false` in the `application-prod.yml`
  of hangman-service, tictactoe-service, dots-and-boxes-service and data-aggregation-service.
  Topics must exist (provisioned by data-aggregation-service) before producers start.
- **Local:** the compose broker sets `KAFKA_AUTO_CREATE_TOPICS_ENABLE: "false"` and broker
  defaults `KAFKA_NUM_PARTITIONS: 3` / `KAFKA_DEFAULT_REPLICATION_FACTOR: 1`, matching the
  manifest's local profile. Start `data-aggregation-service` before the game services so the
  topics exist.

## Local broker is explicitly non-HA

`docker-compose.yml` runs a single-node KRaft broker (broker + controller in one process,
replication factor 1). That is a deliberate local-development choice, not a production
topology: prod runs a multi-broker cluster with replication factor 3, as provisioned above.
