#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
JAR_PATH="$ROOT_DIR/snakebyte.jar"

if ! java -version >/dev/null 2>&1; then
  if [ -x "/opt/homebrew/opt/openjdk@21/bin/java" ]; then
    export PATH="/opt/homebrew/opt/openjdk@21/bin:$PATH"
  elif [ -x "/opt/homebrew/opt/openjdk/bin/java" ]; then
    export PATH="/opt/homebrew/opt/openjdk/bin:$PATH"
  fi
fi

if [ ! -f "$JAR_PATH" ]; then
  "$ROOT_DIR/build.sh"
fi

exec java -jar "$JAR_PATH" "$@"
