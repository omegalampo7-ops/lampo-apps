#!/usr/bin/env bash
# Two screenshots in a row with the same sha256 mean the screen did not change,
# which means the tap before the second one did nothing. That is a FAILURE, not a
# pass: a workflow that only checks "a screenshot exists" reports success while the
# app is dead to the touch. Screenshots must be named so that `sort` puts them in
# the order they were taken (01-open.png, 02-after-7.png, ...).
#
#   ci/shotcheck.sh <shots-dir>
set -uo pipefail
# Accepts either a directory (its *.png, sorted by name) or an ordered list of files.
if [ "$#" -eq 0 ]; then
  echo "usage: ci/shotcheck.sh <shots-dir>  |  ci/shotcheck.sh <shot1.png> <shot2.png> ..." >&2
  exit 2
fi
if [ -d "${1:-}" ]; then
  dir="$1"
  mapfile -t files < <(find "$dir" -maxdepth 1 -name '*.png' -printf '%f\n' | sort)
  prefix="$dir/"
else
  prefix=""
  files=("$@")
fi
if [ "${#files[@]}" -lt 2 ]; then
  echo "FAIL: need at least 2 screenshots to compare, found ${#files[@]}" >&2
  exit 1
fi
prev_hash=""
prev_file=""
fail=0
for f in "${files[@]}"; do
  h=$(sha256sum "$prefix$f" | cut -d' ' -f1)
  printf '%s  %s\n' "$h" "$f"
  if [ -n "$prev_hash" ] && [ "$h" = "$prev_hash" ]; then
    echo "FAIL: $f is byte-identical to $prev_file - the screen did not change, so the tap before it did nothing." >&2
    fail=1
  fi
  prev_hash="$h"
  prev_file="$f"
done
if [ "$fail" -ne 0 ]; then
  echo "SHOTCHECK FAILED" >&2
  exit 1
fi
echo "SHOTCHECK OK: ${#files[@]} screenshots, every one different from the one before it."
