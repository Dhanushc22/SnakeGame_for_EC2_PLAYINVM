#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
OUT_DIR="$ROOT_DIR/out"
CLASSES_DIR="$OUT_DIR/classes"
TEST_CLASSES_DIR="$OUT_DIR/test-classes"
JAR_PATH="$ROOT_DIR/snakebyte.jar"

# Prefer active JDK, fallback to Homebrew openjdk@21 / openjdk if present
if ! javac -version >/dev/null 2>&1; then
  if [ -x "/opt/homebrew/opt/openjdk@21/bin/javac" ]; then
    export PATH="/opt/homebrew/opt/openjdk@21/bin:$PATH"
  elif [ -x "/opt/homebrew/opt/openjdk/bin/javac" ]; then
    export PATH="/opt/homebrew/opt/openjdk/bin:$PATH"
  fi
fi

rm -rf "$OUT_DIR"
mkdir -p "$CLASSES_DIR" "$TEST_CLASSES_DIR"

echo "Compiling main sources..."
find "$ROOT_DIR/src/main/java" -name "*.java" > "$OUT_DIR/sources.txt"
javac --release 21 -encoding UTF-8 -d "$CLASSES_DIR" @"$OUT_DIR/sources.txt"

echo "Packaging $JAR_PATH..."
jar --create --file "$JAR_PATH" --main-class com.snakebyte.Main -C "$CLASSES_DIR" .

if [ -d "$ROOT_DIR/src/test/java" ]; then
  echo "Compiling tests..."
  find "$ROOT_DIR/src/test/java" -name "*.java" > "$OUT_DIR/test-sources.txt"
  javac --release 21 -encoding UTF-8 -cp "$CLASSES_DIR" -d "$TEST_CLASSES_DIR" @"$OUT_DIR/test-sources.txt"
fi

echo "Build complete: $JAR_PATH"
