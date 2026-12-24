package pt.mataventuras.app.prize

import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import pt.mataventuras.domain.prize.PaintPart
import pt.mataventuras.domain.prize.PaintPartName
import pt.mataventuras.domain.prize.PaintPicture
import pt.mataventuras.domain.prize.PrizeRect

/** Parts with straight sides, as corners of their box. */
private val CORNERS: Map<PaintPartName, List<Pair<Float, Float>>> =
    mapOf(
        PaintPartName.SAIL to listOf(0.92f to 0.02f, 0.92f to 1f, 0.02f to 1f),
        PaintPartName.HULL to listOf(0f to 0.12f, 1f to 0.12f, 0.8f to 1f, 0.2f to 1f),
        PaintPartName.CONE to listOf(0f to 0f, 1f to 0f, 0.5f to 1f),
        PaintPartName.ROOF to listOf(0.5f to 0f, 1f to 1f, 0f to 1f),
        PaintPartName.TAIL to listOf(1.12f to 0.5f, 0.1f to 0.08f, 0.38f to 0.5f, 0.1f to 0.92f),
        PaintPartName.WALL to listOf(0f to 0f, 2.03f to 0f, 2.03f to 1f, 0f to 1f),
    )

/** Round parts, as the change of each side of their box. */
private val ROUND: Map<PaintPartName, PrizeRect> =
    mapOf(
        PaintPartName.HEAD to PrizeRect(-0.75f, 0f, 0f, 0f),
        PaintPartName.SCOOP to PrizeRect(0f, 0f, 0f, 0.12f),
        PaintPartName.SUN to PrizeRect(0.06f, 0.06f, -0.06f, -0.06f),
        PaintPartName.CENTRE to PrizeRect(0.06f, 0.06f, -0.06f, -0.06f),
    )

/** The outline of [part] on a square of [size]. */
internal fun partPath(
    picture: PaintPicture,
    part: PaintPart,
    size: Size,
): Path {
    val touch = part.touch
    val box =
        Rect(touch.left * size.width, touch.top * size.height, touch.right * size.width, touch.bottom * size.height)
    val corners = CORNERS[part.name]
    val round = ROUND[part.name]
    return when {
        corners != null -> path(box, corners)
        round != null -> oval(grown(box, round))
        else -> ownShape(picture, part.name, box, size)
    }
}

/** The parts that need more than corners or an oval. */
private fun ownShape(
    picture: PaintPicture,
    name: PaintPartName,
    box: Rect,
    size: Size,
): Path =
    when {
        name == PaintPartName.DOOR -> arch(box.deflate(box.width * 0.14f))
        name == PaintPartName.TREE -> crown(box)
        name == PaintPartName.PETAL -> petal(box, size)
        name == PaintPartName.WING -> wing(box, size)
        name == PaintPartName.FIN -> fin(box)
        picture == PaintPicture.FISH -> oval(grown(box, PrizeRect(-0.18f, -0.03f, 0.42f, 0f)))
        else -> oval(grown(box, PrizeRect(0.18f, 0f, -0.18f, 0f)))
    }

private fun grown(
    box: Rect,
    by: PrizeRect,
): Rect =
    Rect(
        box.left + by.left * box.width,
        box.top + by.top * box.height,
        box.right + by.right * box.width,
        box.bottom + by.bottom * box.height,
    )

private fun path(
    box: Rect,
    corners: List<Pair<Float, Float>>,
): Path {
    val path = Path()
    corners.forEachIndexed { index, (x, y) ->
        val at = box.at(x, y)
        if (index == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
    }
    path.close()
    return path
}

internal fun oval(box: Rect): Path = Path().apply { addOval(box) }

/** A petal is bigger than its box and reaches under the middle of the flower. */
private fun petal(
    box: Rect,
    size: Size,
): Path = oval(Rect(lerp(box.center, Offset(size.width / 2, size.height / 2), 0.18f), size.width * 0.2f))

/** A wing goes under the body, so the butterfly holds together. */
private fun wing(
    box: Rect,
    size: Size,
): Path {
    val middle = size.width / 2
    return oval(Rect(minOf(box.left, middle), box.top, maxOf(box.right, middle), box.bottom))
}

/** A fin that leans back, with a round front. */
private fun fin(box: Rect): Path {
    val front = box.at(1f, 1.2f)
    val top = box.at(0.12f, 0.18f)
    val back = box.at(0.02f, 1.2f)
    val curve = box.at(0.75f, 0.2f)
    val inside = box.at(0.34f, 0.7f)
    return Path().apply {
        moveTo(front.x, front.y)
        quadraticTo(curve.x, curve.y, top.x, top.y)
        quadraticTo(inside.x, inside.y, back.x, back.y)
        close()
    }
}

private fun arch(box: Rect): Path =
    Path().apply {
        val round = CornerRadius(box.width / 2)
        addRoundRect(RoundRect(Rect(box.left, box.top, box.right, box.bottom + box.width * 0.14f), round, round))
    }

private fun crown(box: Rect): Path {
    val top = Path().apply { addOval(Rect(box.at(0.5f, 0.24f), box.width * 0.42f)) }
    val low = Path().apply { addOval(Rect(box.at(0.5f, 0.52f), box.width * 0.52f)) }
    return Path.combine(PathOperation.Union, top, low)
}
