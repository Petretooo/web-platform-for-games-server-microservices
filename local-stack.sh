#!/usr/bin/env bash
#
# Starts (or stops) the whole gaming platform locally for development.
#
#   ./local-stack.sh start    # build jars if missing, start every service,
#                             # wait for HTTP + Eureka registration
#   ./local-stack.sh stop     # stop only processes this script started
#   ./local-stack.sh status   # show port / PID / Eureka state per service
#   ./local-stack.sh doctor   # check prerequisites before starting
#   ./local-stack.sh restart  # stop, then start
#
# Prerequisites: docker compose up -d   (MySQL, Kafka, MongoDB, Neo4j)
# Logs land in $LOGS_DIR (default /tmp/gaming-logs), one file per service.
# PIDs land in $PID_DIR (default /tmp/gaming-pids), one file per service.
#
# BAS-06: readiness is HTTP + Eureka registration, not port-only; child
# PIDs are tracked and verified before any kill; interrupted or partial
# starts roll back only the processes this run started; `doctor` reports
# prerequisite problems before anything is launched.
set -u

ROOT="$(cd "$(dirname "$0")" && pwd)"
# Project targets Java 25 (maven.compiler.release=25); JDK 17 cannot run the jars.
if [ -n "${JAVA_HOME:-}" ] && [ -x "${JAVA_HOME}/bin/java" ]; then
	JAVA_BIN="${JAVA_HOME}/bin/java"
elif [ -x "/Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home/bin/java" ]; then
	JAVA_BIN="/Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home/bin/java"
else
	JAVA_BIN="$(command -v java || echo java)"
fi
LOGS_DIR="${LOGS_DIR:-/tmp/gaming-logs}"
PID_DIR="${PID_DIR:-/tmp/gaming-pids}"
HEAP="${HEAP:--Xmx384m}"
EUREKA_URL="${EUREKA_URL:-http://localhost:8761}"
INFRA_SERVICES="mysql kafka mongo neo4j"

# Remember which secrets the caller actually set, before the dev defaults
# below mask them (doctor reports this, never the values).
JWT_SECRET_WAS_SET="${JWT_SECRET:+1}"
INTERNAL_SERVICE_SECRET_WAS_SET="${INTERNAL_SERVICE_SECRET:+1}"
DB_PASSWORD_WAS_SET="${DB_PASSWORD:+1}"
NEO4J_PASSWORD_WAS_SET="${NEO4J_PASSWORD:+1}"

# SEC-05: application.yml files carry no secret defaults anymore. Local runs
# get reproducible development credentials from here (only when the caller
# did not set them); real deployments must inject real values via the
# environment, and production refuses to start on these defaults.
export JWT_SECRET="${JWT_SECRET:-n4VTUMtDkF8yz4VWAvUaN31PDls8nrm0MbtmxAIBaA2MZWE3h2BtYpNnMuebUv8Agxs0q0ga5IE1JKNZvfeuZA}"
export INTERNAL_SERVICE_SECRET="${INTERNAL_SERVICE_SECRET:-dev-internal-secret-change-me}"
export DB_PASSWORD="${DB_PASSWORD:-root}"
# DB-01: per-service least-privilege DB passwords, matching the dev
# defaults in docker-compose.yml / mysql/init/01-per-service-users.sh.
# security-service intentionally has none (no datasource).
export USER_SERVICE_DB_PASSWORD="${USER_SERVICE_DB_PASSWORD:-dev-user-service-password}"
export HANGMAN_DB_PASSWORD="${HANGMAN_DB_PASSWORD:-dev-hangman-password}"
export TICTACTOE_DB_PASSWORD="${TICTACTOE_DB_PASSWORD:-dev-tictactoe-password}"
export STATS_DB_PASSWORD="${STATS_DB_PASSWORD:-dev-stats-password}"
export NEO4J_PASSWORD="${NEO4J_PASSWORD:-rootpass}"

# INF-01: host runs use the local profile (localhost defaults for Eureka,
# Kafka, JDBC, MongoDB and Neo4j). The base application.yml also defaults
# to it, but set it explicitly so a caller-supplied SPRING_PROFILES_ACTIVE
# cannot silently switch a local run to compose/prod endpoints.
export SPRING_PROFILES_ACTIVE="${SPRING_PROFILES_ACTIVE:-local}"
export APP_ENV="${APP_ENV:-local}"

# module:port pairs, in start order (eureka first, gateway last)
SERVICES=(
	"eureka-server:8761"
	"user-service:8081"
	"security-service:8085"
	"hangman-service:8082"
	"tictactoe-service:8083"
	"chat-service:8084"
	"tictactoe-multiplayer-service:8086"
	"hangman-multiplayer-service:8087"
	"data-aggregation-service:8088"
	"dots-and-boxes-service:8089"
	"dots-and-boxes-multiplayer-service:8090"
	"api-gateway:8080"
)

# PIDs started by this run only; rollback/interrupt handling touches these.
STARTED_PIDS=()

port_up() { nc -z localhost "$1" 2>/dev/null; }

http_ok() { # url
	if command -v curl >/dev/null 2>&1; then
		curl -fsS --max-time 3 "$1" >/dev/null 2>&1
	else
		return 1
	fi
}

# True when $1 (module name, e.g. user-service) is registered in Eureka.
# Eureka upper-cases application names in the registry, so match case-insensitively.
eureka_registered() { # module
	local module="$1" body
	if ! command -v curl >/dev/null 2>&1; then
		return 1
	fi
	body="$(curl -fsS --max-time 3 -H 'Accept: application/json' "$EUREKA_URL/eureka/apps" 2>/dev/null)" || return 1
	if command -v python3 >/dev/null 2>&1; then
		printf '%s' "$body" | python3 -c '
import json, sys
try:
    apps = json.load(sys.stdin)["applications"]["application"]
except Exception:
    sys.exit(1)
name = sys.argv[1].upper()
for app in apps:
    if app.get("name", "").upper() == name:
        for inst in app.get("instance", []):
            if inst.get("status") == "UP":
                sys.exit(0)
sys.exit(1)
' "$module"
	else
		printf '%s' "$body" | grep -qi "\"name\":\"$module\""
	fi
}

pid_alive() { [ -n "${1:-}" ] && kill -0 "$1" 2>/dev/null; }

# True when $1 is a live process whose command line runs $2's jar.
pid_is_managed() { # pid module
	local pid="$1" module="$2" cmd
	pid_alive "$pid" || return 1
	cmd="$(ps -p "$pid" -o command= 2>/dev/null)" || return 1
	case "$cmd" in
		*"$module-"*.jar*) return 0 ;;
		*) return 1 ;;
	esac
}

# Wait for a service: port open, and (except eureka itself) registered in Eureka.
wait_for_service() { # module port timeout_s
	local module="$1" port="$2" timeout="${3:-150}"
	if ! wait_for_port "$port" "$module" "$timeout"; then
		return 1
	fi
	if [ "$module" != "eureka-server" ]; then
		if ! wait_for_eureka "$module" "$timeout"; then
			return 1
		fi
	fi
	return 0
}

wait_for_port() { # port name timeout_s
	local port="$1" name="$2" timeout="${3:-120}" waited=0
	while ! port_up "$port"; do
		sleep 2; waited=$((waited + 2))
		if [ "$waited" -ge "$timeout" ]; then
			echo "  !! $name did not open port $port within ${timeout}s - see $LOGS_DIR/$name.log"
			return 1
		fi
	done
	return 0
}

# True when the gateway can actually route to security-service. Eureka
# registration alone is not enough: the gateway caches the registry and
# refreshes it on a delay, so a freshly started gateway can 503 until
# its first refresh. An empty signup body is rejected by the service
# (non-503) only when routing works; 503/000 means the cache is stale.
gateway_routes() {
	local code
	code="$(curl -s -o /dev/null -w '%{http_code}' --max-time 5 -X POST \
		"http://localhost:8080/api/v1/auth/registrations" -H 'Content-Type: application/json' \
		-d '{}' 2>/dev/null)" || return 1
	[ "$code" != "503" ] && [ "$code" != "000" ]
}

wait_for_gateway_route() { # timeout_s
	local timeout="${1:-120}" waited=0
	while ! gateway_routes; do
		sleep 2; waited=$((waited + 2))
		if [ "$waited" -ge "$timeout" ]; then
			echo "  !! api-gateway still cannot route to security-service within ${timeout}s"
			return 1
		fi
	done
	return 0
}

wait_for_eureka() { # module timeout_s
	local module="$1" timeout="${2:-120}" waited=0
	while ! eureka_registered "$module"; do
		sleep 2; waited=$((waited + 2))
		if [ "$waited" -ge "$timeout" ]; then
			echo "  !! $module did not register in Eureka within ${timeout}s - see $LOGS_DIR/$module.log"
			return 1
		fi
	done
	return 0
}

jar_for() { # module -> path or empty
	ls "$ROOT/$1/target/$1-"*.jar 2>/dev/null | grep -v -- '-original' | head -1
}

ensure_jars() {
	local missing=() entry module
	for entry in "${SERVICES[@]}"; do
		module="${entry%%:*}"
		[ -z "$(jar_for "$module")" ] && missing+=("$module")
	done
	[ "${#missing[@]}" -eq 0 ] && return 0
	echo "Missing jars for: ${missing[*]} - building with the Maven Wrapper..."
	if [ -x "$ROOT/mvnw" ]; then
		"$ROOT/mvnw" -B -ntp package -DskipTests || { echo "  !! build failed"; return 1; }
	elif command -v mvn >/dev/null 2>&1; then
		mvn -B -ntp package -DskipTests || { echo "  !! build failed"; return 1; }
	else
		echo "  !! no ./mvnw and no mvn on PATH - run './mvnw package -DskipTests' first"
		return 1
	fi
	for module in "${missing[@]}"; do
		[ -z "$(jar_for "$module")" ] && { echo "  !! $module still has no jar after build"; return 1; }
	done
	return 0
}

check_infra() {
	local ok=1 svc
	if ! docker info >/dev/null 2>&1; then
		echo "  !! Docker daemon is not running - start Docker, then 'docker compose up -d'"
		return 1
	fi
	for svc in $INFRA_SERVICES; do
		if ! docker compose -f "$ROOT/docker-compose.yml" ps --status running --format '{{.Service}}' 2>/dev/null | grep -qx "$svc"; then
			echo "  !! infra service '$svc' is not running - run 'docker compose up -d' in $ROOT"
			ok=0
		fi
	done
	# Port checks catch a container that is up but not yet accepting connections.
	port_up 3306 || { echo "  !! MySQL not reachable on :3306"; ok=0; }
	port_up 9092 || { echo "  !! Kafka not reachable on :9092"; ok=0; }
	port_up 27017 || { echo "  !! MongoDB not reachable on :27017"; ok=0; }
	port_up 7687 || { echo "  !! Neo4j not reachable on :7687"; ok=0; }
	[ "$ok" -eq 1 ]
}

stop_pid() { # pid module
	local pid="$1" module="$2" waited=0
	kill "$pid" 2>/dev/null || return 1
	while pid_alive "$pid" && [ "$waited" -lt 10 ]; do
		sleep 1; waited=$((waited + 1))
	done
	if pid_alive "$pid"; then
		echo "  !! $module (pid $pid) did not stop gracefully - sending SIGKILL"
		kill -9 "$pid" 2>/dev/null || return 1
	fi
	return 0
}

# Roll back only what this run started (used on interrupt / partial failure).
rollback_started() {
	local pid module
	for pid in "${STARTED_PIDS[@]}"; do
		module="$(ps -p "$pid" -o command= 2>/dev/null | sed -n 's/.*\/\([a-z-]*\)-[0-9][^ ]*\.jar.*/\1/p' | head -1)"
		if pid_alive "$pid"; then
			echo "  <- rolling back pid $pid (${module:-unknown})"
			stop_pid "$pid" "${module:-unknown}" || true
		fi
		rm -f "$PID_DIR/$module.pid" 2>/dev/null || true
	done
	STARTED_PIDS=()
}

on_interrupt() {
	echo
	echo "Interrupted - stopping services started by this run..."
	rollback_started
	exit 130
}

start_service() { # module port
	local module="$1" port="$2" jar pidfile pid
	jar="$(jar_for "$module")"
	if [ -z "$jar" ]; then
		echo "  !! $module: no jar found - run './mvnw package -DskipTests' first"
		return 1
	fi
	pidfile="$PID_DIR/$module.pid"
	if [ -f "$pidfile" ] && pid_is_managed "$(cat "$pidfile")" "$module"; then
		echo "  =  $module already running (pid $(cat "$pidfile")) on :$port"
		return 0
	fi
	if port_up "$port"; then
		echo "  !! :$port is occupied by an unmanaged process - refusing to start $module (stop it first)"
		return 1
	fi
	mkdir -p "$LOGS_DIR" "$PID_DIR"
	echo "  -> starting $module on :$port"
	nohup "$JAVA_BIN" $HEAP -jar "$jar" >"$LOGS_DIR/$module.log" 2>&1 &
	pid=$!
	echo "$pid" >"$pidfile"
	STARTED_PIDS+=("$pid")
	return 0
}

cmd_start() {
	trap on_interrupt INT TERM
	if ! check_infra; then
		echo "Infrastructure is not ready - fix the problems above and retry."
		exit 1
	fi
	ensure_jars || exit 1

	echo "Starting ${#SERVICES[@]} services..."
	local entry module port fail=0
	for entry in "${SERVICES[@]}"; do
		start_service "${entry%%:*}" "${entry##*:}" || fail=1
	done
	if [ "$fail" -ne 0 ]; then
		echo "Startup failed - rolling back services started by this run."
		rollback_started
		exit 1
	fi

	echo "Waiting for ports and Eureka registration..."
	for entry in "${SERVICES[@]}"; do
		module="${entry%%:*}"; port="${entry##*:}"
		if ! wait_for_service "$module" "$port" 150; then
			echo "  !! $module failed readiness - last log lines:"
			tail -n 20 "$LOGS_DIR/$module.log" 2>/dev/null | sed 's/^/     /'
			fail=1
		fi
	done
	if [ "$fail" -eq 0 ] && ! wait_for_gateway_route 120; then
		fail=1
	fi
	if [ "$fail" -eq 0 ]; then
		echo "All services are up, registered in Eureka, and routable via the gateway."
	else
		echo "Some services failed - rolling back services started by this run."
		rollback_started
		exit 1
	fi
	trap - INT TERM
}

cmd_stop() {
	local entry module pidfile pid stopped=0
	for entry in "${SERVICES[@]}"; do
		module="${entry%%:*}"
		pidfile="$PID_DIR/$module.pid"
		[ -f "$pidfile" ] || continue
		pid="$(cat "$pidfile")"
		if pid_is_managed "$pid" "$module"; then
			if stop_pid "$pid" "$module"; then
				echo "  stopped $module (pid $pid)"
				stopped=$((stopped + 1))
			else
				echo "  !! could not stop $module (pid $pid) - left running"
			fi
		elif pid_alive "$pid"; then
			echo "  !! $module pidfile points at pid $pid, which is not a $module jar - leaving it alone"
		else
			echo "  (stale pidfile for $module - removing)"
		fi
		rm -f "$pidfile"
	done
	[ "$stopped" -gt 0 ] && echo "Stopped $stopped managed service(s)." || echo "No managed services were running."
}

cmd_status() {
	local entry module port pidfile pid state
	for entry in "${SERVICES[@]}"; do
		module="${entry%%:*}"; port="${entry##*:}"
		pidfile="$PID_DIR/$module.pid"
		if [ -f "$pidfile" ] && pid_is_managed "$(cat "$pidfile")" "$module"; then
			pid="$(cat "$pidfile")"
			if [ "$module" = "eureka-server" ]; then
				state="managed pid $pid, port $port"
			elif eureka_registered "$module"; then
				state="managed pid $pid, port $port, Eureka UP"
			else
				state="managed pid $pid, port $port, NOT in Eureka"
			fi
		elif port_up "$port"; then
			state="port $port UP but unmanaged (no valid pidfile)"
		else
			state="DOWN"
		fi
		printf '  %-38s %s\n' "$module" "$state"
	done
}

cmd_doctor() {
	local fails=0
	ok() { echo "  OK   $1"; }
	bad() { echo "  FAIL $1"; fails=$((fails + 1)); }
	echo "local-stack doctor"
	# Java >= 25
	local java_version major
	java_version="$("$JAVA_BIN" -version 2>&1 | head -1)"
	major="$(printf '%s' "$java_version" | sed -n 's/.*version "\([0-9]*\).*/\1/p')"
	if [ "${major:-0}" -ge 25 ] 2>/dev/null; then ok "Java $java_version"; else bad "Java >= 25 required (found: $java_version)"; fi
	# Maven Wrapper
	if [ -x "$ROOT/mvnw" ]; then ok "./mvnw present and executable"; else bad "./mvnw missing or not executable"; fi
	# Node pin (frontend sibling repo, when present)
	if [ -f "$ROOT/../client-side/.nvmrc" ]; then
		local want have
		want="$(cat "$ROOT/../client-side/.nvmrc")"
		have="$(node --version 2>/dev/null | sed 's/^v//;s/\..*//')"
		if [ "$have" = "$want" ]; then ok "Node $have matches .nvmrc ($want)"; else bad "Node $have does not match .nvmrc ($want) - use nvm/fnm to switch"; fi
	else
		echo "  SKIP Node pin check (../client-side/.nvmrc not found)"
	fi
	# Docker + infra
	if docker info >/dev/null 2>&1; then ok "Docker daemon running"; else bad "Docker daemon not running"; fi
	if check_infra >/dev/null 2>&1; then ok "Infra (MySQL/Kafka/MongoDB/Neo4j) running and reachable"; else bad "Infra not ready - run 'docker compose up -d'"; fi
	# Jars
	local missing=() entry module
	for entry in "${SERVICES[@]}"; do
		module="${entry%%:*}"
		[ -z "$(jar_for "$module")" ] && missing+=("$module")
	done
	if [ "${#missing[@]}" -eq 0 ]; then ok "All ${#SERVICES[@]} service jars built"; else bad "Missing jars: ${missing[*]} (start will build them)"; fi
	# Secrets: presence only, never values. The script supplies local defaults,
	# so report whether the caller set each one (checked before the defaults).
	case "${JWT_SECRET_WAS_SET:-}" in 1) ok "JWT_SECRET set by caller" ;; *) echo "  WARN JWT_SECRET not set by caller (dev default will be used)" ;; esac
	case "${INTERNAL_SERVICE_SECRET_WAS_SET:-}" in 1) ok "INTERNAL_SERVICE_SECRET set by caller" ;; *) echo "  WARN INTERNAL_SERVICE_SECRET not set by caller (dev default will be used)" ;; esac
	case "${DB_PASSWORD_WAS_SET:-}" in 1) ok "DB_PASSWORD set by caller" ;; *) echo "  WARN DB_PASSWORD not set by caller (dev default will be used)" ;; esac
	case "${NEO4J_PASSWORD_WAS_SET:-}" in 1) ok "NEO4J_PASSWORD set by caller" ;; *) echo "  WARN NEO4J_PASSWORD not set by caller (dev default will be used)" ;; esac
	if [ "$fails" -eq 0 ]; then echo "Doctor: all checks passed."; else echo "Doctor: $fails check(s) failed."; exit 1; fi
}

case "${1:-start}" in
	start) cmd_start ;;
	stop) cmd_stop ;;
	status) cmd_status ;;
	doctor) cmd_doctor ;;
	restart) cmd_stop; cmd_start ;;
	*) echo "usage: $0 {start|stop|status|doctor|restart}"; exit 2 ;;
esac
