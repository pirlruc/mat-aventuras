extends Node2D

## Friendly saucers. The mascot's ship throws stars, and a saucer that gets one
## flies home. They drop beach balls. The fleet and the lives come from the tuning.
const COLS := 5
const GLIDE := 3.6
const SHOT_SPEED := 1.1
const SHIP_Y := 0.86
const TOP := 0.11
var fleet := 0
var lives_max := 0
var hit_invuln := 0.0
var hit_x := 0.0
var hit_y := 0.0
var ship_hit_x := 0.0

var ship_x := 0.5
var ship_goal := 0.5
var lean := 0.0
var shot_x := -1.0
var shot_y := -1.0
var aliens := 0
var origin := 0.12
var dir := 1.0
var bomb_x := -1.0
var bomb_y := -1.0
var hits := 0
var lives := 0
var invuln := 0.0
var grace := 0.0
var finished := false
var hud: Label
var fire := false
var held := false
var formation := 0
var rng := RandomNumberGenerator.new()
var leaving: Array[Vector4] = [] # x, y, age, kind
var stars: Array[Vector3] = []

var elapsed := 0.0
var drawn_for := Vector2.ZERO
var space: Node2D
var moon: Node2D
var actors: Node2D
var sparks: Art.Sparks


func _ready() -> void:
	fleet = Host.tune_i("invaders", "fleet")
	lives_max = Host.tune_i("invaders", "lives")
	lives = lives_max
	grace = Host.tune("invaders", "grace")
	hit_invuln = Host.tune("invaders", "hitInvuln")
	hit_x = Host.tune("invaders", "hitX")
	hit_y = Host.tune("invaders", "hitY")
	ship_hit_x = Host.tune("invaders", "shipHitX")
	aliens = (1 << fleet) - 1
	rng.seed = Host.layout_seed()
	formation = rng.randi_range(0, 3)
	for i in 70:
		stars.append(Vector3(rng.randf(), rng.randf() * 0.8, rng.randf_range(0.5, 1.6)))
	Art.want([Art.hero_sheet(), "toys", "space"], ["coin", "throw", "oops", "bump"])
	RenderingServer.set_default_clear_color(Color("1B1F4B"))
	Host.fit_viewport(self)
	space = Art.layer(self, _draw_space, -2, true)
	moon = Art.layer(self, _draw_moon, -1, true)
	actors = Art.layer(self, _draw_actors, 0)
	sparks = Art.sparks(self, 1)
	Host.message_at = 0.54
	hud = Host.make_hud(self)
	_update_hud()
	Host.hint(_play_line())
	Host.mark_ready()


func _input(event: InputEvent) -> void:
	if finished or Host.intro_hold():
		return
	var sample := Host.read_pointer(event)
	if sample.is_empty():
		return
	var pos: Vector2 = sample.pos
	if sample.up:
		held = false
		return
	ship_goal = clampf(Host.normalized_x(self, pos), 0.08, 0.92)
	if sample.down:
		fire = true
		held = true


func _process(delta: float) -> void:
	if Host.intro_hold():
		return
	var size := Host.fit_viewport(self)
	if size != drawn_for:
		drawn_for = size
		space.queue_redraw()
		moon.queue_redraw()
	delta = minf(delta, 0.05)
	elapsed += delta
	var before := ship_x
	ship_x = move_toward(ship_x, ship_goal, delta * GLIDE)
	lean = lerpf(lean, clampf((ship_x - before) / maxf(delta, 0.001) * 0.12, -0.3, 0.3), 0.2)
	for i in range(leaving.size() - 1, -1, -1):
		leaving[i].z += delta
		if leaving[i].z > 1.2:
			leaving.remove_at(i)
	if not finished:
		_play(delta)
	if not Host.calm():
		moon.position.x = (0.5 - ship_x) * drawn_for.x * 0.05
		space.position.x = (0.5 - ship_x) * drawn_for.x * 0.018
	actors.queue_redraw()


func _play(delta: float) -> void:
	invuln = maxf(invuln - delta, 0.0)
	grace = maxf(grace - delta, 0.0)
	# The star leaves once the ship is under the finger, so a tap goes where it points.
	if shot_y < 0.0 and (fire or held) and absf(ship_x - ship_goal) < 0.02:
		shot_x = ship_x
		shot_y = 0.8
		fire = false
		Art.play("throw")
	if shot_y >= 0.0:
		shot_y -= SHOT_SPEED * delta
		if shot_y < hit_y - 0.04:
			shot_y = -1.0
		else:
			_try_hit()
	origin += dir * 0.12 * delta
	if origin < 0.04 or origin > 0.42:
		dir = -dir
		origin = clampf(origin, 0.04, 0.42)
	_step_bomb(delta)
	if aliens == 0:
		finished = true
		hud.text = Host.hud_text("invaders_won", "You won!\nShips %d/%d") % [fleet, fleet]
		Host.finish(true)
	elif lives <= 0:
		finished = true
		hud.text = Host.hud_text("game_over", "Game over")
		Host.finish(false)


## Middle of saucer [i]. The formation only moves a saucer up or down a little.
func _spot(i: int) -> Vector2:
	var col := i % COLS
	var row := i / COLS
	var lift := 0.0
	match formation:
		1:
			lift = 0.022 * absf(float(col) - 2.0)
		2:
			lift = 0.022 * (2.0 - absf(float(col) - 2.0))
		3:
			lift = 0.036 * float(col % 2)
	return Vector2(origin + float(col) * 0.12, 0.12 + float(row) * 0.12 + lift)


func _step_bomb(delta: float) -> void:
	if grace > 0.0 or aliens == 0:
		return
	if bomb_y < 0.0:
		var spawn := _spot(_bomber())
		bomb_x = spawn.x
		bomb_y = spawn.y
	bomb_y += 0.45 * delta
	if bomb_y > 0.95:
		bomb_y = -1.0
	elif absf(bomb_x - ship_x) < ship_hit_x and bomb_y > 0.8 and bomb_y < 0.93 and invuln <= 0.0:
		lives -= 1
		invuln = hit_invuln
		bomb_y = -1.0
		Art.play("oops", 1.1)
		sparks.pop(_at(ship_x, SHIP_Y - 0.05), Color("FFAB91"), 9, drawn_for.y * 0.014)
		_update_hud()


## Any saucer that is still here drops the next ball.
func _bomber() -> int:
	var left: Array[int] = []
	for i in fleet:
		if aliens & (1 << i):
			left.append(i)
	return left[rng.randi_range(0, left.size() - 1)]


func _try_hit() -> void:
	for i in fleet:
		if aliens & (1 << i) == 0:
			continue
		var spot := _spot(i)
		if absf(spot.x - shot_x) < hit_x and absf(spot.y - shot_y) < hit_y:
			aliens &= ~(1 << i)
			hits += 1
			shot_y = -1.0
			leaving.append(Vector4(spot.x, spot.y, 0.0, float(_kind(i))))
			Art.play("coin", 1.0 + 0.03 * hits)
			sparks.pop(_at(spot.x, spot.y), Color("FFF59D"), 9, drawn_for.y * 0.014)
			_update_hud()
			return


func _kind(i: int) -> int:
	return (i / COLS + formation) % 3


func _update_hud() -> void:
	Host.show_lives(lives, lives_max)
	Host.show_count(0, "ufo_0", hits, fleet)


func _play_line() -> String:
	return Host.hud_text("invaders_play", "Swipe to move · tap to shoot\nShips %d/%d\n%s") % [
		hits, fleet, Host.lives_text(lives, lives_max)
	]


# --- picture ---------------------------------------------------------------


## Course units to pixels. The top rows start under the HUD.
func _at(px: float, py: float) -> Vector2:
	return Vector2(px * drawn_for.x, drawn_for.y * (TOP + py * (1.0 - TOP)))


func _draw_space(canvas: Node2D) -> void:
	var size := drawn_for
	var wide := size.x * 0.04
	Art.gradient(canvas, Rect2(-wide, 0, size.x + wide * 2.0, size.y), Color("1B1F4B"), Color("6A4BA3"))
	for star in stars:
		canvas.draw_circle(Vector2(star.x * size.x, star.y * size.y), size.y * 0.0022 * star.z, Color(1, 1, 1, 0.35 + 0.35 * star.z))
	var planet := Vector2(size.x * 0.84, size.y * 0.3)
	_draw_planet(canvas, planet, size.y * 0.12, Color("F0A35E"), Color("D97F45"))
	canvas.draw_set_transform(planet, -0.35, Vector2(1.0, 0.24))
	canvas.draw_arc(Vector2.ZERO, size.y * 0.19, -0.35, PI + 0.35, 48, Color("FFE0B2"), size.y * 0.026, true)
	canvas.draw_set_transform(Vector2.ZERO)
	_draw_planet(canvas, Vector2(size.x * 0.13, size.y * 0.56), size.y * 0.06, Color("6FC7D9"), Color("4AA3BF"))


func _draw_planet(canvas: Node2D, at: Vector2, r: float, fill: Color, band: Color) -> void:
	canvas.draw_circle(at, r * 1.18, Color(fill, 0.14))
	canvas.draw_circle(at, r, fill)
	for i in 3:
		var y := (float(i) - 0.8) * r * 0.55
		var half := sqrt(maxf(r * r - y * y, 0.0)) * 0.94
		Art.panel(canvas, Rect2(at.x - half, at.y + y - r * 0.07, half * 2.0, r * 0.14), band, r * 0.07)
	canvas.draw_circle(at + Vector2(-r, -r) * 0.4, r * 0.16, Color(1, 1, 1, 0.35))


func _draw_moon(canvas: Node2D) -> void:
	var size := drawn_for
	var span := Vector2(-size.x * 0.05, size.x * 1.05)
	var crest := size.y * 0.9
	var swell := size.y * 0.05
	Art.hills(canvas, span, crest - size.y * 0.055, swell * 1.3, size.y, Color("5A4A94"), 1.0)
	var things := ["basemodule_B", "solarpanel", "rocks_B", "lander_A", "windturbine_low", "basemodule_A", "lights", "rocks_A"]
	for i in things.size():
		var x := size.x * (0.05 + 0.128 * i)
		var foot := Vector2(x, Art.hill_y(x, crest, swell, 2.4) + size.y * 0.016)
		Art.stamp(canvas, things[i], foot, size.y * [0.075, 0.055, 0.07, 0.1, 0.1, 0.06, 0.12, 0.04][i], false, Color(0.82, 0.8, 1.0))
	Art.hills(canvas, span, crest, swell, size.y, Color("9C8BD0"), 2.4)
	for i in 9:
		var x := size.x * (0.04 + 0.115 * i)
		canvas.draw_set_transform(Vector2(x, size.y * (0.955 + 0.02 * float(i % 2))), 0.0, Vector2(1.0, 0.32))
		canvas.draw_circle(Vector2.ZERO, size.y * (0.03 + 0.01 * float(i % 3)), Color("8272BC"))
		canvas.draw_set_transform(Vector2.ZERO)


func _draw_actors(canvas: Node2D) -> void:
	if drawn_for == Vector2.ZERO:
		return
	var tall := minf(drawn_for.y * 0.105, drawn_for.x * 0.115 / 1.5)
	var lively := not Host.calm()
	for i in fleet:
		if aliens & (1 << i) == 0:
			continue
		var spot := _spot(i)
		var bob := sin(elapsed * 2.4 + i) * drawn_for.y * 0.005 if lively else 0.0
		Art.stamp_mid(canvas, "ufo_%d" % _kind(i), _at(spot.x, spot.y) + Vector2(0, bob), tall, false, Color.WHITE, sin(elapsed * 1.7 + i) * 0.06 if lively else 0.0)
	for ship in leaving:
		var t := ship.z / 1.2
		var spot := _at(ship.x, ship.y) - Vector2(sin(t * 9.0) * tall * 0.4, t * t * drawn_for.y * 0.6)
		Art.stamp_mid(canvas, "ufo_%d" % int(ship.w), spot, tall * (1.0 - t * 0.6), false, Color(1, 1, 1, 1.0 - t), sin(t * 14.0) * 0.25)
	if shot_y >= 0.0:
		var spot := _at(shot_x, shot_y)
		for i in 3:
			canvas.draw_circle(spot + Vector2(0, tall * (0.45 + 0.28 * i)), tall * (0.13 - 0.03 * i), Color(1.0, 0.93, 0.5, 0.5 - 0.13 * i))
		Art.stamp_mid(canvas, "star", spot, tall * 0.62, false, Color.WHITE, elapsed * 9.0 if lively else 0.0)
	if bomb_y >= 0.0:
		Art.stamp_mid(canvas, "ball", _at(bomb_x, bomb_y), tall * 0.62, false, Color.WHITE, elapsed * 3.0 if lively else 0.0)
	_draw_ship(canvas, tall, lively)


func _draw_ship(canvas: Node2D, tall: float, lively: bool) -> void:
	var at := _at(ship_x, SHIP_Y - 0.02)
	var high := tall * 1.75
	var hover := sin(elapsed * 3.0) * tall * 0.05 if lively else 0.0
	var flame := high * (0.16 + (0.05 * sin(elapsed * 30.0) if lively else 0.0))
	for side: float in [-0.38, 0.0, 0.38]:
		var root := at + Vector2(side * high, high * (0.44 if side != 0.0 else 0.48) + hover)
		canvas.draw_colored_polygon(
			PackedVector2Array([root + Vector2(-high * 0.05, 0), root + Vector2(high * 0.05, 0), root + Vector2(0, flame)]), Color("FFB74D")
		)
	Art.stamp_mid(canvas, Art.hero("pod"), at + Vector2(0, hover), high, false, Art.safe_tint(invuln), lean)
