extends Node

## Bridge to IsolatedEngineActivity plus screen-pixel helpers for prize games.
const DEADZONE := 0.14
const JUMP_FLICK := 56.0
const HudScript := preload("res://hud.gd")
## Finger targets in dp. Small children get the larger one.
const TOUCH_YOUNG := 88.0
const TOUCH_OLDER := 72.0


## One touch pad. [zone] is what a finger can hit and is larger than [face].
class Pad:
	extends RefCounted

	var kind := ""
	var label := ""
	var fill := Color.WHITE
	var face := Rect2()
	var zone := Rect2()
	var fingers: Array[int] = []
	var action: Callable

	func held() -> bool:
		return not fingers.is_empty()


var plugin: Object
var settling := false
var fitted := Vector2.ZERO
var _end_timer: SceneTreeTimer
var _tune: Dictionary = {}
var _hud_layer: CanvasLayer
var _hud: Control
var pads: Array[Pad] = []
## Height of the message line as a share of the screen. Zero puts it where the pads leave room.
var message_at := 0.0
var _calm := -1


var _limit_deadline := 0
var _limit_checked := false
var _ready_sent := false
var _ready_note := false


func _ready() -> void:
	_read_tuning()
	bridge()
	_arm_limit()


func bridge() -> Object:
	# The Android plugin is registered on the render thread after this
	# autoload's _ready, so the first lookup can miss it.
	if plugin == null and Engine.has_singleton("MatAventuras"):
		plugin = Engine.get_singleton("MatAventuras")
	return plugin


func _arm_limit() -> void:
	if _limit_deadline != 0:
		return
	var bridge_plugin := bridge()
	if bridge_plugin == null:
		return
	var seconds := int(bridge_plugin.prizeLimitSeconds())
	if seconds <= 0:
		return
	_limit_deadline = Time.get_ticks_msec() + seconds * 1000


func _process(_delta: float) -> void:
	if intro_hold():
		clear_holds()
	if not _ready_sent:
		_send_ready()
	if not _limit_checked and bridge() != null:
		_arm_limit()
		_limit_checked = true
	if _limit_deadline <= 0:
		return
	if Time.get_ticks_msec() < _limit_deadline:
		return
	_limit_deadline = 0
	finish(false, false)


func _read_tuning() -> void:
	if not FileAccess.file_exists("res://prize-tuning.json"):
		push_error("prize-tuning.json missing")
		return
	var file := FileAccess.open("res://prize-tuning.json", FileAccess.READ)
	if file == null:
		return
	var text := file.get_as_text()
	file.close()
	var parsed: Variant = JSON.parse_string(text)
	if typeof(parsed) != TYPE_DICTIONARY:
		return
	_tune = parsed


func tune(game: String, key: String) -> float:
	var block: Variant = _tune.get(game, {})
	if typeof(block) != TYPE_DICTIONARY:
		return 0.0
	var table: Dictionary = block as Dictionary
	if not table.has(key):
		return 0.0
	var raw: Variant = table[key]
	return float(raw)


func tune_i(game: String, key: String) -> int:
	return int(round(tune(game, key)))


func young() -> bool:
	var bridge_plugin := bridge()
	if bridge_plugin == null:
		return false
	return bool(bridge_plugin.youngBand())


func lives_text(current: int, maximum: int) -> String:
	var bridge_plugin := bridge()
	if bridge_plugin == null:
		return "%d/%d" % [current, maximum]
	return str(bridge_plugin.livesLine(current, maximum))


func world_theme() -> int:
	var bridge_plugin := bridge()
	if bridge_plugin == null:
		return -1
	return int(bridge_plugin.worldTheme())


func season_index() -> int:
	var bridge_plugin := bridge()
	if bridge_plugin == null:
		return -1
	return int(bridge_plugin.seasonIndex())


func hud_text(key: String, fallback: String) -> String:
	var bridge_plugin := bridge()
	if bridge_plugin == null:
		return fallback
	var line := str(bridge_plugin.hudText(key))
	if line == "":
		return fallback
	return line


func mark_ready() -> void:
	_send_ready()


func _send_ready() -> void:
	if _ready_sent:
		return
	var bridge_plugin := bridge()
	if bridge_plugin == null:
		if not _ready_note:
			print("MatPrize bridge pending")
			_ready_note = true
		return
	print("MatPrize ready")
	bridge_plugin.prizeReady()
	_ready_sent = true


func mascot_code() -> String:
	var bridge_plugin := bridge()
	if bridge_plugin:
		return str(bridge_plugin.mascotCode())
	return ""


func mascot_color() -> Color:
	match mascot_code():
		"speedy_hedgehog":
			return Color("1E88E5")
		"hero_pup":
			return Color("FFB300")
		"pink_piglet":
			return Color("EC407A")
		"brave_plumber":
			return Color("43A047")
		"mischievous_alien":
			return Color("7E57C2")
		_:
			return Color("FB8C00")


func child_name() -> String:
	var bridge_plugin := bridge()
	if bridge_plugin:
		return str(bridge_plugin.childName())
	return ""


func view_size(node: Node) -> Vector2:
	var vis := Vector2.ZERO
	var vp := node.get_viewport()
	if vp:
		vis = vp.get_visible_rect().size
	var win := DisplayServer.window_get_size()
	var out := Vector2(maxf(vis.x, float(win.x)), maxf(vis.y, float(win.y)))
	if out.x < 32.0 or out.y < 32.0:
		return Vector2(1280, 720)
	return out


func fit_viewport(node: Node) -> Vector2:
	var size := view_size(node)
	if size == fitted:
		return size
	fitted = size
	var tree := node.get_tree()
	if tree:
		tree.root.content_scale_mode = Window.CONTENT_SCALE_MODE_DISABLED
	return size


func unit(node: Node) -> float:
	var size := view_size(node)
	return minf(size.x, size.y)


## True when the device asks for less movement. The host answers "1" for this key.
func calm() -> bool:
	if _calm < 0 and bridge() != null:
		_calm = 1 if hud_text("reduced_motion", "") == "1" else 0
	return _calm == 1


## Pixels in [amount] dp.
func dp(amount: float) -> float:
	return amount * maxf(float(DisplayServer.screen_get_dpi()), 72.0) / 160.0


## Seed for the level layout. Every launch differs.
func layout_seed() -> int:
	return int(Time.get_unix_time_from_system() * 1000.0) & 0x7fffffff


## CanvasLayer with the picture HUD. Returns the message label, which prize
## scenes write whole sentences to.
func make_hud(node: Node) -> Label:
	var layer := CanvasLayer.new()
	layer.layer = 10
	_hud_layer = layer
	pads.clear()
	node.add_child(layer)
	_hud = HudScript.new()
	_hud.set("host", self)
	layer.add_child(_hud)
	_add_pad("exit", hud_text("exit", "Exit"), Color("E8505B"), Callable())
	return _hud.get("toast") as Label


## Tells the child what to do, using the first [lines] of a localized HUD text.
func hint(text: String, lines: int = 1) -> void:
	var wanted := text.split("\n").slice(0, lines)
	say("\n".join(wanted), 7.0)


func say(line: String, seconds: float = 2.0) -> void:
	if _hud != null:
		_hud.call("say", line, seconds)


func show_lives(now: int, most: int) -> void:
	if _hud != null:
		_hud.call("set_lives", now, most)


func show_count(slot: int, icon: String, now: int, total: int) -> void:
	if _hud != null:
		_hud.call("set_count", slot, icon, now, total)


func add_boost(_node: Node, callback: Callable) -> void:
	_add_pad("boost", hud_text("boost", "Boost"), Color("FB8C00"), callback)


func _add_pad(kind: String, label: String, fill: Color, callback: Callable) -> void:
	var pad := Pad.new()
	pad.kind = kind
	pad.label = label
	pad.fill = fill
	pad.action = callback
	pads.append(pad)
	if _hud != null:
		lay_pads()


## Smallest side of a play pad: a dp floor for the finger, a share of the screen on a tablet.
func pad_side() -> float:
	return maxf(dp(TOUCH_YOUNG if young() else TOUCH_OLDER), unit(_hud) * 0.19)


func lay_pads() -> void:
	var size := view_size(_hud)
	var u := minf(size.x, size.y)
	var inset := safe_pad()
	var far := safe_end(size)
	var side := pad_side()
	var gap := u * 0.03
	var row := far.y - side - gap
	for pad in pads:
		match pad.kind:
			"exit":
				var tall := maxf(dp(48.0), u * 0.088)
				var wide := maxf(tall * 1.9, u * 0.2)
				pad.face = Rect2(far.x - wide - gap * 0.7, inset.y + u * 0.022, wide, tall)
				var reach := maxf(dp(TOUCH_YOUNG if young() else 56.0), tall)
				pad.zone = Rect2(far.x - maxf(reach, wide + gap), inset.y, size.x, reach + inset.y)
				pad.zone.end = Vector2(size.x, inset.y + reach)
			"left":
				pad.face = Rect2(inset.x + gap, row, side * 1.12, side)
			"right":
				pad.face = Rect2(inset.x + gap * 2.0 + side * 1.12, row, side * 1.12, side)
				if steer_buttons:
					pad.face.position.x = far.x - gap - side * 1.12
			"jump":
				pad.face = Rect2(far.x - gap - side * 1.4, row, side * 1.4, side)
			"boost":
				# Above the right arrow. In the middle it would hide the truck.
				pad.face = Rect2(far.x - gap - side * 1.12, row - side - gap * 0.6, side * 1.12, side)
		if pad.kind != "exit":
			pad.zone = pad.face.grow(gap * 0.5)
			pad.zone.end.y = size.y
	_hud.queue_redraw()


## Left and right edge of the free strip between the lower pads, or zero without a jump pad.
func strip_between() -> Vector2:
	var out := Vector2.ZERO
	for pad in pads:
		if pad.kind == "right" and not steer_buttons:
			out.x = pad.face.end.x
		elif pad.kind == "jump":
			out.y = pad.face.position.x
	return out


func pad_at(at: Vector2) -> Pad:
	for pad in pads:
		if pad.zone.has_point(at):
			return pad
	return null


## Every finger is tracked, so one hand can hold an arrow while the other jumps.
## A Godot Button only follows the first finger.
func _input(event: InputEvent) -> void:
	if _hud == null or pads.is_empty() or event.device == InputEvent.DEVICE_ID_EMULATION:
		return
	if event is InputEventScreenTouch:
		var touch := event as InputEventScreenTouch
		if touch.pressed:
			_finger_down(touch.index, touch.position)
		else:
			_finger_up(touch.index, touch.position)
	elif event is InputEventScreenDrag:
		var drag := event as InputEventScreenDrag
		_finger_slide(drag.index, drag.position)
	elif event is InputEventMouseButton:
		var click := event as InputEventMouseButton
		if click.button_index != MOUSE_BUTTON_LEFT:
			return
		if click.pressed:
			_finger_down(-1, click.position)
		else:
			_finger_up(-1, click.position)


func _finger_down(finger: int, at: Vector2) -> void:
	if settling:
		return
	var pad := pad_at(at)
	if pad == null:
		return
	pad.fingers.append(finger)
	_pad_pressed(pad)
	_sync_holds()


func _pad_pressed(pad: Pad) -> void:
	if intro_hold():
		return
	if pad.kind == "jump":
		hold_jump = true
	elif pad.kind == "boost" and pad.action.is_valid():
		pad.action.call()


## Sliding from one arrow to the other changes direction without lifting.
func _finger_slide(finger: int, at: Vector2) -> void:
	var from: Pad = null
	for pad in pads:
		if pad.fingers.has(finger):
			from = pad
	if from == null or not ["left", "right"].has(from.kind):
		return
	var to := pad_at(at)
	if to == null or to == from or not ["left", "right"].has(to.kind):
		return
	from.fingers.erase(finger)
	to.fingers.append(finger)
	_sync_holds()


func _finger_up(finger: int, at: Vector2) -> void:
	for pad in pads:
		if not pad.fingers.has(finger):
			continue
		pad.fingers.erase(finger)
		if pad.kind == "exit" and pad.zone.has_point(at):
			_exit_prize()
	_sync_holds()


func _sync_holds() -> void:
	for pad in pads:
		if pad.kind == "left":
			hold_left = pad.held()
		elif pad.kind == "right":
			hold_right = pad.held()
	_hud.queue_redraw()


func _exit_prize() -> void:
	finish(false, false)


## Pointer sample shared by prize scenes.
## Empty when [event] is not a touch or mouse sample.
## Keys: pos (Vector2), down (bool), up (bool), move (bool), rel (Vector2).
## A finger on a pad belongs to the pad. The mouse events Godot makes up from a
## touch are skipped, or every tap would count twice.
func read_pointer(event: InputEvent) -> Dictionary:
	if event.device == InputEvent.DEVICE_ID_EMULATION:
		return {}
	if event is InputEventScreenTouch or event is InputEventMouseButton:
		if event.pressed and pad_at(event.position) != null:
			return {}
	if event is InputEventScreenTouch:
		return {"pos": event.position, "down": event.pressed, "up": not event.pressed, "move": false, "rel": Vector2.ZERO}
	if event is InputEventMouseButton:
		return {"pos": event.position, "down": event.pressed, "up": not event.pressed, "move": false, "rel": Vector2.ZERO}
	if event is InputEventScreenDrag:
		return {"pos": event.position, "down": false, "up": false, "move": true, "rel": event.relative}
	if event is InputEventMouseMotion and Input.is_mouse_button_pressed(MOUSE_BUTTON_LEFT):
		return {"pos": event.position, "down": false, "up": false, "move": true, "rel": event.relative}
	return {}


func normalized_x(node: Node, pos: Vector2) -> float:
	return pos.x / maxf(view_size(node).x, 1.0)


## Full left/right in [-1, 1]. Centre dead-zone is 0 so a boost tap does not steer.
func axis_from_normalized_x(nx: float) -> float:
	var delta := nx - 0.5
	if absf(delta) <= DEADZONE:
		return 0.0
	return -1.0 if delta < 0.0 else 1.0


func is_jump_flick(dx: float, dy: float) -> bool:
	return dy <= -JUMP_FLICK and absf(dy) >= absf(dx) * 1.2


func safe_pad() -> Vector2:
	var area := DisplayServer.get_display_safe_area()
	return Vector2(float(area.position.x), float(area.position.y))


## Lower right corner of the area that no cutout covers.
func safe_end(size: Vector2) -> Vector2:
	if not OS.has_feature("android"):
		return size
	var area := DisplayServer.get_display_safe_area()
	var out := Vector2(area.end)
	if out.x < size.x * 0.7 or out.y < size.y * 0.7:
		return size
	return Vector2(minf(out.x, size.x), minf(out.y, size.y))


var hold_left := false
var hold_right := false
var hold_jump := false
var steer_buttons := false


func intro_hold() -> bool:
	var bridge_plugin := bridge()
	if bridge_plugin == null:
		return false
	return bool(bridge_plugin.introHolding())


func control_axis() -> float:
	if hold_left == hold_right:
		return 0.0
	return -1.0 if hold_left else 1.0


func consume_jump() -> bool:
	var jump := hold_jump
	hold_jump = false
	return jump


func clear_holds() -> void:
	hold_left = false
	hold_right = false
	hold_jump = false
	for pad in pads:
		if pad.kind != "exit" and pad.held():
			pad.fingers.clear()
			_hud.queue_redraw()


func add_platform_controls(_node: Node) -> void:
	_add_pad("left", "", Color("1E88E5"), Callable())
	_add_pad("right", "", Color("1E88E5"), Callable())
	_add_pad("jump", hud_text("jump", "Saltar"), Color("2EAD55"), Callable())


func add_steer_controls(_node: Node) -> void:
	steer_buttons = true
	_add_pad("left", "", Color("1E88E5"), Callable())
	_add_pad("right", "", Color("1E88E5"), Callable())


func skin_hud(hud: Label, node: Node) -> void:
	var px := maxi(24, int(unit(node) * 0.044))
	if hud.has_meta("skin") and int(hud.get_meta("skin")) == px:
		return
	hud.set_meta("skin", px)
	hud.add_theme_font_size_override("font_size", px)
	hud.add_theme_color_override("font_color", Color.WHITE)
	hud.add_theme_color_override("font_outline_color", Color(0.05, 0.12, 0.28))
	hud.add_theme_constant_override("outline_size", maxi(4, px / 6))


func finish(ok: bool, linger: bool = true) -> void:
	if settling:
		return
	settling = true
	if linger:
		if _hud != null:
			_hud.call("close", ok)
			_ring(ok)
		var tree := get_tree()
		if tree:
			# SceneTree holds the timer. Callers do not wait on finish(), so a
			# coroutine would be dropped and the reward would never complete.
			_end_timer = tree.create_timer(1.6)
			_end_timer.timeout.connect(_complete.bind(ok))
			return
	_complete(ok)


func _complete(ok: bool) -> void:
	var bridge_plugin := bridge()
	if bridge_plugin:
		bridge_plugin.completeReward(ok)
		return
	var later := get_tree()
	if later:
		later.quit()


## Closing notes. The timers belong to the tree, as in finish().
func _ring(ok: bool) -> void:
	var notes: Array[float] = [1.0, 1.26, 1.5, 2.0]
	if not ok:
		Art.play("oops", 1.0)
		return
	for i in notes.size():
		get_tree().create_timer(0.14 * float(i) + 0.01).timeout.connect(Art.play.bind("coin", notes[i]))
