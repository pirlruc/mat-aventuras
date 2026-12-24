extends Control

## Picture HUD shared by the prizes: hearts, counters, one message line, the
## touch pads and the closing scene. Host owns the state of the pads.
const INK := Color(0.05, 0.12, 0.28, 0.62)
const HINT_SECONDS := 7.0

var host: Node
var lives := 0
var lives_max := 0
var beat := 0.0
var icons: Array[String] = []
var counts: Array[Vector2i] = []
var bumps: Array[float] = []
var toast: Label
var toast_left := 0.0
var ending := 0
var end_clock := 0.0
var laid_out := Vector2.ZERO


func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR_WITH_MIPMAPS
	add_to_group("art_layers")
	toast = Label.new()
	toast.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	toast.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	toast.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(toast)


func set_lives(now: int, most: int) -> void:
	if now == lives and most == lives_max:
		return
	if now < lives:
		beat = 1.0
	lives = now
	lives_max = most
	queue_redraw()


func set_count(slot: int, icon: String, now: int, total: int) -> void:
	while icons.size() <= slot:
		icons.append("")
		counts.append(Vector2i(-1, 0))
		bumps.append(0.0)
	var next := Vector2i(now, total)
	if counts[slot] == next and icons[slot] == icon:
		return
	if counts[slot].x >= 0:
		bumps[slot] = 1.0
	icons[slot] = icon
	counts[slot] = next
	queue_redraw()


func say(line: String, seconds: float) -> void:
	if ending != 0 or (toast.text == line and toast_left > 0.4):
		toast_left = maxf(toast_left, seconds)
		return
	toast.text = line
	toast_left = seconds
	_fit_toast()
	queue_redraw()


func close(ok: bool) -> void:
	ending = 1 if ok else -1
	end_clock = 0.0
	toast_left = 9.0
	_fit_toast()
	queue_redraw()


func _process(delta: float) -> void:
	var size_now: Vector2 = host.view_size(self)
	if size_now != laid_out:
		laid_out = size_now
		size = size_now
		host.lay_pads()
		_fit_toast()
		queue_redraw()
	if ending != 0:
		end_clock += delta
		queue_redraw()
	if beat > 0.0:
		beat = maxf(beat - delta * 1.6, 0.0)
		queue_redraw()
	for i in bumps.size():
		if bumps[i] > 0.0:
			bumps[i] = maxf(bumps[i] - delta * 3.0, 0.0)
			queue_redraw()
	if toast_left > 0.0 and not host.intro_hold():
		toast_left -= delta
		if toast_left <= 0.0:
			toast.text = ""
		if toast_left < 0.4:
			queue_redraw()
	toast.modulate.a = clampf(toast_left / 0.4, 0.0, 1.0)


func _fit_toast() -> void:
	var u := minf(laid_out.x, laid_out.y)
	if u <= 0.0 or toast.text == "":
		return
	host.skin_hud(toast, self)
	var px := maxi(24, int(u * (0.062 if ending != 0 else 0.044)))
	var font := toast.get_theme_font("font")
	var strip: Vector2 = host.strip_between()
	var low := strip.y > strip.x and ending == 0
	var room := (strip.y - strip.x - u * 0.12) if low else laid_out.x * 0.86
	while px > 16 and _toast_size(font, px).x > room:
		px -= 2
	toast.add_theme_font_size_override("font_size", px)
	var box := _toast_size(font, px) + Vector2(u * 0.07, u * 0.03)
	toast.size = box
	var top: float = laid_out.y * 0.62 if ending != 0 else host.safe_pad().y + u * 0.135
	var middle := laid_out.x * 0.5
	if low:
		top = laid_out.y - box.y - u * 0.06
		middle = (strip.x + strip.y) * 0.5
	elif host.message_at > 0.0 and ending == 0:
		top = laid_out.y * host.message_at
	toast.position = Vector2(middle - box.x * 0.5, top)


func _toast_size(font: Font, px: int) -> Vector2:
	return font.get_multiline_string_size(toast.text, HORIZONTAL_ALIGNMENT_CENTER, -1, px)


func _draw() -> void:
	var u := minf(laid_out.x, laid_out.y)
	if u <= 0.0:
		return
	_draw_status(u)
	for pad: RefCounted in host.pads:
		_draw_pad(pad, u)
	if ending != 0:
		_draw_ending(u)
	if toast.text != "" and toast_left > 0.0:
		var fade := clampf(toast_left / 0.4, 0.0, 1.0)
		Art.panel(self, Rect2(toast.position, toast.size), Color(INK, 0.78 * fade), toast.size.y * 0.36)


func _draw_status(u: float) -> void:
	var pad: Vector2 = host.safe_pad() + Vector2(u, u) * 0.022
	var tall := u * 0.092
	var x := pad.x
	if lives_max > 0:
		var step := tall * 0.84
		Art.panel(self, Rect2(x, pad.y, step * lives_max + tall * 0.24, tall), INK, tall * 0.4)
		for i in lives_max:
			var on := i < lives
			var middle := Vector2(x + tall * 0.12 + step * (float(i) + 0.5), pad.y + tall * 0.52)
			var grow := 1.0 + (0.35 * sin(beat * PI) if i == lives else 0.0)
			Art.stamp_mid(self, "heart", middle, tall * 0.62 * grow, false, Color.WHITE if on else Color(0.16, 0.2, 0.34, 0.75))
		x += step * lives_max + tall * 0.24 + u * 0.018
	for i in icons.size():
		x += _draw_counter(i, Vector2(x, pad.y), tall) + u * 0.018


## Draws one counter and returns its width. Small children see one picture per
## item, older ones see figures.
func _draw_counter(slot: int, at: Vector2, tall: float) -> float:
	var icon := icons[slot]
	if icon == "":
		return 0.0
	var now := counts[slot].x
	var total := counts[slot].y
	var grow := 1.0 + 0.3 * sin(bumps[slot] * PI)
	var tight := tall * 0.6
	if host.young() and total <= 9:
		var wide := tight * total + tall * 0.3
		Art.panel(self, Rect2(at, Vector2(wide, tall)), INK, tall * 0.4)
		for i in total:
			var middle := at + Vector2(tall * 0.15 + tight * (float(i) + 0.5), tall * 0.5)
			var on := i < now
			var swell := grow if i == now - 1 else 1.0
			Art.stamp_mid(self, icon, middle, tall * 0.54 * swell, false, Color.WHITE if on else Color(0.16, 0.2, 0.34, 0.75))
		return wide
	var font := ThemeDB.fallback_font
	var px := maxi(int(tall * 0.52), 10)
	var line := "" if host.young() else "%d/%d" % [now, total]
	var text_wide := font.get_string_size(line, HORIZONTAL_ALIGNMENT_LEFT, -1, px).x
	var icon_tall := tall * 0.68 / maxf(Art.width_of(icon, 0.72), 1.0)
	var icon_wide := Art.width_of(icon, icon_tall)
	var bar := tall * 2.6 if total > 9 else 0.0
	var width := icon_wide + text_wide + bar + tall * (0.75 if bar > 0.0 else 0.5)
	Art.panel(self, Rect2(at, Vector2(width, tall)), INK, tall * 0.4)
	Art.stamp_mid(self, icon, at + Vector2(tall * 0.2 + icon_wide * 0.5, tall * 0.5), icon_tall * grow)
	var x := at.x + tall * 0.34 + icon_wide
	if line != "":
		draw_string(font, Vector2(x, at.y + tall * 0.69), line, HORIZONTAL_ALIGNMENT_LEFT, -1, px, Color.WHITE)
		x += text_wide + tall * 0.2
	if bar > 0.0:
		var slot_box := Rect2(x, at.y + tall * 0.34, bar, tall * 0.32)
		Art.panel(self, slot_box, Color(1, 1, 1, 0.25), tall * 0.16)
		var part := clampf(float(now) / float(maxi(total, 1)), 0.0, 1.0)
		if part > 0.0:
			slot_box.size.x = maxf(bar * part, tall * 0.32)
			Art.panel(self, slot_box, Color("FFCA28"), tall * 0.16)
	return width


func _draw_pad(pad: RefCounted, u: float) -> void:
	var held: bool = pad.held()
	var face: Rect2 = pad.face
	var fill: Color = pad.fill
	var lip := face.size.y * 0.09
	var radius := minf(face.size.x, face.size.y) * 0.3
	Art.panel(self, Rect2(face.position + Vector2(0, lip), face.size), fill.darkened(0.45), radius)
	if held:
		face.position.y += lip
	Art.panel(self, face, fill.lightened(0.35) if held else fill, radius)
	Art.panel(self, Rect2(face.position + face.size * Vector2(0.1, 0.06), face.size * Vector2(0.8, 0.12)), Color(1, 1, 1, 0.28), radius * 0.3)
	var label: String = pad.label
	var kind: String = pad.kind
	var middle := face.get_center()
	var mark := minf(face.size.x, face.size.y) * 0.3
	if label != "":
		var font := ThemeDB.fallback_font
		var px := maxi(int(minf(face.size.y * (0.2 if kind != "exit" else 0.34), u * 0.045)), 14)
		var wide := font.get_string_size(label, HORIZONTAL_ALIGNMENT_LEFT, -1, px).x
		var room := face.size.x * (0.9 if kind != "exit" else 0.62)
		if wide > room:
			px = maxi(int(float(px) * room / wide), 11)
			wide = font.get_string_size(label, HORIZONTAL_ALIGNMENT_LEFT, -1, px).x
		if kind == "exit":
			mark = face.size.y * 0.17
			var all := mark * 2.0 + face.size.y * 0.16 + wide
			middle.x = face.get_center().x - all * 0.5 + mark
			draw_string(font, Vector2(middle.x + mark + face.size.y * 0.16, middle.y + px * 0.36), label, HORIZONTAL_ALIGNMENT_LEFT, -1, px, Color.WHITE)
		else:
			draw_string(font, Vector2(middle.x - wide * 0.5, face.end.y - face.size.y * 0.13), label, HORIZONTAL_ALIGNMENT_LEFT, -1, px, Color.WHITE)
			middle.y -= face.size.y * 0.1
			mark *= 0.86
	_draw_mark(kind, middle, mark)


func _draw_mark(kind: String, at: Vector2, r: float) -> void:
	var shape: Array[Vector2] = []
	match kind:
		"left":
			shape = [Vector2(-1, 0), Vector2(0.05, -0.95), Vector2(0.05, -0.38), Vector2(0.95, -0.38), Vector2(0.95, 0.38), Vector2(0.05, 0.38), Vector2(0.05, 0.95)]
		"right":
			shape = [Vector2(1, 0), Vector2(-0.05, 0.95), Vector2(-0.05, 0.38), Vector2(-0.95, 0.38), Vector2(-0.95, -0.38), Vector2(-0.05, -0.38), Vector2(-0.05, -0.95)]
		"jump":
			shape = [Vector2(0, -1), Vector2(0.95, 0.05), Vector2(0.38, 0.05), Vector2(0.38, 0.9), Vector2(-0.38, 0.9), Vector2(-0.38, 0.05), Vector2(-0.95, 0.05)]
		"boost":
			shape = [Vector2(0.25, -1), Vector2(-0.7, 0.18), Vector2(-0.08, 0.18), Vector2(-0.25, 1), Vector2(0.7, -0.2), Vector2(0.08, -0.2)]
		"exit":
			draw_line(at + Vector2(-r, -r) * 0.8, at + Vector2(r, r) * 0.8, Color.WHITE, r * 0.5, true)
			draw_line(at + Vector2(-r, r) * 0.8, at + Vector2(r, -r) * 0.8, Color.WHITE, r * 0.5, true)
			return
	var points := PackedVector2Array()
	for corner in shape:
		points.append(at + corner * r)
	draw_colored_polygon(points, Color.WHITE)


func _draw_ending(u: float) -> void:
	var fade := clampf(end_clock * 3.0, 0.0, 1.0)
	draw_rect(Rect2(Vector2.ZERO, laid_out), Color(0.05, 0.1, 0.25, 0.42 * fade))
	var middle := Vector2(laid_out.x * 0.5, laid_out.y * 0.58)
	var grow := fade
	if not host.calm():
		grow = fade * (1.0 + 0.18 * sin(minf(end_clock * 5.0, PI)))
	if ending < 0:
		Art.stamp(self, Art.hero("hero_6"), middle, u * 0.34 * grow)
		return
	var turn := 0.0 if host.calm() else end_clock * 0.5
	for i in 12:
		var a := turn + TAU * float(i) / 12.0
		var reach := laid_out.length()
		draw_colored_polygon(
			PackedVector2Array([
				middle - Vector2(0, u * 0.17),
				middle - Vector2(0, u * 0.17) + Vector2(cos(a), sin(a)) * reach,
				middle - Vector2(0, u * 0.17) + Vector2(cos(a + 0.24), sin(a + 0.24)) * reach,
			]),
			Color(1.0, 0.93, 0.5, 0.16 * fade)
		)
	for i in 7:
		var a := PI + PI * float(i) / 6.0
		var hop := 0.0 if host.calm() else sin(end_clock * 7.0 + float(i)) * u * 0.012
		var at := middle + Vector2(cos(a) * u * 0.42, sin(a) * u * 0.36 - u * 0.04 + hop)
		var pop := clampf(end_clock * 4.0 - float(i) * 0.3, 0.0, 1.0)
		if pop > 0.0:
			Art.stamp_mid(self, "star", at, u * 0.1 * pop)
	var jump := 0.0 if host.calm() else absf(sin(end_clock * 6.0)) * u * 0.05
	Art.stamp(self, Art.hero("hero_7"), middle - Vector2(0, jump), u * 0.36 * grow)
