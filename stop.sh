#!/usr/bin/env bash
# Stops Vite and the app started by ./start.sh, then stops Postgres. Database data is kept in the Docker volume.
set -euo pipefail
cd "$(dirname "$0")"

# Stops the process group whose leader's PID is in the file: the negative PID signals the whole group,
# for example Maven plus the forked app JVM, or npm plus Vite.
stop_group() {
	local pid_file=$1 name=$2
	if [[ -f "$pid_file" ]] && kill -0 "$(cat "$pid_file")" 2>/dev/null; then
		local pid
		pid=$(cat "$pid_file")
		echo "Stopping $name (PID $pid)..."
		kill -TERM -- "-$pid"
		for _ in {1..30}; do
			kill -0 "$pid" 2>/dev/null || break
			sleep 1
		done
		if kill -0 "$pid" 2>/dev/null; then
			echo "$name is still running after 30s; forcing it to stop."
			kill -KILL -- "-$pid"
		fi
	else
		echo "$name is not running."
	fi
	rm -f "$pid_file"
}

stop_group .run/vite.pid Vite
stop_group .run/app.pid "The app"

echo "Stopping Postgres..."
docker compose stop postgres
echo "Stopped."
