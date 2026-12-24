package pt.mataventuras.app.prize

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import pt.mataventuras.domain.prize.FishMark
import pt.mataventuras.domain.prize.PrizeUiState

/** The clock of the scenery in seconds. It stands still in the calm game. */
internal val PrizeUiState.sceneSeconds: Float get() = if (calm) 0f else clockMs / 1_000f

/** How far to the side a thing shakes after a miss, from -1 to 1. The calm game does not shake. */
internal fun PrizeUiState.shake(item: Int): Float {
    val left = missOn(item)
    return if (calm) 0f else sin(left * 22f) * left
}

private const val TURN: Float = (2 * PI).toFloat()

/** A place on a circle. [turn] is a part of the whole circle, from the right and clockwise. */
internal fun around(
    centre: Offset,
    radius: Float,
    turn: Float,
): Offset = Offset(centre.x + cos(turn * TURN) * radius, centre.y + sin(turn * TURN) * radius)

/** Writes [text] in the middle of [centre]. [height] is in pixels, so a big system font does not break a game. */
internal fun DrawScope.write(
    brush: PrizeBrush,
    text: String,
    centre: Offset,
    height: Float,
    colour: Color = brush.colours.ink,
) {
    val style = TextStyle(color = colour, fontSize = height.toSp(), fontWeight = FontWeight.Black)
    val laid = brush.measurer.measure(text, style, softWrap = false, maxLines = 1)
    drawText(laid, topLeft = Offset(centre.x - laid.size.width / 2f, centre.y - laid.size.height / 2f))
}

/** Two eyes and a mouth. [happy] false makes a small round mouth. */
internal fun DrawScope.face(
    centre: Offset,
    width: Float,
    colour: Color,
    happy: Boolean = true,
) {
    val eye = width * 0.11f
    listOf(-1f, 1f).forEach { side ->
        val at = Offset(centre.x + side * width * 0.27f, centre.y - width * 0.08f)
        drawCircle(colour, eye, at)
        drawCircle(Color.White, eye * 0.38f, at + Offset(-eye * 0.3f, -eye * 0.35f))
    }
    if (happy) {
        drawArc(
            color = colour,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(centre.x - width * 0.17f, centre.y - width * 0.06f),
            size = Size(width * 0.34f, width * 0.3f),
            style = Stroke(width * 0.065f, cap = StrokeCap.Round),
        )
    } else {
        drawCircle(colour, width * 0.07f, Offset(centre.x, centre.y + width * 0.18f))
    }
}

/** A soft cloud, [width] wide. */
internal fun DrawScope.cloud(
    centre: Offset,
    width: Float,
    colour: Color,
) {
    val puff = width * 0.2f
    drawCircle(colour, puff, centre + Offset(-width * 0.24f, 0f))
    drawCircle(colour, puff * 1.35f, centre + Offset(-width * 0.02f, -puff * 0.5f))
    drawCircle(colour, puff * 1.05f, centre + Offset(width * 0.24f, -puff * 0.05f))
    drawRoundRect(
        color = colour,
        topLeft = centre + Offset(-width * 0.42f, 0f),
        size = Size(width * 0.86f, puff),
        cornerRadius = CornerRadius(puff / 2),
    )
}

/** Clouds that cross the field and come back on the other side. */
internal fun DrawScope.cloudRow(
    colour: Color,
    seconds: Float,
    top: Float,
) {
    repeat(3) { index ->
        val width = size.width * (0.24f + index * 0.05f)
        val way = (index * 0.41f + seconds * (0.012f + index * 0.004f)) % 1f
        val x = -width / 2 + way * (size.width + width)
        cloud(Offset(x, top + size.height * (0.03f + (index % 2) * 0.09f)), width, colour)
    }
}

/** Fills the field from [top] to [bottom]. */
internal fun DrawScope.sky(
    top: Color,
    bottom: Color,
) {
    drawRect(Brush.verticalGradient(listOf(top, bottom)))
}

/** Hills with their tops at [base]. [shift] moves the line of the hills. */
internal fun DrawScope.hills(
    colour: Color,
    base: Float,
    height: Float,
    shift: Float,
) {
    val path = Path()
    path.moveTo(0f, size.height)
    var x = 0f
    while (x <= size.width + 1f) {
        path.lineTo(x, base - sin(x / size.width * 2f * PI.toFloat() + shift) * height)
        x += size.width / 24f
    }
    path.lineTo(size.width, size.height)
    path.close()
    drawPath(path, colour)
}

/** Small stars that twinkle. */
internal fun DrawScope.twinkles(
    colour: Color,
    seconds: Float,
    bottom: Float,
) {
    repeat(22) { index ->
        val x = (index * 0.7549f + 0.05f) % 1f
        val y = (index * 0.5698f + 0.08f) % 1f
        val glow = 0.55f + 0.45f * sin(seconds * 1.6f + index)
        val at = Offset(x * size.width, y * bottom)
        drawPath(starPath(at, size.width * 0.008f * (1 + index % 3)), colour.copy(alpha = glow))
    }
}

/** A star with five round points. */
internal fun starPath(
    centre: Offset,
    radius: Float,
): Path {
    val path = Path()
    repeat(10) { index ->
        val at = around(centre, if (index % 2 == 0) radius else radius * 0.5f, index / 10f - 0.25f)
        if (index == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
    }
    path.close()
    return path
}

/** A shape filled with [colour] and drawn around with [line]. */
internal fun DrawScope.shape(
    path: Path,
    colour: Color,
    line: Color,
    width: Float,
) {
    drawPath(path, colour)
    drawPath(
        path,
        line,
        style = Stroke(width, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round),
    )
}

/** The outline of [mark]. */
internal fun markPath(
    mark: FishMark,
    centre: Offset,
    radius: Float,
): Path =
    when (mark) {
        FishMark.STAR -> starPath(centre, radius * 1.12f)
        FishMark.HEART -> heartPath(centre, radius)
        FishMark.MOON -> moonPath(centre, radius)
        FishMark.TRIANGLE -> trianglePath(centre, radius)
        FishMark.CIRCLE -> Path().apply { addOval(Rect(centre, radius * 0.9f)) }
        FishMark.SQUARE -> Path().apply { addRect(Rect(centre, radius * 0.8f)) }
    }

private fun trianglePath(
    centre: Offset,
    radius: Float,
): Path {
    val path = Path()
    path.moveTo(centre.x, centre.y - radius)
    path.lineTo(centre.x + radius, centre.y + radius * 0.75f)
    path.lineTo(centre.x - radius, centre.y + radius * 0.75f)
    path.close()
    return path
}

private fun heartPath(
    centre: Offset,
    radius: Float,
): Path {
    val path = Path()
    val (x, y) = centre
    path.moveTo(x, y + radius * 0.95f)
    path.cubicTo(x - radius * 1.6f, y - radius * 0.2f, x - radius * 0.7f, y - radius * 1.3f, x, y - radius * 0.4f)
    path.cubicTo(x + radius * 0.7f, y - radius * 1.3f, x + radius * 1.6f, y - radius * 0.2f, x, y + radius * 0.95f)
    path.close()
    return path
}

private fun moonPath(
    centre: Offset,
    radius: Float,
): Path {
    val whole = Path().apply { addOval(Rect(centre, radius)) }
    val bite = Path().apply { addOval(Rect(centre + Offset(radius * 0.5f, -radius * 0.2f), radius * 0.78f)) }
    return Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, whole, bite)
}

/** Confetti that flies out while [left] goes from 1 to 0. */
internal fun DrawScope.burst(
    colours: PrizePalette,
    centre: Offset,
    radius: Float,
    left: Float,
) {
    if (left <= 0f) return
    val way = 1f - left
    repeat(12) { index ->
        val reach = radius * (0.5f + way * (0.9f + (index % 3) * 0.25f))
        val at = around(centre, reach, index / 12f + (index % 2) * 0.02f)
        val colour = colours.bright(index).copy(alpha = left)
        if (index % 2 == 0) {
            drawPath(starPath(at, radius * 0.2f), colour)
        } else {
            drawCircle(colour, radius * 0.1f, at)
        }
    }
}

/** A white plate with a line around it, for a number or a sum. */
internal fun DrawScope.plate(
    colours: PrizePalette,
    centre: Offset,
    size: Size,
    edge: Color = colours.outline,
) {
    val corner = CornerRadius(size.minDimension * 0.32f)
    val at = Offset(centre.x - size.width / 2, centre.y - size.height / 2)
    drawRoundRect(colours.tag, at, size, corner)
    drawRoundRect(edge, at, size, corner, Stroke(size.minDimension * 0.07f))
}

/** Dots as on a die, up to 6. */
internal fun DrawScope.dots(
    count: Int,
    centre: Offset,
    gap: Float,
    colour: Color,
) {
    diePlaces(count).forEach { (x, y) ->
        drawCircle(colour, gap * 0.36f, centre + Offset(x * gap, y * gap))
    }
}

/** Where the dots of a die are, from -1 to 1. */
internal fun diePlaces(count: Int): List<Pair<Float, Float>> {
    val corners = listOf(-1f to -1f, 1f to 1f, 1f to -1f, -1f to 1f)
    val middle = listOf(0f to 0f)
    val sides = listOf(-1f to 0f, 1f to 0f)
    return when (count) {
        1 -> middle
        2 -> corners.take(2)
        3 -> middle + corners.take(2)
        4 -> corners
        5 -> middle + corners
        else -> corners + sides
    }
}

/** The square of side [side] in the middle of the field. */
internal fun DrawScope.middleSquare(side: Float): Rect =
    Rect(Offset((size.width - side) / 2, (size.height - side) / 2), Size(side, side))

/** A place in this rectangle. Both parts go from 0 to 1. */
internal fun Rect.at(
    x: Float,
    y: Float,
): Offset = Offset(left + width * x, top + height * y)

/** Runs [draw] in a box of [box] pixels around [centre]. */
internal fun DrawScope.inside(
    centre: Offset,
    box: Size,
    draw: DrawScope.() -> Unit,
) {
    val left = centre.x - box.width / 2
    val top = centre.y - box.height / 2
    drawContext.transform.translate(left, top)
    val whole = drawContext.size
    drawContext.size = box
    draw()
    drawContext.size = whole
    drawContext.transform.translate(-left, -top)
}
