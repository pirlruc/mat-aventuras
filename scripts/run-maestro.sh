#!/usr/bin/env bash
# Local device flows. Usage: run-maestro.sh [flow...]
# GitHub Actions skips this. No device skips this.
# Maestro stays in the android-maestro image. Do not install it on the host.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
IMAGE="ghcr.io/pirlruc/android-maestro@sha256:abf8d834ad340f53637cc17f26465ed9e9428b4a9c072773a3762e14bf194d83"
APP="pt.mataventuras.app.debug"

if [[ -n "${GITHUB_ACTIONS:-}" ]]; then
    echo "maestro: skipped on GitHub Actions"
    exit 0
fi

if ! command -v adb >/dev/null 2>&1; then
    echo "maestro: skipped, adb is not on PATH"
    exit 0
fi

if ! adb devices | awk 'NR > 1 && $2 == "device" { found = 1 } END { exit !found }'; then
    echo "maestro: skipped, no device"
    exit 0
fi

if ! adb shell pm path "$APP" >/dev/null 2>&1; then
    JAVA_HOME="${JAVA_HOME:-$(bash "$ROOT/scripts/studio-java.sh")}"
    export JAVA_HOME
    export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
    (cd "$ROOT" && ./gradlew :app:installDebug --no-daemon)
fi

sdk="${ANDROID_HOME:-$HOME/Android/Sdk}"
os="$(docker info --format '{{.OperatingSystem}}' 2>/dev/null || true)"
args=(--rm)
if [[ "$os" == *"Docker Desktop"* ]]; then
    adb -a start-server >/dev/null 2>&1 || true
    args+=(--add-host=host.docker.internal:host-gateway)
    args+=(-e "ADB_SERVER_SOCKET=tcp:host.docker.internal:5037")
else
    args+=(--network host)
fi

docker pull --quiet "$IMAGE"
mkdir -p "$ROOT/build/maestro"
docker run "${args[@]}" --user "$(id -u):$(id -g)" -e HOME=/tmp \
    -v "${sdk}/platform-tools:/opt/platform-tools:ro" \
    -e PATH="/opt/platform-tools:/opt/maestro/bin:/opt/java/openjdk/bin:/usr/bin" \
    -v "$ROOT:/workspace" \
    -w /workspace \
    "$IMAGE" \
    maestro test --test-output-dir build/maestro "${@:-.maestro}"
