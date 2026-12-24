#!/usr/bin/env bash
# Passes a build's output through and repeats what went wrong as notes on the run, where they can be read at a glance.
# Usage: gradle ... 2>&1 | bash scripts/loud.sh   (with "pipefail" on, which "shell: bash" does)
n=0
more=0
while IFS= read -r line; do
  printf '%s\n' "$line"
  case "$line" in
    "> Task"*) ;;
    "e: "*|*"Exception in thread"*) more=1 ;;
    *" FAILED") more=4 ;;
  esac
  if [ "$more" -gt 0 ] && [ -n "$line" ] && [ "$n" -lt 9 ]; then
    echo "::error::${line:0:600}"
    n=$((n + 1))
    more=$((more - 1))
  fi
done
