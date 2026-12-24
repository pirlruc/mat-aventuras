extends Node2D

## Tree house. Walk, jump to the floor above and pick up five letters. A ball rolls
## down from the top. Every floor has an open end, so a missed letter is never lost.
const FLOOR_AT := 0.79
const TOP_FLOOR_AT := 0.27
const OPEN_END := 0.15
const STEP := 1.0 / 120.0
const VOWELS := "AEIOU"
var lives_max := 0
var hit_invuln := 0.0
var near := 0.0
var barrel_speed := 0.0
var barrel_hit_x := 0.0
var floor_snap := 0.0
var jump_v := 0.0
var gravity := 0.0
var move_speed := 0.0
var x := 0.12
var y := 0.12
var vy := 0.0
var on_floor := true
var mask := 0
var barrel_x := 0.9
var barrel_y := 0.78
var barrel_fall := 0.0
var barrel_floor := 3
var form := 0
var lives := 0
var invuln := 0.0
var finished := false
var hud: Label
var move_x := 0.0
var jump_wish := 0.0
var freeze := 0.0
var freeze_for := 1.0
var carry := 0.0
var floors := PackedFloat32Array([0.12, 0.34, 0.56, 0.78])
var letters: Array[Vector2] = []
var fruit := Vector2(0.5, 0.34)
var fruit_taken := false
var mirrored := false
var leaves: Array[Vector3] = []

var elapsed := 0.0
var shown_y := 0.12
var shown_fruit := 1.0
var facing_left := false
var walk_clock := 0.0
var drawn_for := Vector2.ZERO
var ground_at := FLOOR_AT
var house: Node2D
var actors: Node2D
var sparks: Art.Sparks


func _ready() -> void:
	lives_max = Host.tune_i("climb", "lives")
	hit_invuln = Host.tune("climb", "hitInvuln")
	near = Host.tune("climb", "near")
	barrel_speed = Host.tune("climb", "barrelSpeed")
	barrel_hit_x = Host.tune("climb", "barrelHitX")
	floor_snap = Host.tune("climb", "floorSnap")
	jump_v = Host.tune("climbMotion", "jump")
	gravity = Host.tune("climbMotion", "gravity")
	move_speed = Host.tune("climbMotion", "move")
	freeze_for = Host.tune("climb", "freeze")
	lives = lives_max
	Art.want([Art.hero_sheet(), "toys", "kit"], ["coin", "jump", "land", "power", "oops"])
	_roll_level(Host.layout_seed())
	RenderingServer.set_default_clear_color(Color("8FD3F4"))
	Host.fit_viewport(self)
	house = Art.layer(self, _draw_house, 0, true)
	actors = Art.layer(self, _draw_actors, 1)
	sparks = Art.sparks(self, 2)
	hud = Host.make_hud(self)
	Host.add_platform_controls(self)
	_update_hud()
	Host.hint(_play_line())
	Host.mark_ready()


## Open ends alternate from floor to floor. The seed picks the side and the spots.
func _roll_level(level_seed: int) -> void:
	var rng := RandomNumberGenerator.new()
	rng.seed = level_seed
	mirrored = rng.randf() < 0.5
	x = 0.88 if mirrored else 0.12
	facing_left = mirrored
	letters.clear()
	letters.append(Vector2(rng.randf_range(0.36, 0.64), floors[0]))
	letters.append(Vector2(_spot_on(1, rng.randf_range(0.0, 0.3)), floors[1]))
	letters.append(Vector2(_spot_on(2, rng.randf_range(0.0, 0.25)), floors[2]))
	letters.append(Vector2(_spot_on(2, rng.randf_range(0.7, 1.0)), floors[2]))
	letters.append(Vector2(_spot_on(3, rng.randf_range(0.2, 0.8)), floors[3]))
	fruit = Vector2(_spot_on(1, rng.randf_range(0.6, 0.95)), floors[1])
	barrel_floor = 3
	barrel_y = floors[3]
	barrel_x = 0.95 if _roll_way(3) < 0.0 else 0.05
	for i in 26:
		leaves.append(Vector3(rng.randf(), rng.randf(), rng.randf_range(0.7, 1.25)))


## True when the open end of floor [i] is on the right.
func _opens_right(i: int) -> bool:
	return (i % 2 == 1) != mirrored


func _spot_on(i: int, share: float) -> float:
	if _opens_right(i):
		return lerpf(0.16, 0.76, share)
	return lerpf(0.24, 0.84, share)


func _solid(i: int, px: float) -> bool:
	if i == 0:
		return true
	return px < 1.0 - OPEN_END if _opens_right(i) else px > OPEN_END


## The ball rolls to the open end, drops, and comes back on the floor below.
func _roll_way(i: int) -> float:
	return 1.0 if _opens_right(i) else -1.0


func _process(delta: float) -> void:
	if Host.intro_hold():
		return
	var size := Host.fit_viewport(self)
	if size != drawn_for:
		drawn_for = size
		# Pads have a fixed size in dp, so on a phone they reach higher up the screen.
		ground_at = minf(FLOOR_AT, 1.0 - (Host.pad_side() + _u() * 0.04) / size.y)
		house.queue_redraw()
	delta = minf(delta, 0.05)
	elapsed += delta
	if not finished:
		_play(delta)
	shown_y = y if absf(shown_y - y) < 0.004 else lerpf(shown_y, y, 1.0 - exp(-delta * 20.0))
	actors.queue_redraw()


func _play(delta: float) -> void:
	# Protection starts to run out when the child can move again.
	if freeze <= 0.0:
		invuln = maxf(invuln - delta, 0.0)
	jump_wish = maxf(jump_wish - delta, 0.0)
	if freeze > 0.0:
		freeze = maxf(freeze - delta, 0.0)
		move_x = 0.0
		Host.clear_holds()
	else:
		move_x = Host.control_axis()
		if Host.consume_jump():
			jump_wish = 0.16
	if move_x != 0.0:
		facing_left = move_x < 0.0
		walk_clock += delta
	carry += delta
	while carry >= STEP:
		carry -= STEP
		_advance(STEP)
	_collect()
	if _letter_count() >= letters.size():
		finished = true
		hud.text = Host.hud_text("climb_won", "You won!\nLetters 5/5")
		Host.finish(true)
		return
	if not fruit_taken and absf(x - fruit.x) < near and absf(y - fruit.y) < near:
		fruit_taken = true
		form = 1
		Art.play("power")
		Host.say(Host.hud_text("grew", "You grew!"))
		sparks.pop(_at(fruit.x, fruit.y) - Vector2(0, _u() * 0.05), Color("B2FF59"), 10, _u() * 0.014)
	_step_ball(delta)
	if lives <= 0:
		finished = true
		hud.text = Host.hud_text("game_over", "Game over")
		Host.finish(false)


## Short steps. At 30 frames a second one step per frame lost the height that
## reaches the next floor.
func _advance(dt: float) -> void:
	if jump_wish > 0.0 and on_floor:
		vy = jump_v
		on_floor = false
		jump_wish = 0.0
		Art.play("jump")
	vy += gravity * dt
	x = clampf(x + move_x * move_speed * dt, 0.06, 0.94)
	y += vy * dt
	_land()


func _land() -> void:
	var was_air := not on_floor
	on_floor = false
	if vy > 0.0:
		return
	for i in floors.size():
		var floor_y := floors[i]
		# Rising feet are caught a little early, falling ones only at the floor.
		if y <= floor_y and y >= floor_y - (near if vy > -0.12 else 0.03) and _solid(i, x):
			y = floor_y
			vy = 0.0
			on_floor = true
			if was_air:
				Art.play("land", 1.2)
			return
	if y <= floors[0]:
		y = floors[0]
		vy = 0.0
		on_floor = true


func _collect() -> void:
	for i in letters.size():
		var bit := 1 << i
		if mask & bit:
			continue
		var spot := letters[i]
		if absf(x - spot.x) < near * 0.7 and absf(y - spot.y) < near:
			mask |= bit
			Art.play("coin", 1.0 + 0.1 * _letter_count())
			sparks.pop(_at(spot.x, spot.y) - Vector2(0, _u() * 0.06), Color("FFE082"), 9, _u() * 0.014, VOWELS[i])
			_update_hud()


func _step_ball(delta: float) -> void:
	if barrel_y > floors[barrel_floor] + 0.001:
		barrel_fall += gravity * delta
		barrel_y = maxf(barrel_y + barrel_fall * delta, floors[barrel_floor])
	else:
		barrel_fall = 0.0
	var way := _roll_way(barrel_floor)
	barrel_x += way * barrel_speed * delta
	if barrel_floor > 0 and not _solid(barrel_floor, barrel_x - way * 0.03):
		barrel_floor -= 1
	elif barrel_x > 1.06 or barrel_x < -0.06:
		barrel_floor = 3
		barrel_y = floors[3] + 0.2
		barrel_x = 0.95 if _roll_way(3) < 0.0 else 0.05
	if invuln > 0.0 or absf(y - barrel_y) >= floor_snap or absf(x - barrel_x) >= barrel_hit_x:
		return
	invuln = hit_invuln
	sparks.pop(_at(x, y) - Vector2(0, _u() * 0.06), Color("FFAB91"), 7, _u() * 0.013)
	Art.play("oops", 1.2)
	if form == 1:
		form = 0
		return
	lives -= 1
	freeze = freeze_for
	Host.clear_holds()
	_update_hud()


func _letter_count() -> int:
	var n := 0
	var v := mask
	while v != 0:
		n += v & 1
		v >>= 1
	return n


func _play_line() -> String:
	return Host.hud_text("climb_play", "Arrows to walk. Jump to climb.\nLetters %d/5 · %s%s") % [
		_letter_count(), Host.lives_text(lives, lives_max), ""
	]


func _update_hud() -> void:
	Host.show_lives(lives, lives_max)
	Host.show_count(0, "tile", _letter_count(), letters.size())


# --- picture ---------------------------------------------------------------


func _u() -> float:
	return minf(drawn_for.x, drawn_for.y)


## Course units to pixels. The lowest floor stays above the touch pads.
func _at(px: float, py: float) -> Vector2:
	return Vector2(px * drawn_for.x, drawn_for.y * lerpf(ground_at, TOP_FLOOR_AT, (py - floors[0]) / (floors[3] - floors[0])))


func _draw_house(canvas: Node2D) -> void:
	var size := drawn_for
	var u := _u()
	Art.gradient(canvas, Rect2(Vector2.ZERO, size), Color("6EC6F0"), Color("E4F7EC"))
	for i in 6:
		Art.stamp_mid(canvas, "cloud", Vector2(size.x * (0.06 + 0.18 * i), size.y * (0.2 + 0.13 * float((i * 2) % 3))), u * 0.09, i % 2 == 0, Color(1, 1, 1, 0.75))
	Art.hills(canvas, Vector2(-10, size.x + 10), size.y * 0.66, u * 0.12, size.y, Color("A8DFB4"), 0.4)
	Art.hills(canvas, Vector2(-10, size.x + 10), size.y * 0.75, u * 0.08, size.y, Color("7FCB8E"), 2.0)
	_draw_trunk(canvas, size, u)
	for i in range(floors.size() - 1, 0, -1):
		_draw_plank(canvas, i, u)
	var ground := _at(0, floors[0]).y
	Art.panel(canvas, Rect2(-20, ground, size.x + 40, size.y), Color("A9713F"), 6.0)
	Art.panel(canvas, Rect2(-20, ground - u * 0.008, size.x + 40, u * 0.034), Color("58BE57"), u * 0.012)
	Art.panel(canvas, Rect2(-20, ground - u * 0.008, size.x + 40, u * 0.012), Color("8BE07F"), u * 0.005)
	for i in 9:
		var at := Vector2(size.x * (0.05 + 0.112 * i), ground)
		Art.stamp(canvas, ["flower", "tuft", "bush"][i % 3], at, u * [0.055, 0.03, 0.05][i % 3])


## The trunk stands in the middle, with its crown behind the upper floors.
func _draw_trunk(canvas: Node2D, size: Vector2, u: float) -> void:
	var ground := _at(0, floors[0]).y
	var mid := size.x * 0.5
	for leaf in leaves:
		var a := leaf.x * TAU
		var at := Vector2(mid + cos(a) * size.x * 0.4 * sqrt(leaf.y), size.y * 0.25 + sin(a) * size.y * 0.17 * sqrt(leaf.y))
		canvas.draw_circle(at, u * 0.15 * leaf.z, Color("67B96E"))
	for leaf in leaves:
		var a := leaf.x * TAU
		var at := Vector2(mid + cos(a) * size.x * 0.36 * sqrt(leaf.y), size.y * 0.23 + sin(a) * size.y * 0.15 * sqrt(leaf.y))
		canvas.draw_circle(at, u * 0.11 * leaf.z, Color("7CCB80"))
	var wide := u * 0.13
	canvas.draw_colored_polygon(
		PackedVector2Array([
			Vector2(mid - wide * 0.7, size.y * 0.3), Vector2(mid + wide * 0.7, size.y * 0.3),
			Vector2(mid + wide, ground - u * 0.06), Vector2(mid + wide * 1.7, ground + 4.0),
			Vector2(mid - wide * 1.7, ground + 4.0), Vector2(mid - wide, ground - u * 0.06),
		]),
		Color("A67C52")
	)
	for i in 4:
		var ly := lerpf(size.y * 0.36, ground - u * 0.08, float(i) / 3.0)
		Art.panel(canvas, Rect2(mid - wide * 0.45 + wide * 0.3 * (i % 2), ly, wide * 0.6, u * 0.014), Color("8A633F"), u * 0.007)


func _draw_plank(canvas: Node2D, i: int, u: float) -> void:
	var left := 0.0 if _opens_right(i) else OPEN_END
	var right := 1.0 - OPEN_END if _opens_right(i) else 1.0
	var a := _at(left, floors[i])
	var b := _at(right, floors[i])
	if _opens_right(i):
		a.x -= u * 0.05
	else:
		b.x += u * 0.05
	var tall := u * 0.036
	Art.panel(canvas, Rect2(a.x, a.y + tall * 0.35, b.x - a.x, tall), Color("8A5A33"), tall * 0.4)
	Art.panel(canvas, Rect2(a.x, a.y, b.x - a.x, tall), Color("D29A5E"), tall * 0.4)
	Art.panel(canvas, Rect2(a.x + 4.0, a.y, b.x - a.x - 8.0, tall * 0.36), Color("EFC48A"), tall * 0.18)
	var seam := a.x + u * 0.16
	while seam < b.x - u * 0.05:
		canvas.draw_line(Vector2(seam, a.y + tall * 0.2), Vector2(seam, a.y + tall * 0.9), Color("A8713F"), 3.0)
		seam += u * 0.2


func _draw_actors(canvas: Node2D) -> void:
	if drawn_for == Vector2.ZERO:
		return
	var u := _u()
	var lively := not Host.calm()
	for i in letters.size():
		if mask & (1 << i):
			continue
		var bob := sin(elapsed * 3.0 + i) * u * 0.006 if lively else 0.0
		_draw_letter(canvas, _at(letters[i].x, letters[i].y) - Vector2(0, u * 0.058 + bob), u * 0.082, VOWELS[i])
	if not fruit_taken:
		var swell := 1.0 + (0.06 * sin(elapsed * 4.0) if lively else 0.0)
		Art.stamp(canvas, "apple", _at(fruit.x, fruit.y), u * 0.085 * swell)
	var ball := _at(barrel_x, barrel_y)
	Art.shadow(canvas, _at(barrel_x, floors[barrel_floor]), u * 0.07)
	Art.stamp_mid(canvas, "ball", ball - Vector2(0, u * 0.043), u * 0.086, false, Color.WHITE, barrel_x * drawn_for.x / (u * 0.043))
	_draw_hero(canvas, u)


func _draw_letter(canvas: Node2D, middle: Vector2, side: float, letter: String) -> void:
	Art.stamp_mid(canvas, "tile", middle, side)
	var font := ThemeDB.fallback_font
	var px := maxi(int(side * 0.66), 8)
	var wide := font.get_string_size(letter, HORIZONTAL_ALIGNMENT_LEFT, -1, px).x
	var at := middle + Vector2(-wide * 0.5, px * 0.35)
	canvas.draw_string_outline(font, at, letter, HORIZONTAL_ALIGNMENT_LEFT, -1, px, maxi(px / 8, 2), Color("7A3E00"))
	canvas.draw_string(font, at, letter, HORIZONTAL_ALIGNMENT_LEFT, -1, px, Color("7A3E00"))


func _draw_hero(canvas: Node2D, u: float) -> void:
	var tall := u * (0.15 if form == 1 else 0.122)
	var foot := _at(x, shown_y)
	if on_floor:
		Art.shadow(canvas, foot, u * 0.085)
	Art.stamp(canvas, Art.walk_frame(move_x != 0.0, not on_floor, walk_clock), foot + Vector2(0, u * 0.004), tall, facing_left, Art.safe_tint(invuln))
