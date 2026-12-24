package pt.mataventuras.app.ui.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import pt.mataventuras.domain.model.GeometricShape

/** Outline of [shape] centred in [size]. */
internal fun shapePath(
    shape: GeometricShape,
    size: Size,
): Path {
    val side = min(size.width, size.height)
    val centre = Offset(size.width / 2, size.height / 2)
    return when (shape) {
        GeometricShape.CIRCLE -> oval(centre, side, side)
        GeometricShape.OVAL -> oval(centre, side, side * OVAL)
        GeometricShape.SQUARE -> box(centre, side * SQUARE, side * SQUARE)
        GeometricShape.RECTANGLE -> box(centre, side, side * RECTANGLE)
        GeometricShape.HEART -> heart(centre, side)
        else -> polygon(corners(shape), centre, side / 2)
    }
}

/** Corners on a unit circle, from the top. A star goes in and out. */
private fun corners(shape: GeometricShape): List<Offset> {
    if (shape == GeometricShape.STAR) return ring(10) { if (it % 2 == 0) 1f else STAR }
    return ring(requireNotNull(shape.sides)) { 1f }
}

/** [count] points around the centre. [reach] is how far each one is. */
internal fun ring(
    count: Int,
    reach: (Int) -> Float,
): List<Offset> =
    List(count) { index ->
        val turn = 2 * PI * index / count
        Offset((sin(turn) * reach(index)).toFloat(), (-cos(turn) * reach(index)).toFloat())
    }

private fun polygon(
    corners: List<Offset>,
    centre: Offset,
    radius: Float,
): Path =
    Path().apply {
        corners.forEachIndexed { index, corner ->
            val at = centre + corner * radius
            if (index == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
        }
        close()
    }

private fun oval(
    centre: Offset,
    width: Float,
    height: Float,
): Path = Path().apply { addOval(around(centre, width, height)) }

private fun box(
    centre: Offset,
    width: Float,
    height: Float,
): Path = Path().apply { addRect(around(centre, width, height)) }

private fun around(
    centre: Offset,
    width: Float,
    height: Float,
): Rect = Rect(centre - Offset(width / 2, height / 2), Size(width, height))

private fun heart(
    centre: Offset,
    side: Float,
): Path =
    Path().apply {
        val x = centre.x
        val top = centre.y - side * 0.22f
        val bottom = centre.y + side * 0.46f
        moveTo(x, bottom)
        cubicTo(x - side * 0.75f, centre.y, x - side * 0.4f, centre.y - side * 0.65f, x, top)
        cubicTo(x + side * 0.4f, centre.y - side * 0.65f, x + side * 0.75f, centre.y, x, bottom)
        close()
    }

private const val OVAL = 0.62f
private const val SQUARE = 0.86f
private const val RECTANGLE = 0.58f
private const val STAR = 0.45f
