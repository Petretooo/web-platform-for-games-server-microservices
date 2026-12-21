# Baseline — 2026-12-21 15:52 EET

## Pinned commits
- backend:  a44f00525ffada81ebb223d02650ceb653fdf8df (Fix local-stack.sh default JDK: 17 -> 25 (release-25 jars crash on JDK 17))
- frontend: 91be03c6c5428a194dbec102d20bcf3c0d388793 (Fix P0 CHAT-01/FE-01/FE-02: chat snapshot/delta handling, immutable game UI state, single canonical outcome popup)

## Toolchain
- OS: Darwin 27.0.0 arm64
- JDK: java version "25.0.4" 2026-07-21 LTS
- Maven: Apache Maven 3.10.0 (c43a36b8d67be7e0805a411bc0898af1a51f5472)
- Node: v24.22.1
- npm: 11.19.1
- Docker: Docker version 29.8.2, build 7fc2dff

## Steps (exit codes are recorded, not assumed)
| Step | Exit code | Log |
|---|---|---|
| versions | 0 | logs/versions.log |
| effective-pom | 0 | logs/effective-pom.log |
| dependency-tree | 0 | logs/dependency-tree.log |
| backend-verify | 0 | logs/backend-verify.log |
| frontend-test | 0 | logs/frontend-test.log |
| frontend-build | 0 | logs/frontend-build.log |

## Known limitations
- Backend tests are hermetic (mocked repositories / excluded persistence
  auto-configurations); they do not exercise live MySQL/MongoDB/Kafka/Neo4j.
- Frontend tests run under jsdom; WebSocket behaviour is covered by unit
  tests of the pure reducers/helpers, not by a live browser session.
- Effective POM and dependency tree are recorded in logs/ for inspection.
