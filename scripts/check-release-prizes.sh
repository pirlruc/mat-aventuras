#!/usr/bin/env bash
# Start each Godot prize of the release build on an emulator.
#
# R8 removes what no Kotlin code calls, and the engine calls Java from native
# code. Only a shrunk build shows a missing keep rule (ANDROID-BUILD-003): the
# connected tests run the debug build, which is not shrunk.
#
# Usage: check-release-prizes.sh [APK]
#   default: the unsigned APK of :app:assembleRelease, signed with a throwaway key
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APK="${1:-${ROOT}/app/build/outputs/apk/release/app-release-unsigned.apk}"
SDK="${ANDROID_HOME:?ANDROID_HOME is not set}"
PATH="${PATH}:${SDK}/platform-tools"
PACKAGE=pt.mataventuras.app
READY_SECONDS=60

fail() {
    echo "check-release-prizes: $1" >&2
    exit 1
}

[[ -f "${APK}" ]] || fail "no APK at ${APK}. Run ./gradlew :app:assembleRelease"
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ||
    "$(adb shell getprop ro.boot.qemu | tr -d '\r')" == 1 ]] || fail "this needs an emulator"
if [[ -n "$(adb shell pm path "${PACKAGE}" || true)" ]]; then
    fail "${PACKAGE} is on this emulator, and the check would erase its records. Uninstall it first"
fi

# The prize activities are not exported, so only root may start them.
adb root >/dev/null
adb wait-for-device

work="$(mktemp -d)"
trap 'adb uninstall "${PACKAGE}" >/dev/null 2>&1 || true; rm -rf "${work}"' EXIT
if [[ "${APK}" == *-unsigned.apk ]]; then
    tools="$(find "${SDK}/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)"
    # A key for this run only. A runner keeps no debug key in a known place.
    keytool -genkeypair -keystore "${work}/key.p12" -storetype PKCS12 -storepass throwaway \
        -alias check -dname "CN=check" -keyalg RSA -keysize 2048 -validity 1 2>/dev/null
    "${tools}/apksigner" sign --ks "${work}/key.p12" --ks-pass pass:throwaway \
        --out "${work}/app.apk" "${APK}"
    APK="${work}/app.apk"
fi
adb install "${APK}" >/dev/null

read -r width height < <(adb shell wm size | sed -nE 's/.*: ([0-9]+)x([0-9]+).*/\1 \2/p' | tail -1)

alive() {
    adb shell ps -A | grep -q "${PACKAGE}:engine"
}

for prize in RUNNER:Runner CLIMB:Runner CHOMP:Runner INVADERS:Runner KART:Kart; do
    scene="${prize%%:*}"
    adb shell am force-stop "${PACKAGE}"
    adb logcat -c
    adb shell am start -n "${PACKAGE}/pt.mataventuras.plugin.${prize##*:}PluginActivity" \
        --es scene "${scene}" --es mascot speedy_hedgehog --es name Ana --es age SIX_TO_EIGHT >/dev/null
    end=$((SECONDS + READY_SECONDS))
    until adb logcat -d -s MatPrize:I | grep -q boot-ready; do
        if adb logcat -d -b crash | grep -q "${PACKAGE}:engine"; then
            adb logcat -d -b crash | grep -m1 "Abort message" >&2 || true
            fail "${scene} crashed"
        fi
        ((SECONDS < end)) || fail "${scene} was not ready after ${READY_SECONDS} s"
        sleep 1
    done
    # Play on the card, then a touch in the game: both call Java from the engine.
    for _ in 1 2 3; do
        adb shell input tap $((width / 2)) $((height * 62 / 100))
        sleep 1
    done
    alive || fail "${scene} closed after the first touch"
    if adb logcat -d -b crash | grep -q "${PACKAGE}:engine"; then
        fail "${scene} crashed after the first touch"
    fi
    # A method that R8 removed gives the script no value, and only the log tells.
    # The two known lines come from running the scenes without an exported pack.
    faults="$(adb logcat -d -s godot:E | grep "ERROR" |
        grep -vE "project\.binary|global script cache" || true)"
    [[ -z "${faults}" ]] || fail "${scene} logged: ${faults}"
    echo "ok: ${scene}"
done
echo "check-release-prizes: all Godot prizes start in the release build"
