#!/usr/bin/env bash
# Compiles and runs the SkinMotion tests (Minecraft-free). Needs a JDK 21+ and a gson jar.
set -euo pipefail
cd "$(dirname "$0")/.."
GSON="${1:-}"
if [ -z "$GSON" ]; then for c in /usr/share/java/gson.jar "$HOME"/.gradle/caches/modules-2/files-2.1/com.google.code.gson/gson/*/*/gson-*.jar; do [ -f "$c" ] && GSON="$c" && break; done; fi
[ -n "$GSON" ] || { echo "gson jar not found; pass its path as the first argument" >&2; exit 2; }
OUT="$(mktemp -d)"
javac -d "$OUT" -cp "$GSON" src/main/java/dev/pipboy/pixelated/skin/SkinMotion.java src/test/java/dev/pipboy/pixelated/skin/SkinMotionTest.java
java -cp "$OUT:$GSON" dev.pipboy.pixelated.skin.SkinMotionTest
