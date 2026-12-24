#!/usr/bin/env bash
# ./gradlew with every Gradle deprecation as an error (KT-BUILD-006).
# The android-gradle job gets the same settings from install.sh.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
sh "$ROOT/gradle/kover-visibility/install.sh"
exec "$ROOT/gradlew" --warning-mode=fail \
    "-Dorg.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8 -javaagent:$ROOT/gradle/kover-visibility/kover-visibility-agent.jar" \
    "$@"
