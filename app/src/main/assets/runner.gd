extends Node2D

## Side-scroller. Hold an arrow to walk and jump over pits and critters.
## The prize is won with the coin count from the shared tuning.
const GROUND_Y := 520.0
const VIEW_H := 540.0
const GROUND_AT := 0.72
const STEP := 1.0 / 120.0
const CHUNK := 250.0
const START_X := 120.0
const REACH := 34.0
const HERO_H := 82.0
const SAFE_TIME := 1.6
const JUMP_MEMORY := 0.16
const EDGE_GRACE := 0.1

var coins_target := 0
var speed := 0.0
var gravity := 0.0
var jump_v := 0.0
var x := START_X
var y := GROUND_Y
var vy := 0.0
var coins := 0
var move_x := 0.0
var finished := false
var on_ground := true
var in_pit_fall := false
var theme: int = 0
var hud: Label
var length := 0.0
var coin_spots: Array[Vector2] = []
var taken: Array[bool] = []
var pits: Array[Vector2] = []
var ledges: Array[Rect2] = []
var parts: Array[Dictionary] = []
var enemies: Array[Vector3] = [] # min_x, max_x, speed
var stomped: Array[bool] = []
var power_spots: Array[Vector2] = []
var power_grow: Array[bool] = []
var power_taken: Array[bool] = []
var camera_x := 0.0
var pal_sky: Color = Color("7EC0ED")
var pal_low: Color = Color("E1F5FE")
var pal_grass: Color = Color("3D9E2F")
var pal_dirt: Color = Color("C75A1A")
var pal_hill: Color = Color("8FD19E")
var form := 0
var star_timer := 0.0
var safe_time := 0.0
var freeze := 0.0
var freeze_for := 1.0
var jump_wish := 0.0
var edge_time := 0.0
var elapsed := 0.0
var carry := 0.0
var facing_left := false
var walk_clock := 0.0
var squash := 0.0

var sky: Node2D
var clouds: Node2D
var far: Node2D
var near: Node2D
var world: Node2D
var actors: Node2D
var sparks: Art.Sparks
var drawn_for := Vector2.ZERO


func _ready() -> void:
	coins_target = Host.tune_i("runner", "coins")
	speed = Host.tune("runner", "pixelSpeed")
	gravity = Host.tune("runner", "pixelGravity")
	jump_v = Host.tune("runner", "pixelJump")
	freeze_for = Host.tune("runner", "freeze")
	Art.want([Art.hero_sheet(), "kit", "toys"], ["coin", "jump", "land", "power", "bump", "oops"])
	var chosen := Host.world_theme()
	theme = posmod(chosen, 4) if chosen >= 0 else 0
	_cache_palette()
	var season := Host.season_index()
	if season >= 0:
		_apply_season(season)
	Host.fit_viewport(self)
	_roll_level(Host.layout_seed())
	sky = Art.layer(self, _draw_sky, -40)
	clouds = Art.layer(self, _draw_clouds, -30, true)
	far = Art.layer(self, _draw_far, -20)
	near = Art.layer(self, _draw_near, -10, true)
	world = Art.layer(self, _draw_world, 0, true)
	actors = Art.layer(world, _draw_actors, 1)
	sparks = Art.sparks(world, 2)
	hud = Host.make_hud(self)
	Host.add_platform_controls(self)
	RenderingServer.set_default_clear_color(pal_sky)
	camera_x = x
	_update_hud()
	Host.hint(_play_line())
	_fit_world()
	Host.mark_ready()


func _apply_season(season: int) -> void:
	var tints := [Color("E3F2FD"), Color("C8E6C9"), Color("FFF9C4"), Color("FFE0B2")]
	pal_sky = pal_sky.lerp(tints[posmod(season, 4)], 0.25)


func _cache_palette() -> void:
	var skies := [Color("5DB7F0"), Color("FFA45C"), Color("35B6D9"), Color("3B3F8F")]
	var lows := [Color("DFF4FF"), Color("FFE7B8"), Color("D6FBEA"), Color("C38BD9")]
	var grass := [Color("5CC24A"), Color("E0B84C"), Color("3DB57A"), Color("6C9BD2")]
	var dirt := [Color("B9743F"), Color("C98A4B"), Color("8C6A4F"), Color("5A5490")]
	var hill := [Color("8ED69B"), Color("F3B873"), Color("74CFB0"), Color("7269B8")]
	pal_sky = skies[theme]
	pal_low = lows[theme]
	pal_grass = grass[theme]
	pal_dirt = dirt[theme]
	pal_hill = hill[theme]


## Deals the course from a shuffled set of chunks, so every launch has the same
## amount of coins, pits and critters in another order.
func _roll_level(level_seed: int) -> void:
	var rng := RandomNumberGenerator.new()
	rng.seed = level_seed
	var kinds: Array[String] = ["pit", "ledge", "critter", "pit", "ledge", "critter", "coins", "steps", "pit"]
	for i in range(kinds.size() - 1, 0, -1):
		var j := rng.randi_range(0, i)
		var held := kinds[i]
		kinds[i] = kinds[j]
		kinds[j] = held
	kinds.insert(0, "coins")
	kinds.insert(3, "apple")
	kinds.insert(8, "star")
	var at := 220.0
	for kind in kinds:
		_add_chunk(kind, at, rng)
		at += CHUNK
	length = at + 220.0
	taken.resize(coin_spots.size())
	taken.fill(false)
	stomped.resize(enemies.size())
	stomped.fill(false)
	power_taken.resize(power_spots.size())
	power_taken.fill(false)
	_add_part("flag", Vector2(length - 90.0, GROUND_Y), 110.0, false)
	var spot := 30.0
	while spot < length:
		if not _near_pit(spot, 34.0):
			var pick := rng.randi_range(0, 5)
			if pick == 0:
				_add_part("tree", Vector2(spot, GROUND_Y + 4.0), rng.randf_range(120.0, 170.0), true)
			elif pick == 1:
				_add_part("bush", Vector2(spot, GROUND_Y + 4.0), rng.randf_range(34.0, 52.0), true)
			elif pick <= 3:
				_add_part("flower", Vector2(spot, GROUND_Y + 2.0), rng.randf_range(26.0, 36.0), true)
			else:
				_add_part("tuft", Vector2(spot, GROUND_Y + 2.0), rng.randf_range(16.0, 24.0), true)
		spot += rng.randf_range(58.0, 120.0)


func _add_chunk(kind: String, at: float, rng: RandomNumberGenerator) -> void:
	var mid := at + CHUNK * 0.5
	var low := GROUND_Y - 34.0
	match kind:
		"pit":
			var half := rng.randf_range(32.0, 40.0)
			pits.append(Vector2(mid - half, mid + half))
			coin_spots.append(Vector2(mid, GROUND_Y - 112.0))
		"ledge":
			var top := GROUND_Y - rng.randf_range(84.0, 100.0)
			ledges.append(Rect2(mid - 75.0, top, 150.0, 26.0))
			coin_spots.append(Vector2(mid - 32.0, top - 32.0))
			coin_spots.append(Vector2(mid + 32.0, top - 32.0))
		"steps":
			ledges.append(Rect2(mid - 105.0, GROUND_Y - 70.0, 96.0, 26.0))
			ledges.append(Rect2(mid + 12.0, GROUND_Y - 128.0, 100.0, 26.0))
			coin_spots.append(Vector2(mid - 58.0, GROUND_Y - 102.0))
			coin_spots.append(Vector2(mid + 62.0, GROUND_Y - 160.0))
		"critter":
			enemies.append(Vector3(at + 40.0, at + CHUNK - 40.0, rng.randf_range(34.0, 52.0)))
			coin_spots.append(Vector2(mid, GROUND_Y - 104.0))
		"coins":
			for i in 2:
				coin_spots.append(Vector2(mid - 36.0 + 72.0 * i, low))
		"apple", "star":
			power_spots.append(Vector2(mid, GROUND_Y - 40.0))
			power_grow.append(kind == "apple")


func _add_part(key: String, foot: Vector2, height: float, behind: bool) -> void:
	parts.append({"key": key, "foot": foot, "height": height, "behind": behind})


func _near_pit(px: float, margin: float) -> bool:
	for pit in pits:
		if px > pit.x - margin and px < pit.y + margin:
			return true
	return false


func _process(delta: float) -> void:
	if Host.intro_hold():
		return
	Host.fit_viewport(self)
	delta = minf(delta, 0.05)
	elapsed += delta
	squash = maxf(squash - delta * 5.0, 0.0)
	if not finished:
		_read_controls(delta)
		carry += delta
		while carry >= STEP:
			carry -= STEP
			_advance(STEP)
		if y > GROUND_Y + 240.0:
			_climb_out()
		_collect_coins()
		_collect_powers()
		_bump_enemies()
	_fit_world()
	actors.queue_redraw()


func _read_controls(delta: float) -> void:
	star_timer = maxf(star_timer - delta, 0.0)
	if freeze <= 0.0:
		safe_time = maxf(safe_time - delta, 0.0)
	jump_wish = maxf(jump_wish - delta, 0.0)
	if star_timer <= 0.0 and form == 2:
		form = 1
	if freeze > 0.0:
		freeze = maxf(freeze - delta, 0.0)
		move_x = 0.0
		Host.clear_holds()
	else:
		move_x = move_toward(move_x, Host.control_axis(), delta * 9.0)
		if Host.consume_jump():
			jump_wish = JUMP_MEMORY
	if absf(move_x) > 0.05:
		facing_left = move_x < 0.0
		walk_clock += delta * absf(move_x)


## One short step. Long frames run several, so a slow tablet jumps as high as a fast one.
func _advance(dt: float) -> void:
	edge_time = EDGE_GRACE if on_ground else maxf(edge_time - dt, 0.0)
	if jump_wish > 0.0 and edge_time > 0.0 and not in_pit_fall:
		vy = jump_v
		on_ground = false
		edge_time = 0.0
		jump_wish = 0.0
		Art.play("jump")
	vy += gravity * dt
	y += vy * dt
	if not in_pit_fall:
		x = clampf(x + move_x * speed * dt, 40.0, length - 60.0)
	_land()


func _land() -> void:
	var was_air := not on_ground
	var fall := vy
	on_ground = false
	var over_pit := _in_pit(x)
	if over_pit and y >= GROUND_Y + 2.0:
		in_pit_fall = true
	if in_pit_fall:
		return
	if y >= GROUND_Y and not over_pit:
		_stand(GROUND_Y, was_air, fall)
		return
	for ledge in ledges:
		var on_x := x + 10.0 > ledge.position.x and x - 10.0 < ledge.end.x
		if on_x and vy >= 0.0 and y >= ledge.position.y and y <= ledge.position.y + 18.0:
			_stand(ledge.position.y, was_air, fall)
			return


func _stand(floor_y: float, was_air: bool, fall: float) -> void:
	y = floor_y
	vy = 0.0
	on_ground = true
	if was_air and fall > 200.0:
		squash = 1.0
		Art.play("land", 1.2)


func _in_pit(px: float) -> bool:
	for pit in pits:
		if px > pit.x + 6.0 and px < pit.y - 6.0:
			return true
	return false


func _climb_out() -> void:
	x = _safe_x()
	y = GROUND_Y
	vy = 0.0
	on_ground = true
	in_pit_fall = false
	safe_time = SAFE_TIME
	freeze = freeze_for
	move_x = 0.0
	Host.clear_holds()
	Art.play("oops")
	sparks.pop(Vector2(x, y - 40.0), Color.WHITE, 8, 9.0)


func _safe_x() -> float:
	var best := START_X
	for pit in pits:
		if pit.x < x and pit.x - 60.0 > best:
			best = pit.x - 60.0
	return best


func _hero_mid() -> Vector2:
	return Vector2(x, y - HERO_H * 0.42)


func _collect_coins() -> void:
	for i in coin_spots.size():
		if taken[i] or absf(x - coin_spots[i].x) > REACH or absf(_hero_mid().y - coin_spots[i].y) > 52.0:
			continue
		taken[i] = true
		coins = mini(coins + 1, coins_target)
		Art.play("coin", 1.0 + 0.04 * coins)
		sparks.pop(coin_spots[i], Color("FFE082"), 7, 8.0, "+1")
		_update_hud()
		if coins >= coins_target:
			finished = true
			hud.text = Host.hud_text("won", "You won!")
			Host.finish(true)
			return


func _collect_powers() -> void:
	for i in power_spots.size():
		if power_taken[i] or absf(x - power_spots[i].x) > REACH or absf(_hero_mid().y - power_spots[i].y) > 60.0:
			continue
		power_taken[i] = true
		Art.play("power")
		sparks.pop(power_spots[i], Color("B2FF59") if power_grow[i] else Color("FFF59D"), 12, 10.0)
		if power_grow[i]:
			form = maxi(form, 1)
			Host.say(Host.hud_text("grew", "You grew!"))
		else:
			form = 2
			star_timer = 3.2
			Host.say(Host.hud_text("star", "Star!"))


func _enemy_x(enemy: Vector3) -> float:
	var span := enemy.y - enemy.x
	var phase := fposmod(elapsed * enemy.z, span * 2.0)
	if phase <= span:
		return enemy.x + phase
	return enemy.y - (phase - span)


## A critter that is jumped on falls asleep and stays harmless.
func _bump_enemies() -> void:
	for i in enemies.size():
		if stomped[i]:
			continue
		var ex := _enemy_x(enemies[i])
		if absf(x - ex) > 34.0 or y < GROUND_Y - 44.0:
			continue
		if (not on_ground and vy > 0.0) or form == 2:
			stomped[i] = true
			enemies[i] = Vector3(ex, ex + 0.01, 0.0)
			vy = jump_v * 0.6
			on_ground = false
			Art.play("bump")
			sparks.pop(Vector2(ex, GROUND_Y - 40.0), Color("FFF59D"), 8, 9.0)
		elif safe_time <= 0.0 and on_ground:
			_hop_back(ex)


## A bump costs the grown size, or a short hop back. It never sends the child to the start.
func _hop_back(from_x: float) -> void:
	if form >= 1:
		form = 0
	safe_time = SAFE_TIME
	freeze = freeze_for
	move_x = 0.0
	Host.clear_holds()
	var away := -1.0 if x < from_x else 1.0
	var landing := clampf(x + away * 56.0, 40.0, length - 60.0)
	if not _near_pit(landing, 20.0):
		x = landing
	vy = jump_v * 0.35
	on_ground = false
	Art.play("oops", 1.2)
	sparks.pop(_hero_mid(), Color("FFAB91"), 6, 8.0)


func _update_hud() -> void:
	Host.show_count(0, "coin_0", coins, coins_target)


func _play_line() -> String:
	return Host.hud_text("runner_play", "Arrows to walk. Jump up.\nCoins %d/%d%s") % [coins, coins_target, ""]


# --- picture ---------------------------------------------------------------


func _fit_world() -> void:
	var size := Host.view_size(self)
	var s := size.y / VIEW_H
	if size != drawn_for:
		drawn_for = size
		for still: Node2D in [sky, clouds, far, near]:
			still.queue_redraw()
	var ahead := x + (-40.0 if facing_left else 40.0)
	var ease := 1.0 if Host.calm() else 0.12
	camera_x = lerpf(camera_x, ahead, ease)
	var left := clampf(camera_x - size.x / s * 0.42, 0.0, maxf(length - size.x / s, 0.0))
	world.scale = Vector2(s, s)
	world.position = Vector2(-left * s, size.y * GROUND_AT - GROUND_Y * s)
	clouds.position.x = -left * s * 0.12
	far.position.x = -left * s * 0.25
	near.position.x = -left * s * 0.5


func _draw_sky(canvas: Node2D) -> void:
	var size := drawn_for
	Art.gradient(canvas, Rect2(Vector2.ZERO, size), pal_sky, pal_low)
	var sun := Vector2(size.x * 0.76, size.y * 0.27)
	canvas.draw_circle(sun, size.y * 0.13, Color(1, 1, 0.85, 0.25))
	canvas.draw_circle(sun, size.y * 0.085, Color("FFF3B0") if theme != 3 else Color("FFFDE7"))


func _draw_clouds(canvas: Node2D) -> void:
	var size := drawn_for
	var tint := Color(1, 1, 1, 0.9) if theme != 3 else Color(0.75, 0.72, 0.95, 0.7)
	for i in 9:
		var at := Vector2(size.y * (0.25 + 0.62 * i), size.y * (0.24 + 0.09 * float((i * 2) % 3)))
		Art.stamp_mid(canvas, "cloud", at, size.y * (0.075 + 0.02 * float(i % 3)), i % 2 == 1, tint)


func _draw_far(canvas: Node2D) -> void:
	var size := drawn_for
	var span := Vector2(-10.0, size.x + length * size.y / VIEW_H * 0.25)
	Art.hills(canvas, span, size.y * 0.5, size.y * 0.13, size.y, pal_hill.lerp(pal_low, 0.55), 0.6)


func _draw_near(canvas: Node2D) -> void:
	var size := drawn_for
	var span := Vector2(-10.0, size.x + length * size.y / VIEW_H * 0.5)
	var crest := size.y * 0.61
	Art.hills(canvas, span, crest, size.y * 0.09, size.y, pal_hill, 2.1)
	var tint := Color.WHITE.lerp(pal_hill, 0.45)
	var at := size.y * 0.1
	var i := 0
	while at < span.y:
		var foot := Vector2(at, Art.hill_y(at, crest, size.y * 0.09, 2.1) + size.y * 0.012)
		Art.stamp(canvas, "tree" if i % 3 != 1 else "bush", foot, size.y * (0.17 if i % 3 != 1 else 0.06), false, tint)
		at += size.y * (0.19 + 0.13 * float((i * 5) % 4))
		i += 1


func _draw_world(canvas: Node2D) -> void:
	for part in parts:
		if bool(part["behind"]):
			_draw_part(canvas, part)
	var from := -60.0
	for pit in pits:
		_draw_ground(canvas, from, pit.x)
		from = pit.y
	_draw_ground(canvas, from, length + 400.0)
	for pit in pits:
		_draw_pit(canvas, pit)
	for ledge in ledges:
		_draw_ledge(canvas, ledge)
	for part in parts:
		if not bool(part["behind"]):
			_draw_part(canvas, part)


func _draw_part(canvas: Node2D, part: Dictionary) -> void:
	var foot: Vector2 = part["foot"]
	Art.stamp(canvas, str(part["key"]), foot, float(part["height"]))


func _draw_ground(canvas: Node2D, left: float, right: float) -> void:
	var wide := right - left
	Art.panel(canvas, Rect2(left, GROUND_Y, wide, 330.0), pal_dirt, 14.0)
	Art.panel(canvas, Rect2(left + 6.0, GROUND_Y + 54.0, wide - 12.0, 300.0), pal_dirt.darkened(0.13), 14.0)
	Art.panel(canvas, Rect2(left, GROUND_Y - 4.0, wide, 26.0), pal_grass, 12.0)
	Art.panel(canvas, Rect2(left + 4.0, GROUND_Y - 4.0, wide - 8.0, 9.0), pal_grass.lightened(0.28), 5.0)
	var px := left + 24.0
	while px < right - 20.0:
		canvas.draw_circle(Vector2(px, GROUND_Y + 20.0), 9.0, pal_grass)
		px += 30.0
	px = left + 40.0
	while px < right - 30.0:
		var drop := 80.0 + 34.0 * sin(px * 1.7)
		Art.panel(canvas, Rect2(px, GROUND_Y + drop, 26.0, 13.0), pal_dirt.lightened(0.14), 6.0)
		px += 86.0


## A pit is water, with the same reading in every theme: do not walk here.
func _draw_pit(canvas: Node2D, pit: Vector2) -> void:
	var wide := pit.y - pit.x
	canvas.draw_rect(Rect2(pit.x, GROUND_Y + 46.0, wide, 300.0), Color("1E88C9"))
	canvas.draw_rect(Rect2(pit.x, GROUND_Y + 46.0, wide, 10.0), Color("8FDBFF"))
	canvas.draw_rect(Rect2(pit.x, GROUND_Y + 76.0, wide, 300.0), Color("1769AA"))


func _draw_ledge(canvas: Node2D, ledge: Rect2) -> void:
	Art.panel(canvas, Rect2(ledge.position + Vector2(0, 6), ledge.size), pal_dirt.darkened(0.2), 12.0)
	Art.panel(canvas, ledge, pal_dirt, 12.0)
	Art.panel(canvas, Rect2(ledge.position - Vector2(3, 3), Vector2(ledge.size.x + 6.0, 15.0)), pal_grass, 7.0)
	Art.panel(canvas, Rect2(ledge.position + Vector2(3, -3), Vector2(ledge.size.x - 6.0, 6.0)), pal_grass.lightened(0.28), 3.0)


func _draw_actors(canvas: Node2D) -> void:
	var lively := not Host.calm()
	for i in coin_spots.size():
		if taken[i]:
			continue
		var turn := int(elapsed * 7.0 + float(i)) % 4 if lively else 0
		var frame: String = ["coin_0", "coin_1", "coin_2", "coin_1"][turn]
		var bob := sin(elapsed * 3.0 + float(i)) * 3.0 if lively else 0.0
		Art.stamp_mid(canvas, frame, coin_spots[i] + Vector2(0, bob), 36.0, turn == 3)
	for i in power_spots.size():
		if not power_taken[i]:
			var swell := 1.0 + (0.07 * sin(elapsed * 4.0) if lively else 0.0)
			Art.stamp(canvas, "apple" if power_grow[i] else "star", power_spots[i] + Vector2(0, 36), 48.0 * swell)
	for i in enemies.size():
		_draw_enemy(canvas, i)
	_draw_hero(canvas)
	if not finished:
		_draw_pointer(canvas)


func _draw_enemy(canvas: Node2D, i: int) -> void:
	var kind := "bug" if i % 2 == 0 else "snail"
	var ex := _enemy_x(enemies[i])
	var span := enemies[i].y - enemies[i].x
	var back := fposmod(elapsed * enemies[i].z, span * 2.0) > span
	Art.shadow(canvas, Vector2(ex, GROUND_Y), 52.0)
	if stomped[i]:
		Art.stamp(canvas, "%s_2" % kind, Vector2(ex, GROUND_Y + 2.0), 40.0)
		var font := ThemeDB.fallback_font
		var lift := fposmod(elapsed * 0.5, 1.0)
		canvas.draw_string(font, Vector2(ex + 22.0, GROUND_Y - 40.0 - lift * 16.0), "z", HORIZONTAL_ALIGNMENT_LEFT, -1, 20, Color(1, 1, 1, 1.0 - lift))
		return
	var frame := int(elapsed * 5.0) % 2
	Art.stamp(canvas, "%s_%d" % [kind, frame], Vector2(ex, GROUND_Y + 2.0), 46.0, back)


func _draw_hero(canvas: Node2D) -> void:
	var tall := HERO_H * (1.25 if form >= 1 else 1.0) * (1.0 - 0.1 * squash)
	if on_ground:
		Art.shadow(canvas, Vector2(x, y), 52.0)
	var tint := Art.safe_tint(safe_time)
	if form == 2:
		tint = Color.from_hsv(fposmod(elapsed * 0.6, 1.0), 0.3, 1.0)
		canvas.draw_circle(Vector2(x, y - tall * 0.45), tall * 0.62, Color(1.0, 0.95, 0.5, 0.3))
	Art.stamp(canvas, Art.walk_frame(absf(move_x) > 0.05, not on_ground, walk_clock), Vector2(x, y + 3.0), tall, facing_left, tint)


## Arrow at the hero's side when the nearest coin is out of the picture.
func _draw_pointer(canvas: Node2D) -> void:
	var best := INF
	for i in coin_spots.size():
		if not taken[i] and absf(coin_spots[i].x - x) < absf(best):
			best = coin_spots[i].x - x
	if best == INF or absf(best) < 300.0:
		return
	var way := signf(best)
	var nudge := 0.0 if Host.calm() else 5.0 * sin(elapsed * 6.0)
	var at := Vector2(x + way * (66.0 + nudge), y - 130.0)
	Art.panel(canvas, Rect2(at - Vector2(34, 22), Vector2(68, 44)), Color(1, 1, 1, 0.92), 20.0)
	Art.stamp_mid(canvas, "coin_0", at - Vector2(way * 12.0, 0), 28.0)
	canvas.draw_colored_polygon(
		PackedVector2Array([at + Vector2(way * 26.0, 0), at + Vector2(way * 10.0, -11), at + Vector2(way * 10.0, 11)]),
		Color("FB8C00")
	)
