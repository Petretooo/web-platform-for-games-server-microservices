#!/usr/bin/env bash
#
# Starts (or stops) the whole gaming platform locally for development.
#
#   ./local-stack.sh start   # build check + start every service, wait for ports
#   ./local-stack.sh stop    # stop every service started by this script
#   ./local-stack.sh status  # show which ports are up
#
# Prerequisites: docker compose up -d   (MySQL, Kafka, MongoDB, Neo4j)
# Logs land in $LOGS_DIR (default /tmp/gaming-logs), one file per service.
set -u

ROOT="$(cd "$(dirname "$0")" && pwd)"
# Project targets Java 25 (maven.compiler.release=25); JDK 17 cannot run the jars.
JAVA_BIN="${JAVA_HOME:-/Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home}/bin/java"
LOGS_DIR="${LOGS_DIR:-/tmp/gaming-logs}"
PID_DIR="/tmp/gaming-pids"
HEAP="${HEAP:--Xmx384m}"

# SEC-05: application.yml files carry no secret defaults anymore. Local runs
# get reproducible development credentials from here (only when the caller
# did not set them); real deployments must inject real values via the
# environment, and production refuses to start on these defaults.
export JWT_SECRET="${JWT_SECRET:-n4VTUMtDkF8yz4VWAvUaN31PDls8nrm0MbtmxAIBaA2MZWE3h2BtYpNnMuebUv8Agxs0q0ga5IE1JKNZvfeuZA}"
export INTERNAL_SERVICE_SECRET="${INTERNAL_SERVICE_SECRET:-dev-internal-secret-change-me}"
export DB_PASSWORD="${DB_PASSWORD:-root}"
export NEO4J_PASSWORD="${NEO4J_PASSWORD:-rootpass}"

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

port_up() { nc -z localhost "$1" 2>/dev/null; }

wait_for_port() { # port name timeout_s
	local port=$1 name=$2 timeout=${3:-120} waited=0
	while ! port_up "$port"; do
		sleep 2; waited=$((waited + 2))
		if [ "$waited" -ge "$timeout" ]; then
			echo "  !! $name did not open port $port within ${timeout}s - see $LOGS_DIR/$name.log"
			return 1
		fi
	done
	return 0
}

start_service() { # module port
	local module=$1 port=$2
	local jar
	jar="$(ls "$ROOT/$module/target/$module-"*.jar 2>/dev/null | grep -v -- '-original' | head -1)"
	if [ -z "$jar" ]; then
		echo "  !! $module: no jar found - run 'mvn clean package -DskipTests' first"
		return 1
	fi
	if port_up "$port"; then
		echo "  =  $module already running on :$port"
		return 0
	fi
	mkdir -p "$LOGS_DIR" "$PID_DIR"
	echo "  -> starting $module on :$port"
	nohup "$JAVA_BIN" $HEAP -jar "$jar" >"$LOGS_DIR/$module.log" 2>&1 &
	echo $! >"$PID_DIR/$module.pid"
}

cmd_start() {
	infra_ok=1
	port_up 3306 || { echo "  !! MySQL not reachable on :3306 - run 'docker compose up -d'"; infra_ok=0; }
	port_up 9092 || { echo "  !! Kafka not reachable on :9092 - run 'docker compose up -d'"; infra_ok=0; }
	port_up 27017 || { echo "  !! MongoDB not reachable on :27017 - run 'docker compose up -d'"; infra_ok=0; }
	port_up 7687 || { echo "  !! Neo4j not reachable on :7687 - run 'docker compose up -d'"; infra_ok=0; }
	[ "$infra_ok" -eq 1 ] || exit 1

	echo "Starting ${#SERVICES[@]} services..."
	for entry in "${SERVICES[@]}"; do
		start_service "${entry%%:*}" "${entry##*:}"
	done

	echo "Waiting for ports..."
	fail=0
	for entry in "${SERVICES[@]}"; do
		wait_for_port "${entry##*:}" "${entry%%:*}" 150 || fail=1
	done
	[ "$fail" -eq 0 ] && echo "All services are up." || echo "Some services failed - check $LOGS_DIR"
	exit "$fail"
}

cmd_stop() {
	for entry in "${SERVICES[@]}"; do
		local module="${entry%%:*}"
		local pidfile="$PID_DIR/$module.pid"
		if [ -f "$pidfile" ]; then
			kill "$(cat "$pidfile")" 2>/dev/null && echo "  stopped $module"
			rm -f "$pidfile"
		fi
	done
}

cmd_status() {
	for entry in "${SERVICES[@]}"; do
		if port_up "${entry##*:}"; then echo "  UP   :${entry##*:}  ${entry%%:*}"; else echo "  DOWN :${entry##*:}  ${entry%%:*}"; fi
	done
}

case "${1:-start}" in
	start) cmd_start ;;
	stop) cmd_stop ;;
	status) cmd_status ;;
	*) echo "usage: $0 {start|stop|status}"; exit 2 ;;
esac