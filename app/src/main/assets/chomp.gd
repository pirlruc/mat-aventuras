extends Node2D

## Garden maze. The mascot walks to the finger and picks up every dot. A star in a
## corner sends the two garden animals to sleep for a moment.
const ROWS := 7
const COLS_YOUNG := 9
const COLS_OLDER := 13
const STEP_YOUNG := 0.24
const STEP_OLDER := 0.18
const CHASE_YOUNG := 0.35
const CHASE_OLDER := 0.6
const POWER_TIME := 4.0
const SWIPE := 0.05
const WAYS: Array[Vector2i] = [Vector2i.RIGHT, Vector2i.DOWN, Vector2i.LEFT, Vector2i.UP]


## A garden animal. [at] is where it stands and [from] where it came from, so the
## picture can move smoothly between cells.
class Animal:
	var at := Vector2i.ZERO
	var from := Vector2i.ZERO
	var home := Vector2i.ZERO
	var clock := 0.0
	var resting := 0.0
	var kind := ""


var lives_max := 0
var grace_time := 0.0
var cols := COLS_OLDER
var hero_step := STEP_OLDER
var walls: Array[bool] = []
var dots: Array[bool] = []
var dots_total := 0
var dots_left := 0
var cell_now := Vector2i.ONE
var cell_from := Vector2i.ONE
var hero_clock := 0.0
var hero_moving := false
var animals: Array[Animal] = []
var power := 0.0
var lives := 0
var invuln := 0.0
var finished := false
var hud: Label
var way := Vector2i.ZERO
var goal := Vector2i(-1, -1)
var touch_from := Vector2.ZERO
var touch_time := 0.0
var rng := RandomNumberGenerator.new()

var elapsed := 0.0
var facing_left := false
var drawn_for := Vector2.ZERO
var garden: Node2D
var actors: Node2D
var sparks: Art.Sparks


func _ready() -> void:
	lives_max = Host.tune_i("chomp", "lives")
	grace_time = Host.tune("chomp", "grace")
	lives = lives_max
	invuln = grace_time
	Art.want([Art.hero_sheet(), "toys", "kit"], ["coin", "power", "oops", "bump"])
	cols = COLS_YOUNG if Host.young() else COLS_OLDER
	hero_step = STEP_YOUNG if Host.young() else STEP_OLDER
	rng.seed = Host.layout_seed()
	_roll_maze()
	RenderingServer.set_default_clear_color(Color("7CCB6B"))
	Host.fit_viewport(self)
	garden = Art.layer(self, _draw_garden, 0, true)
	actors = Art.layer(self, _draw_actors, 1)
	sparks = Art.sparks(self, 2)
	hud = Host.make_hud(self)
	_update_hud()
	Host.hint(_play_line())
	Host.mark_ready()


# --- maze ------------------------------------------------------------------


func _index(c: Vector2i) -> int:
	return c.y * cols + c.x


func _open(c: Vector2i) -> bool:
	if c.x < 0 or c.y < 0 or c.x >= cols or c.y >= ROWS:
		return false
	return not walls[_index(c)]


## Starts from a grid of single hedges and closes some gaps. A gap only closes when
## no dead end appears and every cell can still be reached.
func _roll_maze() -> void:
	walls.resize(cols * ROWS)
	var gaps: Array[Vector2i] = []
	for y in ROWS:
		for x in cols:
			var edge := x == 0 or y == 0 or x == cols - 1 or y == ROWS - 1
			walls[y * cols + x] = edge or (x % 2 == 0 and y % 2 == 0)
			if not edge and (x % 2 == 0) != (y % 2 == 0):
				gaps.append(Vector2i(x, y))
	var wanted := 3 if cols == COLS_YOUNG else 8
	while wanted > 0 and not gaps.is_empty():
		var pick := rng.randi_range(0, gaps.size() - 1)
		var gap := gaps[pick]
		gaps.remove_at(pick)
		walls[_index(gap)] = true
		if _maze_works():
			wanted -= 1
		else:
			walls[_index(gap)] = false
	dots.resize(walls.size())
	for i in walls.size():
		dots[i] = not walls[i]
		if dots[i]:
			dots_total += 1
	cell_now = Vector2i(cols / 2, ROWS - 2)
	if not _open(cell_now):
		cell_now.x += 1
	cell_from = cell_now
	dots[_index(cell_now)] = false
	dots_total -= 1
	dots_left = dots_total
	for i in 2:
		var animal := Animal.new()
		animal.kind = ["bug", "snail"][i]
		animal.home = Vector2i(1 if i == 0 else cols - 2, 1)
		animal.at = animal.home
		animal.from = animal.home
		animals.append(animal)


func _maze_works() -> bool:
	var cells := 0
	var start := Vector2i.ONE
	for y in ROWS:
		for x in cols:
			var c := Vector2i(x, y)
			if not _open(c):
				continue
			cells += 1
			var ways := 0
			for step in WAYS:
				if _open(c + step):
					ways += 1
			if ways < 2:
				return false
	return _distances(start).size() == cells


## Steps from [start] to every cell that can be reached.
func _distances(start: Vector2i) -> Dictionary[Vector2i, int]:
	var seen: Dictionary[Vector2i, int] = {start: 0}
	var line: Array[Vector2i] = [start]
	var head := 0
	while head < line.size():
		var c := line[head]
		head += 1
		for step in WAYS:
			var next := c + step
			if _open(next) and not seen.has(next):
				seen[next] = seen[c] + 1
				line.append(next)
	return seen


func _is_star(c: Vector2i) -> bool:
	return (c.x == 1 or c.x == cols - 2) and (c.y == 1 or c.y == ROWS - 2)


# --- controls --------------------------------------------------------------


## The mascot walks to the finger. A quick swipe sends it that way until a hedge.
func _input(event: InputEvent) -> void:
	if finished or Host.intro_hold():
		return
	var sample := Host.read_pointer(event)
	if sample.is_empty():
		return
	var pos: Vector2 = sample.pos
	if sample.down:
		touch_from = pos
		touch_time = elapsed
	if sample.up:
		var drag := pos - touch_from
		if elapsed - touch_time < 0.35 and drag.length() > SWIPE * drawn_for.y:
			goal = Vector2i(-1, -1)
			if absf(drag.x) > absf(drag.y):
				way = Vector2i(int(signf(drag.x)), 0)
			else:
				way = Vector2i(0, int(signf(drag.y)))
		return
	way = Vector2i.ZERO
	goal = _nearest_cell(pos)


func _nearest_cell(pos: Vector2) -> Vector2i:
	var spot := (pos - _origin()) / _cell()
	var best := cell_now
	var best_far := INF
	for y in ROWS:
		for x in cols:
			var c := Vector2i(x, y)
			var far := (Vector2(c) + Vector2(0.5, 0.5)).distance_squared_to(spot)
			if _open(c) and far < best_far:
				best_far = far
				best = c
	return best


## Next cell on the way to the finger, or straight on after a swipe.
func _next_cell() -> Vector2i:
	if goal.x >= 0 and goal != cell_now:
		var steps := _distances(goal)
		for step in WAYS:
			var next := cell_now + step
			if steps.has(next) and steps[next] < steps[cell_now]:
				return next
	if way != Vector2i.ZERO and _open(cell_now + way):
		return cell_now + way
	return cell_now


# --- play ------------------------------------------------------------------


func _process(delta: float) -> void:
	if Host.intro_hold():
		return
	var size := Host.fit_viewport(self)
	if size != drawn_for:
		drawn_for = size
		garden.queue_redraw()
	delta = minf(delta, 0.08)
	elapsed += delta
	if not finished:
		_play(delta)
	actors.queue_redraw()


func _play(delta: float) -> void:
	invuln = maxf(invuln - delta, 0.0)
	power = maxf(power - delta, 0.0)
	hero_clock += delta / hero_step
	if hero_clock >= 1.0 or not hero_moving:
		hero_clock = 0.0
		cell_from = cell_now
		var next := _next_cell()
		hero_moving = next != cell_now
		if hero_moving:
			if next.x != cell_now.x:
				facing_left = next.x < cell_now.x
			cell_now = next
	if hero_clock >= 0.5 or not hero_moving:
		_pick_up()
	for animal in animals:
		_step_animal(animal, delta)
	_meet()
	if dots_left == 0:
		finished = true
		hud.text = Host.hud_text("chomp_won", "You won!\nNone left")
		Host.finish(true)
	elif lives <= 0:
		finished = true
		hud.text = Host.hud_text("game_over", "Game over")
		Host.finish(false)


func _pick_up() -> void:
	var i := _index(cell_now)
	if not dots[i]:
		return
	dots[i] = false
	dots_left -= 1
	var at := _middle(Vector2(cell_now))
	if _is_star(cell_now):
		power = POWER_TIME
		Art.play("power")
		Host.say(Host.hud_text("powered", "Powered up!"))
		sparks.pop(at, Color("FFF59D"), 12, _cell() * 0.11)
	else:
		Art.play("coin", 0.9 + 0.5 * (1.0 - float(dots_left) / float(maxi(dots_total, 1))))
		sparks.pop(at, Color("FFECB3"), 4, _cell() * 0.07)
	_update_hud()


## Animals wander and only sometimes turn toward the child. They wait while the
## child is safe, and walk away while the star works.
func _step_animal(animal: Animal, delta: float) -> void:
	if animal.resting > 0.0:
		animal.resting = maxf(animal.resting - delta, 0.0)
		animal.from = animal.at
		return
	if invuln > 0.0 and animal.at == animal.from:
		return
	var pace := hero_step * (2.1 if Host.young() else 1.6)
	animal.clock += delta / pace
	if animal.clock < 1.0:
		return
	animal.clock = 0.0
	var came := animal.from
	animal.from = animal.at
	var ways: Array[Vector2i] = []
	for step in WAYS:
		var next := animal.at + step
		if _open(next) and next != came:
			ways.append(next)
	if ways.is_empty():
		ways.append(came)
	var pick := ways[rng.randi_range(0, ways.size() - 1)]
	if power > 0.0 or rng.randf() < (CHASE_YOUNG if Host.young() else CHASE_OLDER):
		for next in ways:
			var closer := next.distance_squared_to(cell_now) < pick.distance_squared_to(cell_now)
			if closer != (power > 0.0):
				pick = next
	animal.at = pick


func _meet() -> void:
	var me := _hero_spot()
	for animal in animals:
		if animal.resting > 0.0 or me.distance_to(_animal_spot(animal)) > 0.55:
			continue
		if power > 0.0:
			sparks.pop(_middle(_animal_spot(animal)), Color("B3E5FC"), 8, _cell() * 0.09)
			_send_home(animal, 3.0)
			Art.play("bump")
			continue
		if invuln > 0.0:
			continue
		lives -= 1
		invuln = grace_time
		sparks.pop(_middle(me), Color("FFAB91"), 8, _cell() * 0.09)
		Art.play("oops", 1.2)
		for other in animals:
			_send_home(other, 0.0)
		_update_hud()
		return


func _send_home(animal: Animal, rest: float) -> void:
	animal.at = animal.home
	animal.from = animal.home
	animal.clock = 0.0
	animal.resting = rest


func _update_hud() -> void:
	Host.show_lives(lives, lives_max)
	Host.show_count(0, "pearl", dots_total - dots_left, dots_total)


func _play_line() -> String:
	return Host.hud_text("chomp_play", "Swipe toward the dots\nLeft %d · %s%s") % [dots_left, Host.lives_text(lives, lives_max), ""]


# --- picture ---------------------------------------------------------------


func _hero_spot() -> Vector2:
	return Vector2(cell_from).lerp(Vector2(cell_now), clampf(hero_clock, 0.0, 1.0) if hero_moving else 1.0)


func _animal_spot(animal: Animal) -> Vector2:
	return Vector2(animal.from).lerp(Vector2(animal.at), clampf(animal.clock, 0.0, 1.0))


func _cell() -> float:
	return minf(drawn_for.y * 0.855 / float(ROWS), drawn_for.x * 0.97 / float(cols))


func _origin() -> Vector2:
	var cell := _cell()
	var top := drawn_for.y * 0.135
	return Vector2((drawn_for.x - cell * cols) * 0.5, top + (drawn_for.y - top - cell * ROWS) * 0.4)


func _middle(c: Vector2) -> Vector2:
	return _origin() + (c + Vector2(0.5, 0.5)) * _cell()


func _draw_garden(canvas: Node2D) -> void:
	var size := drawn_for
	var cell := _cell()
	Art.gradient(canvas, Rect2(Vector2.ZERO, size), Color("9ADB7E"), Color("6BBF62"))
	var bed := Rect2(_origin() + Vector2(cell, cell) * 0.5, Vector2(cols - 1, ROWS - 1) * cell)
	Art.panel(canvas, bed, Color("F1DDA6"), cell * 0.2)
	for y in ROWS:
		for x in cols:
			if not walls[y * cols + x] and (x + y) % 2 == 0:
				Art.panel(canvas, Rect2(_middle(Vector2(x, y)) - Vector2(cell, cell) * 0.5, Vector2(cell, cell)), Color("E9D093"), cell * 0.1)
	var spare := (size.x - cell * cols) * 0.5
	if spare > cell * 0.8:
		for i in 8:
			var side := spare * 0.5 if i % 2 == 0 else size.x - spare * 0.5
			var foot := Vector2(side + cell * 0.35 * sin(i * 2.4), size.y * (0.34 + 0.085 * i))
			Art.stamp(canvas, ["tree", "bush", "flower", "tree"][(i / 2 + i) % 4], foot, cell * [1.7, 0.6, 0.6, 1.4][(i / 2 + i) % 4])
	for y in ROWS:
		for x in cols:
			if walls[y * cols + x]:
				var at := _middle(Vector2(x, y))
				Art.shadow(canvas, at + Vector2(0, cell * 0.46), cell * 1.05)
				Art.stamp_mid(canvas, "hedge_%d" % (1 if (x * 7 + y * 3) % 5 == 0 else 0), at, cell * 1.1)


func _draw_actors(canvas: Node2D) -> void:
	if drawn_for == Vector2.ZERO:
		return
	var cell := _cell()
	var lively := not Host.calm()
	for i in dots.size():
		if not dots[i]:
			continue
		var c := Vector2i(i % cols, i / cols)
		if _is_star(c):
			var swell := 1.0 + (0.1 * sin(elapsed * 4.0) if lively else 0.0)
			Art.stamp_mid(canvas, "star", _middle(Vector2(c)), cell * 0.66 * swell)
		else:
			Art.stamp_mid(canvas, "pearl", _middle(Vector2(c)), cell * 0.3)
	if goal.x >= 0 and goal != cell_now and not finished:
		var pulse := cell * (0.42 + (0.05 * sin(elapsed * 8.0) if lively else 0.0))
		canvas.draw_arc(_middle(Vector2(goal)), pulse, 0.0, TAU, 28, Color(1, 1, 1, 0.9), cell * 0.07, true)
	for animal in animals:
		_draw_animal(canvas, animal, cell)
	_draw_hero(canvas, cell)


func _draw_animal(canvas: Node2D, animal: Animal, cell: float) -> void:
	var foot := _middle(_animal_spot(animal)) + Vector2(0, cell * 0.34)
	var asleep := power > 0.0 or animal.resting > 0.0
	var frame := 2 if asleep else int(elapsed * 5.0) % 2
	Art.shadow(canvas, foot, cell * 0.7)
	Art.stamp(canvas, "%s_%d" % [animal.kind, frame], foot, cell * 0.66, animal.at.x < animal.from.x, Color(0.75, 0.85, 1.0) if asleep else Color.WHITE)
	if asleep:
		var lift := fposmod(elapsed * 0.6, 1.0)
		canvas.draw_string(
			ThemeDB.fallback_font, foot + Vector2(cell * 0.25, -cell * (0.6 + 0.25 * lift)), "z",
			HORIZONTAL_ALIGNMENT_LEFT, -1, int(cell * 0.34), Color(0.1, 0.2, 0.45, 1.0 - lift)
		)


func _draw_hero(canvas: Node2D, cell: float) -> void:
	var foot := _middle(_hero_spot()) + Vector2(0, cell * 0.4)
	Art.shadow(canvas, foot, cell * 0.66)
	if power > 0.0:
		canvas.draw_circle(foot - Vector2(0, cell * 0.42), cell * 0.62, Color(1.0, 0.95, 0.4, 0.45 if power > 1.0 else 0.45 * power))
	var frame := Art.walk_frame(hero_moving, false, elapsed) if hero_moving else Art.hero("hero_6")
	Art.stamp(canvas, frame, foot, cell * 0.98, facing_left and hero_moving, Art.safe_tint(invuln if elapsed > grace_time else 0.0))
