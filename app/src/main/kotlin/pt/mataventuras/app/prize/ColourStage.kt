package pt.mataventuras.app.prize

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import pt.mataventuras.app.R
import pt.mataventuras.domain.prize.ColourBoard
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.FishMark
import pt.mataventuras.domain.prize.PaintColour
import pt.mataventuras.domain.prize.PaintPart
import pt.mataventuras.domain.prize.PaintPartName
import pt.mataventuras.domain.prize.PaintPicture
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizeRect
import pt.mataventuras.domain.prize.PrizeUiState

/** Each paint has a sign, so a child who does not see the colour can still find it. */
internal fun paintSign(colour: PaintColour): FishMark =
    when (colour) {
        PaintColour.RED -> FishMark.HEART
        PaintColour.BLUE -> FishMark.MOON
        PaintColour.YELLOW -> FishMark.STAR
        PaintColour.GREEN -> FishMark.TRIANGLE
        PaintColour.ORANGE -> FishMark.CIRCLE
        PaintColour.PURPLE -> FishMark.SQUARE
    }

/**
 * Ages 3–5. A sheet of paper with a picture. The part to paint shines.
 */
@Composable
internal fun ColourStage(
    state: PrizeUiState,
    board: ColourBoard,
    look: StageLook,
    onMove: (PrizeMove) -> Unit,
) {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) { desk(look.brush.colours) }
        Box(Modifier.padding(4.dp).aspectRatio(1f)) {
            Canvas(Modifier.fillMaxSize()) { painting(look.brush.colours, board, state) }
            board.picture.parts.forEachIndexed { index, part ->
                Box(
                    Modifier
                        .fieldPart(part.touch)
                        .prizeThing("prize-part-$index", context.partName(board, index)) {
                            onMove(PrizeMove.Paint(index))
                        },
                )
            }
        }
    }
}

/** The three pots of paint. */
@Composable
internal fun ColourPots(
    board: ColourBoard,
    look: StageLook,
    onMove: (PrizeMove) -> Unit,
) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        board.pots.forEachIndexed { index, colour ->
            val held = colour == board.held
            Canvas(
                Modifier
                    .size(YOUNG_TARGET + 8.dp)
                    .semantics { selected = held }
                    .prizeThing("prize-pot-$index", stringResource(R.string.prize_pot, context.paintName(colour))) {
                        onMove(PrizeMove.Choose(index))
                    },
            ) { pot(look.brush.colours, colour, held) }
        }
    }
}

/** A wall with dots and the table under the paper. */
internal fun DrawScope.desk(colours: PrizePalette) {
    val scene = colours.scenes.getValue(ComposePrize.COLOURING)
    sky(scene.top, scene.bottom)
    val gap = size.minDimension / 7f
    repeat(77) { index ->
        val row = index / 7
        val x = (index % 7 + if (row % 2 == 0) 0.25f else 0.75f) * gap
        drawCircle(scene.far, gap * 0.09f, Offset(x, (row + 0.5f) * gap))
    }
    val table = size.height * 0.84f
    drawRect(scene.near, Offset(0f, table), Size(size.width, size.height - table))
    drawRect(Color.Black.copy(alpha = 0.12f), Offset(0f, table), Size(size.width, size.height * 0.012f))
}

/** The paper, the picture, and the light on the asked part. */
internal fun DrawScope.painting(
    colours: PrizePalette,
    board: ColourBoard,
    state: PrizeUiState,
) {
    val corner = CornerRadius(size.width * 0.04f)
    drawRoundRect(Color.Black.copy(alpha = 0.18f), Offset(size.width * 0.012f, size.width * 0.018f), size, corner)
    drawRoundRect(colours.tag, size = size, cornerRadius = corner)
    val side = size.width
    inside(Offset(side / 2, side / 2), Size(side, side)) { picture(colours, board, state) }
}

private fun DrawScope.picture(
    colours: PrizePalette,
    board: ColourBoard,
    state: PrizeUiState,
) {
    val line = size.width * 0.012f
    behind(colours, board.picture)
    board.picture.parts.forEachIndexed { index, part ->
        val path = partPath(board.picture, part, size)
        shape(path, partColour(colours, board, index), colours.outline, line)
        if (index == board.part && index !in board.painted) shine(colours, path, state)
        if (index in board.painted) burst(colours, middleOf(part.touch), size.width * 0.16f, state.hitOn(index))
    }
    details(colours, board.picture)
    board.picture.parts.forEachIndexed { index, part -> missMark(colours, part.touch, state.missOn(index)) }
}

/** The paint of a part, or paper while it waits. */
internal fun partColour(
    colours: PrizePalette,
    board: ColourBoard,
    index: Int,
): Color = board.painted[index]?.let { colours.paints.getValue(it) } ?: Color(0xFFF1EDF8)

private fun DrawScope.shine(
    colours: PrizePalette,
    path: Path,
    state: PrizeUiState,
) {
    val wave = 0.5f + 0.5f * sin(state.sceneSeconds * 5f)
    val dash = size.width * 0.04f
    val effect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * 0.9f), state.sceneSeconds * dash * 2f)
    drawPath(path, colours.star.copy(alpha = 0.25f + wave * 0.35f))
    drawPath(
        path,
        colours.star,
        style = Stroke(size.width * (0.03f + wave * 0.012f), cap = StrokeCap.Round, pathEffect = effect),
    )
}

private fun DrawScope.missMark(
    colours: PrizePalette,
    part: PrizeRect,
    left: Float,
) {
    if (left <= 0f) return
    val at = middleOf(part)
    drawCircle(colours.tag.copy(alpha = left), size.width * 0.08f, at)
    face(at, size.width * 0.13f, colours.outline.copy(alpha = left), happy = false)
}

private fun DrawScope.middleOf(part: PrizeRect): Offset =
    Offset(size.width * (part.left + part.right) / 2, size.height * (part.top + part.bottom) / 2)

/** Parts with straight sides, as corners of their box. */
private val CORNERS: Map<PaintPartName, List<Pair<Float, Float>>> =
    mapOf(
        PaintPartName.SAIL to listOf(0.92f to 0.02f, 0.92f to 1f, 0.02f to 1f),
        PaintPartName.HULL to listOf(0f to 0.12f, 1f to 0.12f, 0.8f to 1f, 0.2f to 1f),
        PaintPartName.CONE to listOf(0f to 0f, 1f to 0f, 0.5f to 1f),
        PaintPartName.ROOF to listOf(0.5f to 0f, 1f to 1f, 0f to 1f),
        PaintPartName.FIN to listOf(0.25f to 0.02f, 0.62f to 0.3f, 0.9f to 1.12f, 0.1f to 1.12f),
        PaintPartName.TAIL to listOf(1.12f to 0.5f, 0.1f to 0.08f, 0.38f to 0.5f, 0.1f to 0.92f),
        PaintPartName.WALL to listOf(0f to 0f, 2.03f to 0f, 2.03f to 1f, 0f to 1f),
    )

/** Round parts, as the change of each side of their box. */
private val ROUND: Map<PaintPartName, PrizeRect> =
    mapOf(
        PaintPartName.HEAD to PrizeRect(-0.75f, 0f, 0f, 0f),
        PaintPartName.SCOOP to PrizeRect(0f, 0f, 0f, 0.12f),
        PaintPartName.WING to PrizeRect(0f, 0f, 0f, 0f),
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
        part.name == PaintPartName.DOOR -> arch(box.deflate(box.width * 0.14f))
        part.name == PaintPartName.TREE -> crown(box)
        part.name == PaintPartName.PETAL -> petal(box, size)
        picture == PaintPicture.FISH -> oval(grown(box, PrizeRect(-0.18f, -0.03f, 0.42f, 0f)))
        else -> oval(grown(box, PrizeRect(0.18f, 0f, -0.18f, 0f)))
    }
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

private fun oval(box: Rect): Path = Path().apply { addOval(box) }

/** A petal is bigger than its box and reaches under the middle of the flower. */
private fun petal(
    box: Rect,
    size: Size,
): Path = oval(Rect(lerp(box.center, Offset(size.width / 2, size.height / 2), 0.14f), size.width * 0.215f))

private fun arch(box: Rect): Path =
    Path().apply {
        val round = CornerRadius(box.width / 2)
        addRoundRect(RoundRect(Rect(box.left, box.top, box.right, box.bottom + box.width * 0.14f), round, round))
    }

private fun crown(box: Rect): Path {
    val top = Path().apply { addOval(Rect(box.at(0.5f, 0.24f), box.width * 0.42f)) }
    val low = Path().apply { addOval(Rect(box.at(0.5f, 0.52f), box.width * 0.52f)) }
    return Path.combine(androidx.compose.ui.graphics.PathOperation.Union, top, low)
}

/** The things behind the parts: mast, trunk, waves, and leaves. */
private fun DrawScope.behind(
    colours: PrizePalette,
    picture: PaintPicture,
) {
    val w = size.width
    val line = w * 0.03f
    when (picture) {
        PaintPicture.BOAT ->
            drawLine(
                colours.woodDark,
                Offset(w * 0.585f, w * 0.02f),
                Offset(w * 0.585f, w * 0.7f),
                line,
            )
        PaintPicture.HOUSE -> {
            drawRect(colours.wood, Offset(w * 0.8f, w * 0.6f), Size(w * 0.08f, w * 0.34f))
            drawRect(colours.leaf, Offset(0.02f * w, w * 0.93f), Size(w * 0.96f, w * 0.05f))
        }
        PaintPicture.BUTTERFLY ->
            listOf(-1f, 1f).forEach { side ->
                val end = Offset(w * (0.5f + side * 0.12f), w * 0.04f)
                drawLine(colours.outline, Offset(w * 0.5f, w * 0.18f), end, w * 0.015f, StrokeCap.Round)
                drawCircle(colours.outline, w * 0.02f, end)
            }
        PaintPicture.ICE_CREAM, PaintPicture.FISH, PaintPicture.FLOWER -> Unit
    }
}

/** The lines and faces over the paint. */
private fun DrawScope.details(
    colours: PrizePalette,
    picture: PaintPicture,
) {
    val w = size.width
    val ink = colours.outline
    when (picture) {
        PaintPicture.BOAT -> {
            face(Offset(w * 0.5f, w * 0.82f), w * 0.2f, ink)
            waveLine(colours.paints.getValue(PaintColour.BLUE), w * 0.965f)
        }
        PaintPicture.ICE_CREAM -> {
            face(Offset(w * 0.5f, w * 0.5f), w * 0.24f, ink)
            repeat(3) { index ->
                val x = w * (0.33f + index * 0.12f)
                drawLine(ink.copy(alpha = 0.4f), Offset(x, w * 0.7f), Offset(x + w * 0.08f, w * 0.8f), w * 0.01f)
                drawLine(ink.copy(alpha = 0.4f), Offset(x + w * 0.08f, w * 0.7f), Offset(x, w * 0.8f), w * 0.01f)
            }
        }
        PaintPicture.HOUSE -> {
            drawCircle(ink, w * 0.012f, Offset(w * 0.575f, w * 0.75f))
            drawRoundRect(
                colours.light,
                Offset(w * 0.13f, w * 0.52f),
                Size(w * 0.17f, w * 0.17f),
                CornerRadius(
                    w * 0.02f,
                ),
            )
            drawRoundRect(
                ink,
                Offset(w * 0.13f, w * 0.52f),
                Size(w * 0.17f, w * 0.17f),
                CornerRadius(w * 0.02f),
                Stroke(
                    w * 0.012f,
                ),
            )
            drawLine(ink, Offset(w * 0.215f, w * 0.52f), Offset(w * 0.215f, w * 0.69f), w * 0.01f)
        }
        PaintPicture.FISH -> {
            drawCircle(Color.White, w * 0.04f, Offset(w * 0.84f, w * 0.52f))
            drawCircle(ink, w * 0.022f, Offset(w * 0.85f, w * 0.52f))
            drawArc(
                ink,
                20f,
                120f,
                false,
                Offset(w * 0.82f, w * 0.6f),
                Size(w * 0.12f, w * 0.1f),
                style = Stroke(w * 0.013f, cap = StrokeCap.Round),
            )
        }
        PaintPicture.BUTTERFLY -> face(Offset(w * 0.5f, w * 0.3f), w * 0.17f, ink)
        PaintPicture.FLOWER -> face(Offset(w * 0.5f, w * 0.5f), w * 0.2f, ink)
    }
}

private fun DrawScope.waveLine(
    colour: Color,
    y: Float,
) {
    val step = size.width / 8
    repeat(7) { index ->
        drawArc(
            colour,
            0f,
            180f,
            false,
            Offset(step * (index + 0.5f), y - step * 0.3f),
            Size(step, step * 0.5f),
            style = Stroke(size.width * 0.014f, cap = StrokeCap.Round),
        )
    }
}

/** A pot of paint with its sign. The held one has a thick ring and a brush. */
internal fun DrawScope.pot(
    colours: PrizePalette,
    colour: PaintColour,
    held: Boolean,
) {
    val w = size.width
    val paint = colours.paints.getValue(colour)
    val line = w * 0.03f
    if (held) {
        drawCircle(colours.star.copy(alpha = 0.45f), w * 0.5f)
        drawCircle(colours.star, w * 0.48f, style = Stroke(w * 0.05f))
    }
    val can =
        Path().apply {
            addRoundRect(
                RoundRect(
                    Rect(w * 0.16f, w * 0.3f, w * 0.84f, w * 0.88f),
                    CornerRadius(
                        w * 0.08f,
                    ),
                ),
            )
        }
    shape(can, colours.stone, colours.outline, line)
    shape(oval(Rect(w * 0.14f, w * 0.17f, w * 0.86f, w * 0.43f)), paint, colours.outline, line)
    val drip =
        Path().apply {
            addRoundRect(
                RoundRect(
                    Rect(w * 0.24f, w * 0.36f, w * 0.35f, w * 0.58f),
                    CornerRadius(
                        w * 0.055f,
                    ),
                ),
            )
        }
    drawPath(drip, paint)
    drawCircle(colours.tag, w * 0.18f, Offset(w * 0.55f, w * 0.66f))
    drawPath(markPath(paintSign(colour), Offset(w * 0.55f, w * 0.66f), w * 0.11f), colours.ink)
    if (held) {
        drawLine(colours.wood, Offset(w * 0.62f, w * 0.28f), Offset(w * 0.86f, w * 0.02f), w * 0.07f, StrokeCap.Round)
        drawCircle(paint, w * 0.07f, Offset(w * 0.6f, w * 0.3f))
    }
}

/** The picture on the card: a painted flower with a brush. */
internal fun DrawScope.colourHero(colours: PrizePalette) {
    val side = size.minDimension
    val square = middleSquare(side)
    inside(square.center, square.size) {
        PaintPicture.FLOWER.parts.forEachIndexed { index, part ->
            val paint = colours.paints.getValue(PaintColour.entries[index])
            shape(partPath(PaintPicture.FLOWER, part, size), paint, colours.outline, side * 0.014f)
        }
        details(colours, PaintPicture.FLOWER)
        drawLine(
            colours.wood,
            Offset(side * 0.78f, side * 0.78f),
            Offset(side * 0.98f, side * 0.98f),
            side * 0.06f,
            StrokeCap.Round,
        )
        drawCircle(colours.paints.getValue(PaintColour.RED), side * 0.055f, Offset(side * 0.76f, side * 0.76f))
    }
}
