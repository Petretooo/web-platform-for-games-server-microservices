# Architecture — Web Platform for Games

Snapshot of the running system (verified against `application.yml` files,
`GatewayConfig.java`, and `docker-compose.yml` on 2026-12-22).

## Overview

```mermaid
flowchart LR
    FE["Frontend (React 17, CRA 4)<br/>:3000"] -->|"REST + SockJS/STOMP<br/>(dev proxy)"| GW["api-gateway :8080<br/>JWT AuthenticationFilter"]
    GW -->|"lb:// via Eureka"| US["user-service :8081"]
    GW -->|"lb:// via Eureka"| SS["security-service :8085"]
    GW -->|"lb:// via Eureka"| HS["hangman-service :8082"]
    GW -->|"lb:// via Eureka"| TS["tictactoe-service :8083"]
    GW -->|"lb:// via Eureka"| CS["chat-service :8084"]
    GW -->|"lb:// via Eureka"| DA["data-aggregation-service :8088"]
    GW -->|"lb:// via Eureka"| DB["dots-and-boxes-service :8089"]
    GW -->|"/tictactoe-ws/**"| TTM["tictactoe-multiplayer :8086"]
    GW -->|"/hangman-ws/**"| HGM["hangman-multiplayer :8087"]
    GW -->|"/chat-ws/**"| CS
    GW -->|"/dotsandboxes-ws/**"| DBM["dots-and-boxes-multiplayer :8090"]
    US --> MYSQL[("MySQL :3306")]
    SS --> MYSQL
    HS --> MYSQL
    TS --> MYSQL
    DA --> MYSQL
    CS --> MONGO[("MongoDB :27017")]
    DB --> NEO[("Neo4j :7687")]
    HS -.->|"Kafka events"| KAFKA[("Kafka :9092")]
    TS -.->|"Kafka events"| KAFKA
    DB -.->|"Kafka events"| KAFKA
    KAFKA -.-> DA
    US -.->|"registers"| EU["eureka-server :8761"]
    SS -.->|"registers"| EU
    HS -.->|"registers"| EU
    TS -.->|"registers"| EU
    CS -.->|"registers"| EU
    DA -.->|"registers"| EU
    DB -.->|"registers"| EU
    TTM -.->|"registers"| EU
    HGM -.->|"registers"| EU
    DBM -.->|"registers"| EU
    GW -.->|"registers"| EU
```

## Gateway routes

Defined in `api-gateway/src/main/java/gateway/config/GatewayConfig.java`.
REST routes enforce JWT via `AuthenticationFilter`; WebSocket routes are
unfiltered at the gateway (browsers cannot set `Authorization` headers
on SockJS handshakes).

| Path | Target |
|---|---|
| `/api/v1/games/tictactoe/**`, `/api/v1/multiplayer/tictactoe/**` | tictactoe-service |
| `/api/v1/games/hangman/**`, `/api/v1/game/stats/**`, `/api/v1/alphabet/**`, `/api/v1/rank/**`, `/api/v1/words/**`, `/api/v1/multiplayer/hangman/**` | hangman-service |
| `/api/v1/users/**` | user-service |
| `/api/auth/**` | security-service |
| `/api/v1/stats/**` | data-aggregation-service |
| `/api/v1/games/dotsandboxes/**`, `/api/v1/multiplayer/dotsandboxes/**` | dots-and-boxes-service |
| `/tictactoe-ws/**` | tictactoe-multiplayer-service |
| `/hangman-ws/**` | hangman-multiplayer-service |
| `/chat-ws/**` | chat-service |
| `/dotsandboxes-ws/**` | dots-and-boxes-multiplayer-service |

## Service ownership

| Service | Owns | Store |
|---|---|---|
| eureka-server | Service discovery | — |
| api-gateway | Routing, JWT enforcement | — |
| user-service | User accounts | MySQL `social_gaming_platform_user_service` |
| security-service | Auth, JWT issuance, roles | MySQL (shared DB with user-service) |
| hangman-service | Hangman rules, word lists, ranks | MySQL `social_gaming_platform_hangman_service` |
| tictactoe-service | Tic-Tac-Toe rules | MySQL `social_gaming_platform_tictactoe_service` |
| chat-service | Chat rooms and messages | MongoDB `webplatformchat` |
| tictactoe-multiplayer-service | Live Tic-Tac-Toe rooms | in-memory |
| hangman-multiplayer-service | Live Hangman rooms | in-memory |
| data-aggregation-service | Statistics aggregation | MySQL `social_gaming_platofrm_stats` |
| dots-and-boxes-service | Dots and Boxes rules (graph) | Neo4j |
| dots-and-boxes-multiplayer-service | Live Dots and Boxes rooms | in-memory |

Multiplayer services hold live room state in memory and publish game
events to Kafka; `data-aggregation-service` consumes them for statistics.
Single-player game services own their rules and persistence.

## Local infrastructure

`docker-compose.yml` runs MySQL 8, Kafka 3.9 (KRaft, no ZooKeeper),
MongoDB 7, and Neo4j 5. Schemas are created by Flyway / `createDatabaseIfNotExist`
at service start. Start with `docker compose up -d`, then
`./local-stack.sh start` (see the root README).
