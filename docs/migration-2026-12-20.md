# Migration notes — Java 25 / Spring Boot 4.2.1 / Spring Cloud 2026.0.1

Date: 20 Dec 2026. Tickets: MIG-01, MIG-02, MIG-03, MIG-04.
Scope: `web-platform-for-games-server-microservices` (13 modules). The frontend
(`client-side`) is untouched by these tickets.

## Versions before → after

| Component | Before | After |
|---|---|---|
| Java (compiler release) | 17 | 25 (LTS) |
| Spring Boot | 3.5.16 | 4.2.1 |
| Spring Framework | 6.x | 7.1.1 |
| Spring Cloud | 2025.0.3 | 2026.0.1 (Paddington) |
| Lombok | 1.18.36 | 1.18.48 (JDK 25-compatible) |
| JJWT | mixed 0.9.1 / 0.11.5 | 0.13.0, one family |
| Flyway | flyway-core 11.x (auto-config via Boot 3.5) | flyway-core 12.11.0 + `spring-boot-starter-flyway` |

All versions are pinned once in the parent POM
(`maven.compiler.release`, `spring.boot.dependencies.version`,
`spring.cloud-version`, `lombok.version`); modules inherit them.

## MIG-01 — Dependency audit

Method: inspected every module POM and the effective dependency tree
(`mvn dependency:tree`), and verified usage by searching the code for imports
of each candidate dependency before removing anything.

Removed as proven-unused:

- JJWT 0.9.1 from hangman, tictactoe, dots-and-boxes and user services
  (no code imported it; JWT validation lives in game-commons / security-service).
- `spring-boot-starter-data-mongodb`, HATEOAS, websocket, aspectjweaver,
  commons-lang3, rest-assured, explicit mockito/assertj from security-service.
- Unused libraries from user, tictactoe, hangman and dots-and-boxes services;
  unused HATEOAS starter from data-aggregation-service.
- Dead `rest-assured` pin from the parent `dependencyManagement`.
- Duplicate `spring-boot-starter-test` declarations in five modules
  (the parent POM already provides it to every module).
- security-service: `spring-boot-starter-data-jpa`, `hibernate-jpamodelgen`,
  `mysql-connector-j`, `postgresql`, `spring-boot-starter-kafka`,
  `spring-kafka-test`, `spring-security-test` — the module declares no JPA
  entity/repository, has no Kafka listener/producer, and opens no datasource.
- Sleuth/Zipkin (removed upstream in the Spring Cloud 2026.0.x train).

Kept deliberately:

- PostgreSQL driver in the four MySQL services (hangman, tictactoe, user,
  data-aggregation): the commented-out PostgreSQL URLs in `application.yml`
  are a supported dialect alternative, not dead code.
- HATEOAS in hangman, tictactoe and dots-and-boxes: `RepresentationModel` /
  `Link` are used by the models and APIs.
- `flyway-core` + `flyway-mysql` in the four Flyway modules (see below).

No dependency was upgraded without a compatibility check: the Boot 4.2.1 /
Cloud 2026.0.1 / Java 25 train was selected as the supported LTS generation,
and the full reactor verify (below) is the compatibility evidence.

## MIG-02 — Java baseline

- `maven.compiler.release` 17 → 25 in the parent POM; every module migrated
  individually (one commit per module, 17:39–18:04 on 20 Dec).
- Lombok pinned to 1.18.48 via parent `dependencyManagement` (a plain
  `lombok.version` property does not override the imported Boot BOM).
- Verified on JDK 25.0.4: full `mvn verify` passes (541 tests, 0 failures).

Rollback: the migration is discrete per-module commits on top of `b961f66`
(Boot 3.5.16 / Java 17). Roll back a single module with
`git revert <module-commit>`, or the whole migration with
`git revert 8925c5f..bac10b3` (or `git checkout b961f66`). The pre-migration
baseline compiles on JDK 17 (`mvn -o compile` verified 21 Dec); its full
test suite was already non-hermetic before the migration (context tests
required a live MySQL), which this migration fixes — see MIG-03.

## MIG-03 — Spring Boot / Spring Cloud

- Boot 3.5.16 → 4.2.1 and Cloud 2025.0.3 → 2026.0.1 in the parent POM;
  all 13 modules migrated.
- Breaking changes handled:
  - Auto-configuration packages moved: `org.springframework.boot.autoconfigure.*`
    → `org.springframework.boot.{jdbc,hibernate,data.jpa,flyway}.autoconfigure.*`.
    The six `*ApplicationTest` context tests were updated to the Boot 4 names
    and made hermetic (repositories mocked, persistence auto-configurations
    excluded), so `mvn verify` no longer needs MySQL/MongoDB/Kafka running.
  - `RestTemplate` (deprecated in Framework 7.1) → `RestClient` +
    `@HttpExchange` declarative clients in all seven client configs.
  - Flyway 12 removed its Spring auto-config from `flyway-core`; added
    `spring-boot-starter-flyway` to hangman, tictactoe, user and
    data-aggregation services so migrations run on startup again.
  - Boot 4 no longer manages `hibernate-jpamodelgen` / `rest-assured` in its
    BOM; `hibernate-jpamodelgen` 7.4.18.Final is pinned in the parent
    `dependencyManagement` (the rest-assured pin was dead and removed).
  - Kafka auto-configuration lives in `spring-boot-kafka` (pulled by the
    starter); bare `spring-kafka` dependencies were replaced by starters.
  - Spring Cloud Sleuth/Zipkin removed upstream; commented-out Sleuth/Zipkin
    dependencies removed from eureka-server.
- Verified: `mvn verify` on JDK 25.0.4 — all 13 modules SUCCESS, 541 tests,
  0 failures, Spotless and JaCoCo checks pass.

## MIG-04 — JWT library and Spring Security APIs

- One JJWT family, 0.13.0 (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`), in
  game-commons, security-service and api-gateway. JJWT 0.9.1 (EOL, fails on
  JDK 11+ for missing `javax.xml.bind`) and the stray 0.11.5 declaration are
  gone; no duplicate JWT declarations remain.
- Token compatibility strategy: unchanged. Tokens are HS512, signed with the
  shared `JWT_SECRET`, subject = username, with the existing expiration
  policy. JJWT 0.13.0 parses/verifies the same HS512 JWS format, so tokens
  issued before the migration verify after it and vice versa (same secret,
  same algorithm, same claims). No claim or algorithm change was made.
- Tests: `JwtProviderTest` (valid/expired/tampered/wrong-secret/malformed),
  `JwtTokenValidatorTest` (valid/null/blank/malformed/expired/wrong-secret/
  missing-subject/blank-secret), `JwtAuthTokenFilterTest`,
  `JwtAuthEntryPointTest`, `JwtHandshakeInterceptorTest` and
  `JwtHandshakeAutoConfigurationTest` all pass in the full verify.
