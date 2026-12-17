#!/usr/bin/env bash
set -uo pipefail

attempts="${GRADLE_429_ATTEMPTS:-4}"
delay="${GRADLE_429_BACKOFF_SECONDS:-30}"
log="$(mktemp)"
trap 'rm -f "$log"' EXIT

for ((n = 1; n <= attempts; n++)); do
  "$@" 2>&1 | tee "$log"
  rc="${PIPESTATUS[0]}"
  if [[ "$rc" -eq 0 ]]; then
    exit 0
  fi
  if ! grep -q "Received status code 429" "$log" || [[ "$n" -eq "$attempts" ]]; then
    exit "$rc"
  fi
  wait_s=$((delay * n))
  echo "gradle-retry: attempt $n/$attempts hit HTTP 429; retrying in ${wait_s}s" >&2
  sleep "$wait_s"
done