#!/usr/bin/env bash
#
# BAS-01 — Record a reproducible baseline for the Web Platform for Games.
#
# Captures, with real exit codes (never assumed pass rates):
#   - pinned commits of both repos
#   - JDK / Maven / Node / npm / Docker / OS versions
#   - effective POM and dependency trees (backend)
#   - backend `mvn verify` and frontend `npm test` + `npm run build` outputs
#
# Usage:  ./docs/baseline/record-baseline.sh [output-dir]
# Default output: docs/baseline/<YYYY-MM-DD-HHMM>/
# Full logs land in <output-dir>/logs/; a summary with exit codes is written
# to <output-dir>/baseline.md. The script exits non-zero if any step fails,
# so a recorded baseline always states what actually happened.
set -u

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
FRONTEND="$(cd "$ROOT/../client-side" && pwd)"
OUT="${1:-$ROOT/docs/baseline/$(date +%Y-%m-%d-%H%M)}"
LOGS="$OUT/logs"
mkdir -p "$LOGS"

export JAVA_HOME="$(/usr/libexec/java_home -v 25 2>/dev/null || echo "$JAVA_HOME")"
export PATH="$JAVA_HOME/bin:$PATH"

run_step() { # name command...
  local name="$1"; shift
  echo "== $name"
  "$@" >"$LOGS/$name.log" 2>&1
  echo "$?" >"$LOGS/$name.exit"
  echo "   exit: $(cat "$LOGS/$name.exit")"
}

{
  echo "# Baseline — $(date '+%Y-%m-%d %H:%M %Z')"
  echo
  echo "## Pinned commits"
  echo "- backend:  $(git -C "$ROOT" rev-parse HEAD) ($(git -C "$ROOT" log -1 --format='%s'))"
  echo "- frontend: $(git -C "$FRONTEND" rev-parse HEAD) ($(git -C "$FRONTEND" log -1 --format='%s'))"
  echo
  echo "## Toolchain"
  echo "- OS: $(uname -srm)"
  echo "- JDK: $(java -version 2>&1 | head -1)"
  echo "- Maven: $(mvn -version 2>/dev/null | head -1)"
  echo "- Node: $(node --version 2>/dev/null || echo 'not found')"
  echo "- npm: $(npm --version 2>/dev/null || echo 'not found')"
  echo "- Docker: $(docker --version 2>/dev/null || echo 'not found')"
  echo
  echo "## Steps (exit codes are recorded, not assumed)"
  echo "| Step | Exit code | Log |"
  echo "|---|---|---|"
} >"$OUT/baseline.md"

run_step versions java -version
run_step effective-pom mvn -q help:effective-pom -Doutput="$LOGS/effective-pom.xml"
run_step dependency-tree mvn -q dependency:tree -DoutputType=text -Doutput="$LOGS/dependency-tree.txt"
run_step backend-verify mvn verify
run_step frontend-test env FRONTEND="$FRONTEND" bash -c 'cd "$FRONTEND" && CI=true npm test -- --watchAll=false'
run_step frontend-build env FRONTEND="$FRONTEND" bash -c 'cd "$FRONTEND" && npm run build'

for name in versions effective-pom dependency-tree backend-verify frontend-test frontend-build; do
  echo "| $name | $(cat "$LOGS/$name.exit") | logs/$name.log |" >>"$OUT/baseline.md"
done

{
  echo
  echo "## Known limitations"
  echo "- Backend tests are hermetic (mocked repositories / excluded persistence"
  echo "  auto-configurations); they do not exercise live MySQL/MongoDB/Kafka/Neo4j."
  echo "- Frontend tests run under jsdom; WebSocket behaviour is covered by unit"
  echo "  tests of the pure reducers/helpers, not by a live browser session."
  echo "- Effective POM and dependency tree are recorded in logs/ for inspection."
} >>"$OUT/baseline.md"

echo "Baseline written to $OUT/baseline.md"
overall=0
for name in versions effective-pom dependency-tree backend-verify frontend-test frontend-build; do
  [ "$(cat "$LOGS/$name.exit")" -ne 0 ] && overall=1
done
exit "$overall"
