#!/bin/sh
# Compile the visibility agent. Kover and detekt still call the deprecated
# Configuration.setVisible, and the strict build fails on any deprecation
# (KT-BUILD-005, KT-BUILD-006). The agent drops that one report.
#
# Only the strict build needs it: scripts/strict-gradlew.sh on a developer
# machine and, with --ci-user-properties, the android-gradle job. The wrapper
# stays the stock script, so Android Studio and Dependabot work unchanged.
set -eu
cd "$(dirname "$0")/../.."
dir="$PWD/gradle/kover-visibility"
src="$dir/KoverVisibilityAgent.java"
agent="$dir/kover-visibility-agent.jar"
bin=""
if [ -n "${JAVA_HOME:-}" ]; then
    bin="$JAVA_HOME/bin/"
fi
if [ ! -f "$agent" ] || [ "$src" -nt "$agent" ]; then
    work=$(mktemp -d)
    trap 'rm -rf "$work"' EXIT
    mkdir "$work/classes"
    "${bin}javac" --release 17 -d "$work/classes" "$src"
    printf '%s\n' \
        'Premain-Class: pt.mataventuras.gradle.KoverVisibilityAgent' \
        'Can-Redefine-Classes: true' \
        >"$work/manifest"
    "${bin}jar" --create --file "$agent" --manifest "$work/manifest" -C "$work/classes" .
fi

if [ "${1:-}" = "--ci-user-properties" ]; then
    # The shared workflow calls ./gradlew itself. The user properties file
    # overrides the project file, so the runner gets the strict settings there.
    if [ -z "${GITHUB_ACTIONS:-}" ]; then
        echo "install.sh: --ci-user-properties is for a GitHub runner only" >&2
        exit 1
    fi
    home="${GRADLE_USER_HOME:-$HOME/.gradle}"
    mkdir -p "$home"
    printf '%s\n' \
        'org.gradle.warning.mode=fail' \
        "org.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8 -javaagent:$agent" \
        >>"$home/gradle.properties"
fi
