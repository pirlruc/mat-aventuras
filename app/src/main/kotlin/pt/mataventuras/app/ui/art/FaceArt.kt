package pt.mataventuras.app.ui.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import pt.mataventuras.domain.play.Face

/** Draws a shape. [ink] is the outline and the fill of a shadow. */
internal fun DrawScope.drawShapeFace(
    face: Face.Shape,
    ink: Color,
) {
    val margin = size.minDimension * (1f - EDGE * face.size) / 2
    rotate(face.turn.toFloat()) {
        inset(margin) {
            val path = shapePath(face.shape, size)
            val line = Stroke(size.minDimension * 0.045f, join = StrokeJoin.Round)
            drawPath(path, if (face.shadow) ink else PAINT_COLOURS.getValue(face.paint))
            drawPath(path, ink, style = line)
        }
    }
}

/** Draws [count] dots in even rows. */
internal fun DrawScope.drawDots(
    count: Int,
    ink: Color,
) {
    val columns = ceil(sqrt(count.toDouble())).toInt()
    val rows = (count + columns - 1) / columns
    val step = size.minDimension / columns
    val top = (size.height - rows * step) / 2
    repeat(count) { index ->
        val row = index / columns
        val inRow = if (row == rows - 1) count - row * columns else columns
        val left = (size.width - inRow * step) / 2
        val centre = Offset(left + (index % columns + 0.5f) * step, top + (row + 0.5f) * step)
        drawCircle(ink, step * 0.36f, centre)
    }
}

/** Draws a patch of [colour] with an outline. */
internal fun DrawScope.drawSwatch(
    colour: Color,
    ink: Color,
) {
    val side = size.minDimension * 0.8f
    val corner = Offset((size.width - side) / 2, (size.height - side) / 2)
    val round = CornerRadius(side * 0.3f)
    drawRoundRect(colour, corner, Size(side, side), round)
    drawRoundRect(ink, corner, Size(side, side), round, style = Stroke(side * 0.05f))
}

/** Draws a clock at [minutes] after twelve, with a mark for every hour. The numbers are drawn by the caller. */
internal fun DrawScope.drawClock(
    minutes: Int,
    paper: Color,
    ink: Color,
    accent: Color,
) {
    val radius = size.minDimension * 0.47f
    drawCircle(paper, radius)
    drawCircle(ink, radius, style = Stroke(radius * 0.08f))
    repeat(12) { hour ->
        val out = hand(hour / 12f, radius * 0.9f)
        val inside = hand(hour / 12f, radius * if (hour % 3 == 0) 0.78f else 0.84f)
        drawLine(ink, center + inside, center + out, radius * 0.045f, StrokeCap.Round)
    }
    drawLine(ink, center, center + hand(minutes / 720f, radius * 0.42f), radius * 0.13f, StrokeCap.Round)
    drawLine(accent, center, center + hand(minutes % 60 / 60f, radius * 0.7f), radius * 0.08f, StrokeCap.Round)
    drawCircle(ink, radius * 0.09f)
}

/** Tip of a hand [length] long after [turn] of a full turn. */
internal fun hand(
    turn: Float,
    length: Float,
): Offset = Offset((sin(2 * PI * turn) * length).toFloat(), (-cos(2 * PI * turn) * length).toFloat())

/** Draws a round cut in equal parts, some of them coloured. */
internal fun DrawScope.drawPie(
    face: Face.Pie,
    paper: Color,
    ink: Color,
    fill: Color,
) {
    val side = min(size.width, size.height) * 0.92f
    val corner = Offset((size.width - side) / 2, (size.height - side) / 2)
    val sweep = 360f / face.parts
    drawCircle(paper, side / 2)
    repeat(face.filled) { drawArc(fill, it * sweep - 90f, sweep, true, corner, Size(side, side)) }
    repeat(face.parts) {
        drawLine(ink, center, center + hand(it / face.parts.toFloat(), side / 2), side * 0.025f, StrokeCap.Round)
    }
    drawCircle(ink, side / 2, style = Stroke(side * 0.04f))
}

private const val EDGE = 0.88f
