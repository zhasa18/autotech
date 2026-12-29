#!/usr/bin/env bash
# Starts Postgres, the Spring Boot app and the Vite dev server in the background. Stop everything with ./stop.sh.
#   http://localhost:3000  use this while developing: React changes appear instantly, /api goes to :8080
#   http://localhost:8080  the app as built by Maven, the same as production
# Logs go to .run/app.log and .run/vite.log.
set -euo pipefail
cd "$(dirname "$0")"

RUN_DIR=.run
APP_PID_FILE="$RUN_DIR/app.pid"
APP_LOG="$RUN_DIR/app.log"
VITE_PID_FILE="$RUN_DIR/vite.pid"
VITE_LOG="$RUN_DIR/vite.log"
APP_READY_URL=http://localhost:8080/actuator/health/readiness
VITE_URL=http://localhost:3000
TIMEOUT_SECONDS=120

mkdir -p "$RUN_DIR"

running() {
	[[ -f "$1" ]] && kill -0 "$(cat "$1")" 2>/dev/null
}

# Waits for a URL to answer while the process in the PID file is alive; prints the log tail if it dies.
wait_for() {
	local url=$1 pid_file=$2 log=$3 name=$4
	for ((i = 0; i < TIMEOUT_SECONDS; i++)); do
		if curl -fs "$url" >/dev/null 2>&1; then
			return 0
		fi
		if ! running "$pid_file"; then
			echo "$name exited during startup. Last lines of $log:"
			tail -n 30 "$log"
			rm -f "$pid_file"
			exit 1
		fi
		sleep 1
	done
	echo "$name did not become ready within ${TIMEOUT_SECONDS}s. Check $log, or run ./stop.sh."
	exit 1
}

# --- Postgres and Spring Boot ---
if running "$APP_PID_FILE"; then
	echo "The app is already running (PID $(cat "$APP_PID_FILE"))."
else
	echo "Starting Postgres..."
	docker compose up -d --wait postgres

	echo "Starting the app (log: $APP_LOG)..."
	# setsid gives Maven and the JVM it forks their own process group, so stop.sh can end both at once.
	# spring-boot:run also downloads Node into target/node and runs npm ci, which Vite needs below.
	setsid ./mvnw spring-boot:run >"$APP_LOG" 2>&1 </dev/null &
	echo $! >"$APP_PID_FILE"
	wait_for "$APP_READY_URL" "$APP_PID_FILE" "$APP_LOG" "The app"
fi

# --- Vite ---
if running "$VITE_PID_FILE"; then
	echo "Vite is already running (PID $(cat "$VITE_PID_FILE"))."
else
	# Use the Node that Maven downloaded unless Node is installed on the system.
	if ! command -v npm >/dev/null 2>&1; then
		if [[ ! -x target/node/npm ]]; then
			echo "Downloading Node..."
			./mvnw -q frontend:install-node-and-npm@install-node-and-npm
		fi
		export PATH="$PWD/target/node:$PATH"
	fi
	if [[ ! -d node_modules ]]; then
		echo "Installing frontend packages..."
		npm ci --ignore-scripts
	fi

	echo "Starting Vite (log: $VITE_LOG)..."
	setsid npm run dev -- --strictPort >"$VITE_LOG" 2>&1 </dev/null &
	echo $! >"$VITE_PID_FILE"
	wait_for "$VITE_URL" "$VITE_PID_FILE" "$VITE_LOG" "Vite"
fi

echo
echo "Ready:"
echo "  $VITE_URL   develop here (instant React updates)"
echo "  http://localhost:8080   built app"
password=$(grep -oP 'Using generated security password: \K\S+' "$APP_LOG" 2>/dev/null | tail -1 || true)
[[ -n "$password" ]] && echo "Login: user / $password"
exit 0
