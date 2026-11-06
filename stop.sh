#!/usr/bin/env bash
# Stops the app started by ./start.sh, then stops Postgres. Database data is kept in the Docker volume.
set -euo pipefail
cd "$(dirname "$0")"

PID_FILE=.run/app.pid

if [[ -f "$PID_FILE" ]] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; then
	pid=$(cat "$PID_FILE")
	echo "Stopping the app (PID $pid)..."
	# Negative PID signals the whole process group: Maven plus the forked app JVM.
	kill -TERM -- "-$pid"
	for _ in {1..30}; do
		kill -0 "$pid" 2>/dev/null || break
		sleep 1
	done
	if kill -0 "$pid" 2>/dev/null; then
		echo "Still running after 30s; forcing it to stop."
		kill -KILL -- "-$pid"
	fi
else
	echo "The app is not running."
fi
rm -f "$PID_FILE"

echo "Stopping Postgres..."
docker compose stop
echo "Stopped."
