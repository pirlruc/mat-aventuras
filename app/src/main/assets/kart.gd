extends Node2D

## Dirt-road race seen from behind the mascot's truck. Three laps win the prize,
## whatever the place. Distances and speeds come from the shared tuning.
const STRIPS := 46
const DRAW_AHEAD := 140.0
const HORIZON := 0.37
const FRONT := 0.86
const LENS := 11.0
const BEHIND := -2.6
const ROAD_HALF := 0.62
const FOLLOW := 0.78
const PROP_GAP := 11.0
var laps_target := 0
var gates_target := 0
var track_length := 0.0
var cruise := 0.0
var boost_spd := 0.0
var steer_rate := 0.0
var off_road := 0.0
var accel := 0.0
var drift := 0.0
var boost_seconds := 0.0

var distance := 2.0
var lateral := 0.0
var speed := 0.0
var steer := 0.0
var steer_wish := 0.0
var boosting := false
var boost_timer := 0.0
var lap := 0
var gates := 0
var gate_mask := 0
var finished := false
var hud: Label
var curves: Array[float] = []
var hills: Array[float] = []
var widths: Array[float] = []
var palette := 0
var track_seed := 1
var pal_sky: Color = Color("81D4FA")
var pal_haze: Color = Color("4FC3F7")
var pal_mtn: Color = Color("2E7D32")
var pal_grass: Color = Color("43A047")
var pal_dirt: Color = Color("8D6E63")
var pal_line: Color = Color("FFF59D")
var pal_light: Color = Color.WHITE
var rivals: Array[Vector4] = [] # dist, lateral, speed, laps
var nudge_wait := 0.0
var heading := 0.0
var elapsed := 0.0
var was_off := false

var sky: Node2D
var road: Node2D
var sparks: Art.Sparks
var drawn_for := Vector2.ZERO
# Road samples from the nearest strip to the farthest, filled once per frame.
var strip_ahead: PackedFloat32Array = []
var strip_x: PackedFloat32Array = []
var strip_y: PackedFloat32Array = []
var strip_half: PackedFloat32Array = []
var mesh_points: PackedVector2Array = []
var mesh_colors: PackedColorArray = []


func _ready() -> void:
	laps_target = Host.tune_i("kart", "laps")
	gates_target = Host.tune_i("course", "gates")
	track_length = Host.tune("course", "length")
	cruise = Host.tune("kart", "cruise")
	boost_spd = Host.tune("kart", "boost")
	steer_rate = Host.tune("kart", "steer")
	off_road = Host.tune("kart", "offRoad")
	accel = Host.tune("kart", "accel")
	drift = Host.tune("kart", "drift")
	boost_seconds = Host.tune("kart", "boostSeconds")
	speed = cruise
	track_seed = Host.layout_seed()
	palette = track_seed % 4
	Art.want([Art.hero_sheet(), "kit", "toys"], ["coin", "power", "bump", "oops"])
	_roll_track()
	_cache_palette()
	rivals = [
		Vector4(32.0, -0.5, 24.0, 0.0),
		Vector4(58.0, 0.5, 26.0, 0.0),
		Vector4(84.0, 0.0, 23.0, 0.0),
	]
	strip_ahead.resize(STRIPS + 1)
	strip_x.resize(STRIPS + 1)
	strip_y.resize(STRIPS + 1)
	strip_half.resize(STRIPS + 1)
	Host.fit_viewport(self)
	sky = Art.layer(self, _draw_hills, -20)
	road = Art.layer(self, _draw_road, 0)
	sparks = Art.sparks(self, 5)
	hud = Host.make_hud(self)
	Host.add_steer_controls(self)
	Host.add_boost(self, _arm_boost)
	_update_hud(false)
	Host.hint(_play_line(), 2)
	RenderingServer.set_default_clear_color(pal_sky)
	Host.mark_ready()


func _roll_track() -> void:
	var rng := RandomNumberGenerator.new()
	rng.seed = track_seed
	curves.clear()
	hills.clear()
	widths.clear()
	for i in 24:
		curves.append(rng.randf() * 1.7 - 0.85)
		hills.append(rng.randf() * 1.1 - 0.35)
		widths.append(0.82 + rng.randf() * 0.28)


func _cache_palette() -> void:
	var skies := [Color("4DB6F2"), Color("FFB74D"), Color("FF8A65"), Color("1F2A6B")]
	var hazes := [Color("DDF3FF"), Color("FFF0C9"), Color("FFE0C2"), Color("7E6BC4")]
	var mtns := [Color("7CC79A"), Color("D79A62"), Color("B5677B"), Color("3C3F86")]
	var grass := [Color("69C65A"), Color("E8C368"), Color("C98F5C"), Color("3E6E8F")]
	var dirt := [Color("C39A6B"), Color("CFA679"), Color("9A6A4F"), Color("6A628F")]
	var lines := [Color("FFF7C2"), Color("FFFDE7"), Color("FFE9B0"), Color("E6E9FF")]
	pal_sky = skies[palette]
	pal_haze = hazes[palette]
	pal_mtn = mtns[palette]
	pal_grass = grass[palette]
	pal_dirt = dirt[palette]
	pal_line = lines[palette]
	pal_light = Color(0.72, 0.76, 0.98) if palette == 3 else Color.WHITE


func _sample(values: Array[float], dist: float) -> float:
	var wrapped := fposmod(dist, track_length)
	var t := wrapped / track_length * values.size()
	var i := int(t) % values.size()
	var j := (i + 1) % values.size()
	var f := t - int(t)
	f = f * f * (3.0 - 2.0 * f)
	return values[i] + (values[j] - values[i]) * f


func _input(event: InputEvent) -> void:
	if Host.steer_buttons or Host.intro_hold():
		return
	var sample := Host.read_pointer(event)
	if sample.is_empty():
		return
	var pos: Vector2 = sample.pos
	if sample.up:
		steer_wish = 0.0
	else:
		_steer_at(pos)


func _arm_boost() -> void:
	boosting = true


func _steer_at(pos: Vector2) -> void:
	steer_wish = Host.axis_from_normalized_x(Host.normalized_x(self, pos))


func _process(delta: float) -> void:
	if Host.intro_hold():
		return
	Host.fit_viewport(self)
	delta = minf(delta, 0.05)
	elapsed += delta
	if finished:
		road.queue_redraw()
		return
	if boosting:
		boost_timer = boost_seconds
		Art.play("power", 1.3)
	boosting = false
	boost_timer = maxf(boost_timer - delta, 0.0)
	nudge_wait = maxf(nudge_wait - delta, 0.0)
	var off := absf(lateral) > _sample(widths, distance)
	var target := boost_spd if boost_timer > 0.0 else (off_road if off else cruise)
	speed = move_toward(speed, target, accel * delta)
	var curve := _sample(curves, distance)
	if Host.steer_buttons:
		steer_wish = Host.control_axis()
	# The wheel turns over a moment, so a short tap is a small correction.
	steer = move_toward(steer, steer_wish, delta * (2.4 if steer_wish != 0.0 else 7.0))
	lateral = clampf(lateral + steer * absf(steer) * steer_rate * delta + curve * speed * drift * delta, -1.35, 1.35)
	heading += curve * speed * delta
	distance += speed * delta
	if distance >= track_length:
		distance -= track_length
		lap += 1
		gate_mask = 0
		if lap >= laps_target:
			_finish()
			return
		Art.play("coin", 1.3)
		sparks.pop(drawn_for * Vector2(0.5, 0.4), Color("FFF59D"), 14, drawn_for.y * 0.02)
	_step_rivals(delta)
	_nudge_rivals()
	_collect_gates(off)
	if off and not was_off:
		Host.say(Host.hud_text("off_track", "Back on the track!"), 1.6)
	was_off = off
	_update_hud(boost_timer > 0.0)
	sky.queue_redraw()
	road.queue_redraw()


func _step_rivals(delta: float) -> void:
	for i in rivals.size():
		var r := rivals[i]
		var dist := r.x + r.z * delta
		var laps := r.w
		if dist >= track_length:
			dist -= track_length
			laps += 1.0
		var lane := -0.5 + 0.5 * i
		var weave := lane + sin(dist * 0.06 + float(i) * 2.0) * 0.18
		rivals[i] = Vector4(dist, clampf(weave, -0.7, 0.7), r.z, laps)


## Trucks do not crash. A touch slides the child's truck to the free side.
func _nudge_rivals() -> void:
	if nudge_wait > 0.0:
		return
	for r in rivals:
		var gap := _ahead_of(r.x)
		if gap < 5.0 and absf(r.y - lateral) < 0.42:
			var side := 1.0 if lateral >= r.y else -1.0
			lateral = clampf(lateral + side * 0.22, -1.2, 1.2)
			nudge_wait = 0.5
			Art.play("bump")
			return


func _collect_gates(off: bool) -> void:
	for i in gates_target:
		var bit := 1 << i
		if gate_mask & bit:
			continue
		var gate_at := track_length * float(i + 1) / float(gates_target + 1)
		if absf(distance - gate_at) <= 8.0 and not off:
			gate_mask |= bit
			gates = mini(gates + 1, gates_target)
			Art.play("coin", 1.0 + 0.12 * i)
			sparks.pop(Vector2(drawn_for.x * 0.5, drawn_for.y * 0.5), Color("FFE082"), 10, drawn_for.y * 0.016)


func _place() -> int:
	var player := float(lap) * track_length + distance
	var ahead := 0
	for r in rivals:
		if r.w * track_length + r.x > player:
			ahead += 1
	return ahead + 1


func _ahead_of(dist: float) -> float:
	return fposmod(dist - distance, track_length)


# --- picture ---------------------------------------------------------------


## Sky, sun, clouds and two mountain ranges that slide against the bends.
func _draw_hills(canvas: Node2D) -> void:
	drawn_for = Host.view_size(self)
	var size := drawn_for
	var line := size.y * (HORIZON + 0.05)
	Art.gradient(canvas, Rect2(0, 0, size.x, line), pal_sky, pal_haze)
	var sun := Vector2(size.x * 0.72 - fposmod(heading * 0.05, size.x) * 0.2, size.y * 0.24)
	canvas.draw_circle(sun, size.y * 0.075, Color(1, 1, 0.85, 0.3))
	canvas.draw_circle(sun, size.y * 0.05, Color("FFF6C4"))
	var tint := Color(1, 1, 1, 0.92) * Color(pal_light, 1.0)
	var wrap := size.x * 1.5
	for i in 6:
		var cx := fposmod(wrap * float(i) / 6.0 - heading * size.y * 0.0009, wrap) - size.x * 0.2
		var cy := size.y * (0.17 + 0.05 * float((i * 2) % 3))
		Art.stamp_mid(canvas, "cloud", Vector2(cx, cy), size.y * (0.05 + 0.014 * float(i % 3)), i % 2 == 0, tint)
	_draw_range(canvas, size, line, 0.13, heading * 0.0016, pal_mtn.lerp(pal_haze, 0.5))
	_draw_range(canvas, size, line, 0.07, heading * 0.003 + 3.0, pal_mtn)


func _draw_range(canvas: Node2D, size: Vector2, line: float, tall: float, phase: float, fill: Color) -> void:
	var points := PackedVector2Array()
	for i in 33:
		var t := float(i) / 32.0
		var w := t * size.x / size.y * 3.2 + phase
		var peak := 0.55 + 0.28 * sin(w * 1.9) + 0.17 * sin(w * 4.3 + 1.0)
		points.append(Vector2(t * size.x, line - size.y * tall * peak))
	points.append(Vector2(size.x, line + 4.0))
	points.append(Vector2(0, line + 4.0))
	canvas.draw_colored_polygon(points, fill)


func _draw_road(canvas: Node2D) -> void:
	drawn_for = Host.view_size(self)
	_trace_road(drawn_for)
	mesh_points.clear()
	mesh_colors.clear()
	var size := drawn_for
	_quad(0.0, size.x, strip_y[STRIPS], 0.0, size.x, size.y, pal_grass.lerp(pal_haze, 0.3))
	for i in range(STRIPS - 1, -1, -1):
		_draw_strip(size, i)
	var indices := PackedInt32Array()
	for q in mesh_points.size() / 4:
		var b := q * 4
		indices.append_array([b, b + 1, b + 2, b, b + 2, b + 3])
	RenderingServer.canvas_item_add_triangle_array(canvas.get_canvas_item(), indices, mesh_points, mesh_colors)
	_draw_props(canvas)
	_draw_kart(canvas)


## Projects the road ahead. Each strip keeps its middle, height and half width.
func _trace_road(size: Vector2) -> void:
	var horizon := size.y * HORIZON
	var drop := size.y * (FRONT - HORIZON)
	var bend := 0.0
	var turn := 0.0
	var last := BEHIND
	var base := _sample(hills, distance)
	for i in STRIPS + 1:
		var t := float(i) / float(STRIPS)
		var ahead := BEHIND + (DRAW_AHEAD - BEHIND) * t * t
		var step := ahead - last
		last = ahead
		if ahead > 0.0:
			turn += _sample(curves, distance + ahead) * step * 0.0011
			bend += turn * step
		var scale := LENS / (LENS + ahead)
		var rise := (_sample(hills, distance + ahead) - base) * minf(ahead / 40.0, 1.0) * size.y * 0.16
		strip_ahead[i] = ahead
		strip_x[i] = size.x * 0.5 + (bend * 0.62 - lateral * FOLLOW * ROAD_HALF) * size.y * scale
		strip_y[i] = horizon + (drop - rise) * scale
		strip_half[i] = ROAD_HALF * size.y * scale * _sample(widths, distance + ahead)


func _quad(l0: float, r0: float, y0: float, l1: float, r1: float, y1: float, fill: Color) -> void:
	mesh_points.append_array([Vector2(l0, y0), Vector2(r0, y0), Vector2(r1, y1), Vector2(l1, y1)])
	mesh_colors.append_array([fill, fill, fill, fill])


func _draw_strip(size: Vector2, i: int) -> void:
	var y0 := strip_y[i + 1]
	var y1 := strip_y[i] + 1.0
	if y0 > size.y:
		return
	var x0 := strip_x[i + 1]
	var x1 := strip_x[i]
	var h0 := strip_half[i + 1]
	var h1 := strip_half[i]
	var mist := clampf(strip_ahead[i] / DRAW_AHEAD, 0.0, 1.0) * 0.45
	var beat := int(floorf((distance + strip_ahead[i]) / 5.0)) % 2 == 0
	var grass := (pal_grass if beat else pal_grass.darkened(0.07)).lerp(pal_haze, mist)
	var dirt := (pal_dirt if beat else pal_dirt.darkened(0.05)).lerp(pal_haze, mist)
	var kerb := (Color("EF5350") if beat else Color("FFFFFF")).lerp(pal_haze, mist)
	_quad(0.0, size.x, y0, 0.0, size.x, y1, grass)
	_quad(x0 - h0 * 1.1, x0 + h0 * 1.1, y0, x1 - h1 * 1.1, x1 + h1 * 1.1, y1, kerb)
	_quad(x0 - h0, x0 + h0, y0, x1 - h1, x1 + h1, y1, dirt)
	for side: float in [-0.5, 0.5]:
		_quad(x0 + h0 * (side - 0.09), x0 + h0 * (side + 0.09), y0, x1 + h1 * (side - 0.09), x1 + h1 * (side + 0.09), y1, dirt.darkened(0.08))
	if beat:
		_quad(x0 - h0 * 0.02, x0 + h0 * 0.02, y0, x1 - h1 * 0.02, x1 + h1 * 0.02, y1, pal_line.lerp(pal_haze, mist))


## Screen spot of a point on the course: x, y, and the size of one screen height.
func _spot(ahead: float, side: float) -> Vector3:
	var t := sqrt(clampf((ahead - BEHIND) / (DRAW_AHEAD - BEHIND), 0.0, 1.0)) * STRIPS
	var i := mini(int(t), STRIPS - 1)
	var f := clampf((ahead - strip_ahead[i]) / maxf(strip_ahead[i + 1] - strip_ahead[i], 0.001), 0.0, 1.0)
	var scale := LENS / (LENS + ahead)
	var middle := lerpf(strip_x[i], strip_x[i + 1], f)
	return Vector3(middle + side * ROAD_HALF * drawn_for.y * scale, lerpf(strip_y[i], strip_y[i + 1], f), scale)


## Everything that stands up, from the far end to the near one.
func _draw_props(canvas: Node2D) -> void:
	var things: Array[Vector3] = [] # ahead, kind, index
	var first := int(ceilf((distance + 1.0) / PROP_GAP))
	for k in range(first, int((distance + DRAW_AHEAD * 0.92) / PROP_GAP) + 1):
		things.append(Vector3(k * PROP_GAP - distance, 0.0, k))
	for i in gates_target:
		if not gate_mask & (1 << i):
			things.append(Vector3(_ahead_of(track_length * float(i + 1) / float(gates_target + 1)), 1.0, i))
	things.append(Vector3(_ahead_of(track_length - 0.5), 2.0, 0))
	for i in rivals.size():
		things.append(Vector3(_ahead_of(rivals[i].x), 3.0, i))
	things.sort_custom(func(a: Vector3, b: Vector3) -> bool: return a.x > b.x)
	for thing in things:
		if thing.x > DRAW_AHEAD * 0.92 or thing.x < 0.2:
			continue
		match int(thing.y):
			0:
				_draw_roadside(canvas, thing.x, int(thing.z))
			1:
				_draw_arch(canvas, thing.x, "gate")
			2:
				_draw_meta(canvas, thing.x)
			3:
				_draw_rivals(canvas, thing.x, int(thing.z))


func _haze(ahead: float) -> Color:
	var fade := clampf((DRAW_AHEAD * 0.92 - ahead) / 18.0, 0.0, 1.0)
	return Color(pal_light, fade)


## Trees and tents beside the road. The same spot on the course always has the same one.
func _draw_roadside(canvas: Node2D, ahead: float, k: int) -> void:
	var laps_props := maxi(int(track_length / PROP_GAP), 1)
	var roll := absi((k % laps_props) * 7919 + track_seed) % 97
	for side: float in [-1.0, 1.0]:
		var pick := (roll + (31 if side > 0.0 else 0)) % 9
		var far := 1.62 + 0.23 * float((roll + int(side) * 3 + 5) % 6)
		var at := _spot(ahead, side * far)
		var tall := drawn_for.y * at.z
		var foot := Vector2(at.x, at.y)
		var tint := _haze(ahead)
		if pick < 4:
			Art.stamp(canvas, "tree", foot, tall * (0.66 + 0.05 * pick), false, tint)
		elif pick < 6:
			Art.stamp(canvas, "bush", foot, tall * 0.2, false, tint)
		elif pick == 6:
			Art.stamp(canvas, "tents", Vector2(_spot(ahead, side * 2.5).x, at.y), tall * 0.44, side > 0.0, tint)
		elif pick == 7:
			Art.stamp(canvas, "flower", foot, tall * 0.18, false, tint)
		else:
			Art.stamp(canvas, "flag", Vector2(_spot(ahead, side * 1.35).x, at.y), tall * 0.42, false, tint)


func _draw_arch(canvas: Node2D, ahead: float, key: String) -> Rect2:
	var at := _spot(ahead, 0.0)
	var wide := ROAD_HALF * drawn_for.y * at.z * 2.55
	var tall := wide / maxf(Art.width_of(key, 1.0), 0.1)
	Art.stamp(canvas, key, Vector2(at.x, at.y), tall, false, _haze(ahead))
	return Rect2(at.x - wide * 0.5, at.y - tall, wide, tall)


## Finish line: the arch, a chequered banner and a chequered strip on the road.
func _draw_meta(canvas: Node2D, ahead: float) -> void:
	var near := _spot(ahead, 0.0)
	var past := _spot(ahead + 2.4, 0.0)
	var cells := 12
	for row in 2:
		for c in cells:
			var y0 := lerpf(past.y, near.y, float(row) * 0.5)
			var y1 := lerpf(past.y, near.y, float(row + 1) * 0.5)
			var s0 := ROAD_HALF * drawn_for.y * lerpf(past.z, near.z, float(row) * 0.5)
			var s1 := ROAD_HALF * drawn_for.y * lerpf(past.z, near.z, float(row + 1) * 0.5)
			var a := float(c) / cells * 2.0 - 1.0
			var b := float(c + 1) / cells * 2.0 - 1.0
			var mid0 := lerpf(past.x, near.x, float(row) * 0.5)
			var mid1 := lerpf(past.x, near.x, float(row + 1) * 0.5)
			if s1 < 6.0 or y1 - y0 < 0.4:
				continue
			canvas.draw_colored_polygon(
				PackedVector2Array([
					Vector2(mid0 + a * s0, y0), Vector2(mid0 + b * s0, y0), Vector2(mid1 + b * s1, y1), Vector2(mid1 + a * s1, y1),
				]),
				Color.WHITE if (c + row) % 2 == 0 else Color("37474F")
			)
	var box := _draw_arch(canvas, ahead, "arch")
	var cell := box.size.x * 0.46 / 10.0
	var corner := Vector2(box.get_center().x - cell * 5.0, box.position.y + box.size.y * 0.3)
	for c in 20:
		var fill := Color.WHITE if (c % 10 + c / 10) % 2 == 0 else Color("37474F")
		canvas.draw_rect(Rect2(corner + Vector2(c % 10, c / 10) * cell, Vector2(cell, cell)), Color(fill, _haze(ahead).a))


func _draw_rivals(canvas: Node2D, ahead: float, i: int) -> void:
	if ahead > DRAW_AHEAD * 0.9:
		return
	var at := _spot(ahead, rivals[i].y)
	var tall := drawn_for.y * 0.27 * at.z
	var hop := 0.0 if Host.calm() else absf(sin(elapsed * 13.0 + i)) * tall * 0.025
	Art.shadow(canvas, Vector2(at.x, at.y - tall * 0.02), tall * 1.05)
	Art.stamp(canvas, "rival_%d" % i, Vector2(at.x, at.y - hop), tall, false, _haze(ahead))


func _draw_kart(canvas: Node2D) -> void:
	var at := _spot(0.0, lateral)
	var tall := drawn_for.y * 0.34
	var rough := 0.012 if absf(lateral) > _sample(widths, distance) else 0.005
	var hop := 0.0 if Host.calm() else absf(sin(elapsed * 15.0)) * tall * rough * 2.0
	var foot := Vector2(at.x, at.y + drawn_for.y * 0.012)
	Art.shadow(canvas, foot - Vector2(0, tall * 0.03), tall * 0.95)
	if boost_timer > 0.0:
		_draw_flames(canvas, foot, tall)
	var frame := 1
	if steer < -0.25:
		frame = 0
	elif steer > 0.25:
		frame = 2
	Art.stamp(canvas, Art.hero("ride_%d" % frame), foot - Vector2(0, hop), tall, false, pal_light.lerp(Color.WHITE, 0.6), steer * 0.03)


func _draw_flames(canvas: Node2D, foot: Vector2, tall: float) -> void:
	for side: float in [-0.24, 0.24]:
		var root := foot + Vector2(side * tall, -tall * 0.13)
		for ring in 3:
			var reach := tall * (0.2 - 0.05 * ring) * (1.0 if Host.calm() else randf_range(0.8, 1.2))
			var wide := tall * (0.065 - 0.016 * ring)
			var fill: Color = [Color("FF7043"), Color("FFCA28"), Color("FFFDE7")][ring]
			canvas.draw_colored_polygon(
				PackedVector2Array([root + Vector2(-wide, 0), root + Vector2(wide, 0), root + Vector2(0, reach)]), fill
			)
	if Host.calm():
		return
	for i in 8:
		var a := TAU * (float(i) + randf()) / 8.0
		var from := Vector2(drawn_for.x * 0.5, drawn_for.y * 0.45) + Vector2(cos(a), sin(a) * 0.7) * drawn_for.y * 0.62
		canvas.draw_line(from, from + Vector2(cos(a), sin(a) * 0.7) * drawn_for.y * 0.14, Color(1, 1, 1, 0.45), 4.0)


# --- HUD -------------------------------------------------------------------


func _play_line() -> String:
	return Host.hud_text(
		"kart_hud",
		"Left · %s · Right\nPass under the FINISH\nLap %d of %d\nPlace %d of %d\nGates %d/%d%s"
	) % [Host.hud_text("boost", "Boost"), mini(lap + 1, laps_target), laps_target, _place(), rivals.size() + 1, gates, gates_target, ""]


func _update_hud(_show_boost: bool) -> void:
	Host.skin_hud(hud, self)
	Host.show_count(0, "flag", mini(lap + 1, laps_target), laps_target)
	Host.show_count(1, "gate", gates, gates_target)
	Host.show_count(2, "trophy", _place(), rivals.size() + 1)


func _finish() -> void:
	finished = true
	gates = gates_target if gates > gates_target else gates
	hud.text = Host.hud_text("won", "You won!")
	Host.finish(true)
