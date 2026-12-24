#!/bin/sh
# Parse every Godot script, then play each prize scene for a few seconds.
# Godot 4.7.2 official editor, cached under .ci-tools (gitignored).
set -eu

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ASSETS="${ROOT}/app/src/main/assets"
TUNING="${ROOT}/domain/src/main/resources/prize-tuning.json"
VERSION="4.7.2-stable"
BIN_NAME="Godot_v${VERSION}_linux.x86_64"
CACHE="${ROOT}/.ci-tools/godot"
BIN="${CACHE}/${BIN_NAME}"
URL="https://github.com/godotengine/godot-builds/releases/download/${VERSION}/${BIN_NAME}.zip"
ERRORS='SCRIPT ERROR:|Failed to load script|Parse Error|SMOKE FAIL'

work="$(mktemp -d)"
trap 'rm -rf "${work:?}"' EXIT

if [ ! -x "${BIN}" ]; then
    mkdir -p "${CACHE}"
    curl -fsSL -o "${work}/godot.zip" "${URL}"
    unzip -q -o "${work}/godot.zip" -d "${CACHE}"
    chmod +x "${BIN}"
fi

# The device gets raw files without an import cache. Both steps use a copy, so
# the editor cannot leave files in the packaged folder.
copy_project() {
    mkdir -p "$1"
    cp -R "${ASSETS}/." "$1/"
    rm -rf "${1:?}/godot"
    cp "${TUNING}" "$1/"
}

fail_on_errors() {
    if grep -E "${ERRORS}" "$1"; then
        exit 1
    fi
}

stray="$(find "${ASSETS}" -name '*.import' -not -path "${ASSETS}/godot/*")"
if [ -n "${stray}" ]; then
    echo "godot: import files do not work in the app: ${stray}"
    exit 1
fi

# `--import` aborts on 4.7.2 because the editor singleton is null.
# `--editor` scans every script but still exits 0 on a parse error,
# so the log is what fails the check.
copy_project "${work}/editor"
"${BIN}" --headless --editor --path "${work}/editor" --quit >"${work}/editor.log" 2>&1 || {
    cat "${work}/editor.log"
    exit 1
}
fail_on_errors "${work}/editor.log"
echo "godot: project imported"

copy_project "${work}/smoke"
sed -i 's|^\[autoload\]$|[autoload]\nSmoke="*res://smoke.gd"|' "${work}/smoke/project.godot"
cat >"${work}/smoke/smoke.gd" <<'EOF'
extends Node

## Stands in for the Android plugin, then holds and taps for eight seconds.
class Plugin:
	extends Object

	var ready_calls := 0
	var limit := int(OS.get_environment("SMOKE_LIMIT"))
	var play_from := 0
	var ended_at := 0

	func rewardScene() -> String:
		return "res://%s.tscn" % OS.get_environment("SMOKE_SCENE")

	func prizeLimitSeconds() -> int:
		return limit

	func youngBand() -> bool:
		return OS.get_environment("SMOKE_YOUNG") == "1"

	func livesLine(now: int, most: int) -> String:
		return "%d/%d" % [now, most]

	func worldTheme() -> int:
		return 1

	func seasonIndex() -> int:
		return 2

	func hudText(_key: String) -> String:
		return ""

	func mascotCode() -> String:
		return "hero_pup"

	func childName() -> String:
		return "Ana"

	## With a limit, the start card stays for longer than the limit.
	func introHolding() -> bool:
		if limit == 0:
			return false
		if Time.get_ticks_msec() < 4000:
			return true
		if play_from == 0:
			play_from = Time.get_ticks_msec()
		return false

	func prizeReady() -> void:
		ready_calls += 1

	func completeReward(_ok: bool) -> void:
		if ended_at == 0:
			ended_at = Time.get_ticks_msec()


var plugin := Plugin.new()
var clock := 0.0
var taps := 0


func _enter_tree() -> void:
	Engine.register_singleton("MatAventuras", plugin)


func _process(delta: float) -> void:
	var scene := get_tree().current_scene
	if scene == null or scene.name == "Boot":
		return
	clock += delta
	if plugin.limit > 0:
		_check_limit()
		return
	var size: Vector2 = Host.view_size(self)
	if clock > 0.2 * taps:
		var spot := Vector2(size.x * (0.2 + 0.13 * (taps % 6)), size.y * (0.9 if taps % 2 == 0 else 0.6))
		var touch := InputEventScreenTouch.new()
		touch.index = taps % 3
		touch.position = spot
		touch.pressed = taps % 4 < 2
		Input.parse_input_event(touch)
		taps += 1
	if clock < 8.0:
		return
	if plugin.ready_calls != 1:
		print("SMOKE FAIL prizeReady was called %d times" % plugin.ready_calls)
	if Art._sheets.size() < 3 or Art._sheets.values().has(null) or Art._sounds.values().has(null):
		print("SMOKE FAIL a sheet or sound did not load from raw bytes")
	if DirAccess.dir_exists_absolute("res://godot"):
		print("SMOKE FAIL an import cache was present")
	print("SMOKE DONE")
	set_process(false)
	get_tree().quit()


func _check_limit() -> void:
	if plugin.ended_at == 0 and Time.get_ticks_msec() < 20000:
		return
	var played := plugin.ended_at - plugin.play_from
	if plugin.play_from == 0 or played < plugin.limit * 1000 - 100:
		print("SMOKE FAIL the limit ended the prize after %d ms of play" % played)
	print("SMOKE DONE")
	set_process(false)
	get_tree().quit()
EOF

log="${work}/limit.log"
SMOKE_SCENE=runner SMOKE_YOUNG=1 SMOKE_LIMIT=2 timeout 90 "${BIN}" --headless \
    --path "${work}/smoke" --max-fps 30 >"${log}" 2>&1 || {
        cat "${log}"
        exit 1
    }
fail_on_errors "${log}"
grep -q 'SMOKE DONE' "${log}" || {
    cat "${log}"
    exit 1
}
echo "godot: the limit starts with the play"

for scene in runner kart climb chomp invaders; do
    for young in 1 0; do
        log="${work}/${scene}-${young}.log"
        SMOKE_SCENE="${scene}" SMOKE_YOUNG="${young}" timeout 90 "${BIN}" --headless \
            --path "${work}/smoke" --fixed-fps 30 >"${log}" 2>&1 || {
                cat "${log}"
                exit 1
            }
        fail_on_errors "${log}"
        if ! grep -q 'SMOKE DONE' "${log}"; then
            cat "${log}"
            exit 1
        fi
    done
    echo "godot: ${scene} played"
done
