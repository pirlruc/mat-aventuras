#!/usr/bin/env bash
# Load the build through the Gradle Tooling API, as Android Studio does.
# Arguments are tasks to run after the sync, for example :app:assembleDebug.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
JAVA_HOME="${JAVA_HOME:-$(bash scripts/studio-java.sh)}"
export JAVA_HOME
version="$(sed -nE 's/^distributionUrl=.*gradle-([0-9.]+)-bin\.zip$/\1/p' gradle/wrapper/gradle-wrapper.properties)"
./gradlew --version >/dev/null
libs="$(find "${GRADLE_USER_HOME:-$HOME/.gradle}/wrapper/dists/gradle-${version}-bin" \
    -maxdepth 3 -type d -path "*/gradle-${version}/lib" -print -quit)"
if [[ -z "$libs" ]]; then
    echo "check-ide-sync: Gradle ${version} is not in the wrapper cache" >&2
    exit 1
fi
exec "$JAVA_HOME/bin/java" --enable-native-access=ALL-UNNAMED -cp "${libs}/*" \
    gradle/ide-sync/IdeSync.java "$ROOT" "$@"
