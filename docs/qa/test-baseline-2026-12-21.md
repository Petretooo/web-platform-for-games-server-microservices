# Test baseline — 2026-12-21 (QA-01)

Archived baseline after the P0 security and authorization work (SEC-01…SEC-06,
CHAT-02). Both suites run clean on JDK 25 / Node 24 locally; CI runs the same
commands (backend: `.github/workflows/backend-verify.yml`, frontend:
`.github/workflows/frontend-ci.yml`).

## Backend

- Command: `mvn -B -ntp verify` (Spotless check, all tests, JaCoCo gates).
- Result: **BUILD SUCCESS** — 13 modules, **608 tests, 0 failures, 0 errors,
  0 skipped**.
- Line coverage (JaCoCo, all modules): **93.3%** (3012/3229 lines).
- Audit: no `@Disabled`/`@Ignore` tests, no `assumeTrue`/`assumeFalse`
  environment gates, no test reads `System.getenv` or hard-codes a live
  Eureka/MySQL/Kafka endpoint — every suite is mock-based and runs offline.

## Frontend

- Commands: `CI=true npm test -- --watchAll=false`, `npm run lint`,
  `npm run build`.
- Result: **6 suites, 30 tests passed**; ESLint **0 errors** (38 pre-existing
  warnings); production build succeeds.
- Audit: no `xit`/`xdescribe`/`*.skip` tests.

## Known non-blocking notes

- Frontend ESLint warnings (unused variables, prop-types) predate this
  baseline and do not fail CI; they are tracked as cleanup, not regressions.
- Backend JaCoCo per-module minimum is 80% lines; all modules pass.
