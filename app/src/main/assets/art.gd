extends Node

## Sprites, sounds and drawing helpers shared by the prize scenes.
##
## The project ships as raw files and the import cache is not packaged, so an
## imported texture cannot load on a device. Sheets are read as bytes and decoded
## here, one per frame, after the scene is already on screen. A missing sheet
## leaves a drawn shape, never an empty prize.
const CODES: Array[String] = ["speedy_hedgehog", "hero_pup", "pink_piglet", "brave_plumber", "mischievous_alien"]
const VOICES := 5
const QUIET_DB := -9.0

var _atlas: Dictionary = {}
var _sheets: Dictionary = {}
var _sounds: Dictionary = {}
var _queue: Array[String] = []
var _panels: Dictionary = {}
var _voices: Array[AudioStreamPlayer] = []
var _next_voice := 0
var _hero := ""


## Draws through [painter]. Each game splits its picture into still and moving layers
## so a frame only rebuilds what moved.
class Layer:
	extends Node2D

	var painter: Callable

	func _init(paint: Callable, depth: int) -> void:
		painter = paint
		z_index = depth
		texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR_WITH_MIPMAPS

	func _draw() -> void:
		painter.call(self)


## Short-lived stars and "+1" labels. The pool is small and fixed.
class Sparks:
	extends Node2D

	const LIMIT := 48
	const SHAPE: Array[Vector2] = [
		Vector2(0, -1), Vector2(0.28, -0.28), Vector2(1, 0), Vector2(0.28, 0.28),
		Vector2(0, 1), Vector2(-0.28, 0.28), Vector2(-1, 0), Vector2(-0.28, -0.28),
	]
	var spots: Array[Vector2] = []
	var speeds: Array[Vector2] = []
	var ages: Array[float] = []
	var sizes: Array[float] = []
	var tints: Array[Color] = []
	var words: Array[String] = []

	func pop(at: Vector2, tint: Color, count: int, size: float, word: String = "") -> void:
		if word != "":
			_push(at, Vector2(0, -size * 5.0), size * 2.4, Color.WHITE, word)
		if Host.calm():
			count = mini(count, 3)
		for i in count:
			var angle := TAU * (float(i) + randf() * 0.6) / float(maxi(count, 1))
			var speed := size * randf_range(7.0, 14.0)
			_push(at, Vector2(cos(angle), sin(angle)) * speed, size * randf_range(0.7, 1.3), tint, "")

	func _push(at: Vector2, speed: Vector2, size: float, tint: Color, word: String) -> void:
		if spots.size() >= LIMIT:
			_drop(0)
		spots.append(at)
		speeds.append(speed)
		ages.append(0.0)
		sizes.append(size)
		tints.append(tint)
		words.append(word)
		set_process(true)

	func _drop(i: int) -> void:
		spots.remove_at(i)
		speeds.remove_at(i)
		ages.remove_at(i)
		sizes.remove_at(i)
		tints.remove_at(i)
		words.remove_at(i)

	func _process(delta: float) -> void:
		for i in range(spots.size() - 1, -1, -1):
			ages[i] += delta * 1.6
			if ages[i] >= 1.0:
				_drop(i)
				continue
			spots[i] += speeds[i] * delta
			speeds[i] *= maxf(1.0 - 3.0 * delta, 0.0)
		if spots.is_empty():
			set_process(false)
		queue_redraw()

	func _draw() -> void:
		for i in spots.size():
			var fade := 1.0 - ages[i]
			var tint := Color(tints[i], fade)
			if words[i] != "":
				var px := maxi(int(sizes[i]), 8)
				var font := ThemeDB.fallback_font
				var at := spots[i] - Vector2(font.get_string_size(words[i], HORIZONTAL_ALIGNMENT_LEFT, -1, px).x * 0.5, 0)
				draw_string_outline(font, at, words[i], HORIZONTAL_ALIGNMENT_LEFT, -1, px, maxi(px / 4, 4), Color(0.1, 0.15, 0.3, fade))
				draw_string(font, at, words[i], HORIZONTAL_ALIGNMENT_LEFT, -1, px, tint)
				continue
			var points := PackedVector2Array()
			for corner in SHAPE:
				points.append(spots[i] + corner * sizes[i] * (0.4 + fade * 0.8))
			draw_colored_polygon(points, tint)


func _ready() -> void:
	var text := FileAccess.get_file_as_string("res://art/atlas.json")
	var parsed: Variant = JSON.parse_string(text) if text != "" else null
	if typeof(parsed) == TYPE_DICTIONARY:
		_atlas = parsed
	set_process(false)


## Asks for sheets and sounds. They arrive one per frame.
func want(sheets: Array[String], sounds: Array[String]) -> void:
	for sheet in sheets:
		if not _sheets.has(sheet):
			_queue.append("res://art/%s.png" % sheet)
	for sound in sounds:
		if not _sounds.has(sound):
			_queue.append("res://sound/%s.ogg" % sound)
	set_process(not _queue.is_empty())


func _process(_delta: float) -> void:
	if _queue.is_empty():
		set_process(false)
		# The game waits behind its card now, so nothing else would redraw the stand-ins.
		get_tree().call_group("art_layers", "queue_redraw")
		return
	var path: String = _queue.pop_front()
	var file_key := path.get_file().get_basename()
	var bytes := PackedByteArray()
	if FileAccess.file_exists(path):
		bytes = FileAccess.get_file_as_bytes(path)
	if path.ends_with(".png"):
		_sheets[file_key] = _decode(bytes)
	else:
		_sounds[file_key] = AudioStreamOggVorbis.load_from_buffer(bytes) if not bytes.is_empty() else null


func _decode(bytes: PackedByteArray) -> Texture2D:
	if bytes.is_empty():
		return null
	var image := Image.new()
	if image.load_png_from_buffer(bytes) != OK:
		return null
	image.generate_mipmaps()
	return ImageTexture.create_from_image(image)


## Sheet name of the child's mascot. An unknown code uses the first one, as the host does.
func hero_sheet() -> String:
	if _hero == "":
		var code := Host.mascot_code()
		if code == "":
			return CODES[0]
		_hero = code if CODES.has(code) else CODES[0]
	return _hero


func hero(frame: String) -> String:
	return "%s/%s" % [hero_sheet(), frame]


## Tint of a mascot that was just bumped: a soft pulse, or a steady fade with less movement.
func safe_tint(left: float) -> Color:
	if left <= 0.0:
		return Color.WHITE
	if Host.calm():
		return Color(1, 1, 1, 0.6)
	return Color(1, 1, 1, 0.65 + 0.3 * sin(left * 18.0))


## Four-step walk cycle, or the standing frame.
func walk_frame(moving: bool, airborne: bool, clock: float) -> String:
	if airborne:
		return hero("hero_5")
	if not moving:
		return hero("hero_1")
	return hero("hero_%d" % (1 + int(clock * 10.0) % 4))


## A layer is drawn again when its sheets arrive.
func layer(parent: Node, painter: Callable, depth: int) -> Node2D:
	var made := Layer.new(painter, depth)
	made.add_to_group("art_layers")
	parent.add_child(made)
	return made


func sparks(parent: Node, depth: int) -> Sparks:
	var made := Sparks.new()
	made.z_index = depth
	parent.add_child(made)
	return made


## Width that [key] takes at [height].
func width_of(key: String, height: float) -> float:
	var cell: Array = _atlas.get(key, [])
	if cell.size() < 5:
		return height
	return height * float(cell[3]) / maxf(float(cell[4]), 1.0)


## Draws [key] standing on [foot].
func stamp(
	canvas: CanvasItem, key: String, foot: Vector2, height: float,
	flip: bool = false, tint: Color = Color.WHITE, angle: float = 0.0
) -> void:
	_place(canvas, key, foot, height, Vector2(0.5, 1.0), flip, tint, angle)


## Draws [key] centred on [middle].
func stamp_mid(
	canvas: CanvasItem, key: String, middle: Vector2, height: float,
	flip: bool = false, tint: Color = Color.WHITE, angle: float = 0.0
) -> void:
	_place(canvas, key, middle, height, Vector2(0.5, 0.5), flip, tint, angle)


func _place(
	canvas: CanvasItem, key: String, at: Vector2, height: float, pivot: Vector2,
	flip: bool, tint: Color, angle: float
) -> void:
	var size := Vector2(width_of(key, height), height)
	canvas.draw_set_transform(at, angle, Vector2(-1.0 if flip else 1.0, 1.0))
	var box := Rect2(-size * pivot, size)
	var cell: Array = _atlas.get(key, [])
	var texture: Texture2D = null
	if cell.size() >= 5:
		texture = _sheets.get(str(cell[0])) as Texture2D
	if texture != null:
		canvas.draw_texture_rect_region(
			texture, box, Rect2(float(cell[1]), float(cell[2]), float(cell[3]), float(cell[4])), tint
		)
	else:
		_stand_in(canvas, key.get_file(), box, tint)
	canvas.draw_set_transform(Vector2.ZERO)


## Shape for a sheet that is missing or still loading.
func _stand_in(canvas: CanvasItem, key: String, box: Rect2, tint: Color) -> void:
	var fill := Color("90A4AE")
	var living := false
	var kind := key.get_slice("_", 0)
	match kind:
		"hero", "pod", "ride":
			fill = Host.mascot_color()
			living = true
		"coin", "pearl", "star", "trophy", "tile":
			fill = Color("FFCA28")
		"heart", "apple", "arch", "gate", "flag":
			fill = Color("EC407A")
		"bug", "ufo", "rival":
			fill = Color("EF5350")
			living = true
		"snail":
			fill = Color("8E5BD0")
			living = true
		"hedge", "bush", "tree", "tuft", "flower":
			fill = Color("43A047")
		"cloud":
			fill = Color(1, 1, 1, 0.8)
		"ball":
			fill = Color("42A5F5")
	if kind == "arch" or kind == "gate":
		canvas.draw_rect(box, fill * tint, false, box.size.y * 0.12)
		return
	panel(canvas, box, fill * tint, minf(box.size.x, box.size.y) * 0.4)
	if not living:
		return
	var r := box.size.y * 0.07
	for side: float in [0.36, 0.64]:
		var at := box.position + box.size * Vector2(side, 0.38)
		canvas.draw_circle(at, r * 1.5, Color.WHITE)
		canvas.draw_circle(at, r * 0.8, Color("263238"))


func panel(canvas: CanvasItem, box: Rect2, fill: Color, radius: float) -> void:
	var key := "%s/%d" % [fill.to_html(), int(radius)]
	var style := _panels.get(key) as StyleBoxFlat
	if style == null:
		if _panels.size() > 96:
			_panels.clear()
		style = StyleBoxFlat.new()
		style.bg_color = fill
		style.set_corner_radius_all(int(radius))
		style.corner_detail = 10
		_panels[key] = style
	canvas.draw_style_box(style, box)


func shadow(canvas: CanvasItem, middle: Vector2, width: float) -> void:
	canvas.draw_set_transform(middle, 0.0, Vector2(1.0, 0.28))
	canvas.draw_circle(Vector2.ZERO, width * 0.5, Color(0.05, 0.1, 0.2, 0.22))
	canvas.draw_set_transform(Vector2.ZERO)


func gradient(canvas: CanvasItem, box: Rect2, top: Color, bottom: Color) -> void:
	canvas.draw_polygon(
		PackedVector2Array([
			box.position, Vector2(box.end.x, box.position.y), box.end, Vector2(box.position.x, box.end.y),
		]),
		PackedColorArray([top, top, bottom, bottom])
	)


## Rolling hills from [left] to [right], filled down to [floor_y].
func hills(canvas: CanvasItem, span: Vector2, crest: float, swell: float, floor_y: float, fill: Color, phase: float) -> void:
	var points := PackedVector2Array()
	var steps := maxi(int((span.y - span.x) / maxf(swell * 0.45, 8.0)), 8)
	for i in steps + 1:
		var x := lerpf(span.x, span.y, float(i) / float(steps))
		points.append(Vector2(x, hill_y(x, crest, swell, phase)))
	points.append(Vector2(span.y, floor_y))
	points.append(Vector2(span.x, floor_y))
	canvas.draw_colored_polygon(points, fill)


func hill_y(x: float, crest: float, swell: float, phase: float) -> float:
	var t := x / maxf(swell, 1.0)
	return crest - swell * (0.55 * sin(t * 0.42 + phase) + 0.3 * sin(t * 0.93 + phase * 2.3))


func play(sound: String, pitch: float = 1.0) -> void:
	var stream := _sounds.get(sound) as AudioStream
	if stream == null:
		return
	if _voices.size() < VOICES:
		var made := AudioStreamPlayer.new()
		made.volume_db = QUIET_DB
		add_child(made)
		_voices.append(made)
		_next_voice = _voices.size() - 1
	var voice := _voices[_next_voice]
	_next_voice = (_next_voice + 1) % maxi(_voices.size(), 1)
	voice.stream = stream
	voice.pitch_scale = pitch
	voice.play()
