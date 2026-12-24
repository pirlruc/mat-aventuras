#!/usr/bin/env bash
# Start the emulator of a GitHub runner with -gpu swangle.
#
# android-emulator.yml starts it with -gpu swiftshader_indirect and has no input
# for that option. The OpenGL layer of that mode cannot link the shaders of
# Godot, so every prize scene stays blank. This puts a small script in front of
# the emulator that changes the one option. Remove it when the workflow has an
# input: https://github.com/pirlruc/androiddevops/issues/150
set -euo pipefail
if [[ "${GITHUB_ACTIONS:-}" != true ]]; then
    echo "runner-emulator-gpu.sh: this changes the SDK, so it is for a GitHub runner only" >&2
    exit 1
fi
folder="${ANDROID_HOME:?}/emulator"
if [[ ! -e "${folder}/emulator-original" ]]; then
    mv "${folder}/emulator" "${folder}/emulator-original"
fi
cat >"${folder}/emulator" <<'SCRIPT'
#!/usr/bin/env bash
exec "$(dirname "$0")/emulator-original" "${@/#swiftshader_indirect/swangle}"
SCRIPT
chmod +x "${folder}/emulator"
