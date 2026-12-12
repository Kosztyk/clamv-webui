#!/bin/sh
# Retry only repository throttling and server errors during dependency resolution.
# The separate verify step always runs exactly once.
set -eu
log=$(mktemp)
trap 'rm -f "$log"' EXIT
attempt=1
while :; do
    if mvn -B -ntp -q -DskipTests dependency:go-offline >"$log" 2>&1; then
        cat "$log"
        exit 0
    else
        status=$?
    fi
    cat "$log" >&2
    if [ "$attempt" -ge 3 ] || ! grep -Eiq 'Could not transfer (artifact|metadata).*(status code|HTTP Status)[: ]+(429|5[0-9][0-9])([^0-9]|$)' "$log"; then
        exit "$status"
    fi
    delay=$((attempt * 15))
    echo "Temporary Maven repository failure. Retrying dependency resolution in ${delay}s." >&2
    sleep "$delay"
    attempt=$((attempt + 1))
done
