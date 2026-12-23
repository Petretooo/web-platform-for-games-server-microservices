#!/usr/bin/env bash
# Regenerates the published OpenAPI documents (API-04) into docs/openapi/.
#
# Each service's *ApplicationTest boots its context hermetically and writes its
# /v3/api-docs document to target/openapi/<service>.json; this script runs those
# tests and copies the results into docs/openapi/. Run it after any controller or
# DTO change, then commit the regenerated specs. The CI breaking-change check
# (scripts/check-openapi-breaking-changes.py) diffs the regenerated specs against
# the committed baseline.
set -euo pipefail

cd "$(dirname "$0")/.."

MODULES="user-service,security-service,hangman-service,tictactoe-service,dots-and-boxes-service,data-aggregation-service"

./mvnw -B -ntp test -pl "$MODULES" -am \
  -Dtest='*ApplicationTest' -Dsurefire.failIfNoSpecifiedTests=false

mkdir -p docs/openapi
for module in user-service security-service hangman-service tictactoe-service dots-and-boxes-service data-aggregation-service; do
  cp "$module/target/openapi/$module.json" "docs/openapi/$module.json"
done

echo "Published OpenAPI specs to docs/openapi/:"
ls -1 docs/openapi/
