#!/usr/bin/env bash
# Starts Postgres and the app in the background. Logs go to .run/app.log; stop with ./stop.sh.
set -euo pipefail
cd "$(dirname "$0")"

RUN_DIR=.run
PID_FILE="$RUN_DIR/app.pid"
LOG_FILE="$RUN_DIR/app.log"
READY_URL=http://localhost:8080/actuator/health/readiness
TIMEOUT_SECONDS=120

mkdir -p "$RUN_DIR"

if [[ -f "$PID_FILE" ]] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; then
	echo "Already running (PID $(cat "$PID_FILE")). Use ./stop.sh first."
	exit 1
fi

echo "Starting Postgres..."
docker compose up -d --wait

echo "Starting the app (log: $LOG_FILE)..."
# setsid gives Maven and the JVM it forks their own process group, so stop.sh can end both at once.
setsid ./mvnw spring-boot:run >"$LOG_FILE" 2>&1 < /dev/null &
echo $! >"$PID_FILE"

for ((i = 0; i < TIMEOUT_SECONDS; i++)); do
	if curl -fs "$READY_URL" >/dev/null 2>&1; then
		echo "App is up: http://localhost:8080"
		password=$(grep -oP 'Using generated security password: \K\S+' "$LOG_FILE" | tail -1 || true)
		[[ -n "$password" ]] && echo "Login: user / $password"
		exit 0
	fi
	if ! kill -0 "$(cat "$PID_FILE")" 2>/dev/null; then
		echo "The app exited during startup. Last lines of $LOG_FILE:"
		tail -n 30 "$LOG_FILE"
		rm -f "$PID_FILE"
		exit 1
	fi
	sleep 1
done

echo "The app did not become ready within ${TIMEOUT_SECONDS}s. Check $LOG_FILE, or run ./stop.sh."
exit 1
