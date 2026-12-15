#!/usr/bin/env bash
# Builds one jar per Minecraft version into ./dist  (needs JDK 25 on PATH / JAVA_HOME)
set -e
mkdir -p dist
for t in 1.21.11 26.1.2 26.2 26.3; do
  echo "=== building for Minecraft $t ==="
  ./gradlew clean build -Ptarget=$t
  find combo-assist/build/libs hunger-tags/build/libs -name '*.jar' ! -name '*-sources.jar' -exec cp {} dist/ \;
done
echo "Done. Jars are in ./dist"
