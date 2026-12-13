#!/bin/bash
# Rewrites config/detekt/baseline.xml from the current code with detekt-cli (same version and
# config as the Gradle plugin; needs Java 17+, no Android SDK). Run after big refactors, e.g.
# splitting files, and commit the result. Use it to drop stale entries, never to hide new findings.
set -euo pipefail
VERSION=2.0.0-alpha.8   # keep in step with `detekt` in gradle/libs.versions.toml
cd "$(dirname "$0")/../.."
JAR="${DETEKT_CLI_JAR:-${TMPDIR:-/tmp}/detekt-cli-$VERSION-all.jar}"
[ -f "$JAR" ] || curl -fsSL -o "$JAR" \
  "https://repo1.maven.org/maven2/dev/detekt/detekt-cli/$VERSION/detekt-cli-$VERSION-all.jar"
inputs=$(ls -d app/src core/*/src feature/*/src | tr '\n' ':' | sed 's/:$//')
# The Gradle plugin analyses src/main and src/test (and androidTest); so does this.
rm -f config/detekt/baseline.xml
java -jar "$JAR" --input "$inputs" --build-upon-default-config --config config/detekt/detekt.yml \
  --excludes '**/build/**,**/schemas/**' --base-path "$PWD" \
  --baseline config/detekt/baseline.xml --create-baseline
grep -c '<ID>' config/detekt/baseline.xml | sed 's/$/ baseline entries/'
