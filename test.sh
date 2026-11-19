#!/usr/bin/env bash
# Runs the tests. Usage:
#   ./test.sh                      all tests
#   ./test.sh MoneyTests           one class (patterns like 'Invoice*Tests' and Class#method work too)
#   ./test.sh --ci                 format check, lint and all tests, the same as CI
set -euo pipefail
cd "$(dirname "$0")"

# Testcontainers needs Docker; without this check the failure is a long stack trace from every database test.
if ! docker info >/dev/null 2>&1; then
	echo "Docker isn't running. Start it first; the database tests run Postgres in a container."
	exit 1
fi

case "${1:-}" in
	"")
		./mvnw test
		;;
	--ci)
		./mvnw clean verify
		;;
	-h | --help)
		sed -n '2,5p' "$0" | sed 's/^# \{0,1\}//'
		;;
	-*)
		echo "Unknown option: $1 (try ./test.sh --help)"
		exit 1
		;;
	*)
		./mvnw test -Dtest="$1"
		;;
esac
