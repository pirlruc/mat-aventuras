#!/usr/bin/env bash
# Print the folder of the Java that comes with Android Studio.
# Studio is installed as a snap or unpacked by hand.
set -euo pipefail
for home in /snap/android-studio/current/jbr /opt/android-studio/jbr "${HOME}/android-studio/jbr"; do
    if [[ -x "${home}/bin/javac" ]]; then
        echo "${home}"
        exit 0
    fi
done
echo "studio-java: no Android Studio found. Set JAVA_HOME to a JDK 17 or newer" >&2
exit 1
