package pt.mataventuras.app.prize

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import kotlin.math.sin
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.FishBoard
import pt.mataventuras.domain.prize.FishMark
import pt.mataventuras.domain.prize.PondFish
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizePoint
import pt.mataventuras.domain.prize.PrizeUiState

/** The part of the field under the water. */
private const val WATER: Float = 0.78f

/** The part where the fish swim. It starts under the boat. */
private const val SWIM: Float = 0.7f

/** The boat first glides over the fish. After this part of the way the hook goes down. */
private const val GLIDE: Float = 0.4f

internal fun fishHeight(width: Dp): Dp = (width * 0.8f).coerceAtLeast(YOUNG_TARGET)

/** Where the boat is, from 0 to 1. */
internal fun boatPlace(board: FishBoard): Float {
    val cast = board.cast ?: return 0.5f
    return 0.5f + (board.spot(cast.fish).x - 0.5f) * (cast.depth / GLIDE).coerceAtMost(1f)
}

/** How deep the hook is, from 0 at the boat to 1 at the fish. */
internal fun hookDepth(board: FishBoard): Float {
    val depth = board.cast?.depth ?: 0f
    return ((depth - GLIDE) / (1f - GLIDE)).coerceAtLeast(0f)
}

/** Where the fish [index] is drawn. A caught fish goes up with the hook. */
internal fun fishPlace(
    board: FishBoard,
    index: Int,
): PrizePoint {
    val spot = board.spot(index)
    if (board.cast?.takeIf { it.fish == index && it.holds } == null) return spot
    val up = hookDepth(board)
    return PrizePoint(boatPlace(board), spot.y * up - 0.3f * (1f - up))
}

/**
 * Ages 3–5. Fish swim under a boat with a bear.
 */
@Composable
internal fun FishStage(
    state: PrizeUiState,
    board: FishBoard,
    look: StageLook,
    onMove: (PrizeMove) -> Unit,
) {
    val context = LocalContext.current
    val height = fishHeight(look.thing)
    Box(Modifier.fillMaxSize()) {
        Spacer(Modifier.fillMaxSize().pondBehind(state, board, look))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(SWIM)) {
            board.fish.forEachIndexed { index, fish ->
                if (index !in board.caught) {
                    key(fish.mark) {
                        Spacer(
                            Modifier
                                .fieldSpot(fishPlace(board, index))
                                .size(look.thing, height)
                                .prizeThing("prize-fish-$index", context.fishName(fish.mark)) {
                                    onMove(PrizeMove.Choose(index))
                                }.fishBehind(state, fish, look, index),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.fillMaxSize().catchBehind(state, board, look))
    }
}

/** Sky, clouds, waves, sand, and plants that move with the water. */
internal fun DrawScope.pond(
    colours: PrizePalette,
    seconds: Float,
) {
    val scene = colours.scenes.getValue(ComposePrize.FISHING)
    val surface = size.height * (1f - WATER)
    drawRect(scene.far, size = Size(size.width, surface + size.height * 0.03f))
    cloudRow(colours.cloud, seconds, surface * 0.2f)
    waves(lighter(scene.top), surface - size.height * 0.012f, seconds * 0.7f)
    val water = Path()
    wavePath(water, surface, seconds)
    drawPath(water, Brush.verticalGradient(listOf(scene.top, scene.bottom), surface, size.height))
    repeat(3) { beam ->
        val x = size.width * (0.15f + beam * 0.3f)
        val light = Path()
        light.moveTo(x, surface + size.height * 0.02f)
        light.lineTo(x + size.width * 0.1f, surface + size.height * 0.02f)
        light.lineTo(x + size.width * 0.28f, size.height)
        light.lineTo(x + size.width * 0.06f, size.height)
        light.close()
        drawPath(light, Color.White.copy(alpha = 0.07f))
    }
    hills(scene.near, size.height * 0.95f, size.height * 0.012f, 1f)
    repeat(5) { plant -> weed(colours, plant, seconds) }
    repeat(9) { bubble ->
        val up = (bubble * 0.29f + seconds * 0.07f) % 1f
        val x = size.width * ((bubble * 0.377f + 0.04f) % 1f) + sin(seconds * 2f + bubble) * 6f
        val y = size.height - up * (size.height - surface) * 0.95f
        drawCircle(
            Color.White.copy(alpha = 0.35f),
            size.width * 0.008f * (1 + bubble % 3),
            Offset(x, y),
            style = Stroke(3f),
        )
    }
}

private fun DrawScope.wavePath(
    path: Path,
    top: Float,
    seconds: Float,
) {
    path.moveTo(0f, size.height)
    repeat(33) { step ->
        val x = size.width * step / 32f
        path.lineTo(x, top + sin(step * 0.8f + seconds * 1.6f) * size.height * 0.008f)
    }
    path.lineTo(size.width, size.height)
    path.close()
}

private fun DrawScope.waves(
    colour: Color,
    top: Float,
    seconds: Float,
) {
    val path = Path()
    wavePath(path, top, seconds + 2f)
    drawPath(path, colour)
}

private fun DrawScope.weed(
    colours: PrizePalette,
    index: Int,
    seconds: Float,
) {
    val x = size.width * listOf(0.05f, 0.13f, 0.52f, 0.86f, 0.95f)[index]
    val tall = size.height * (0.09f + (index % 3) * 0.03f)
    val sway = sin(seconds * 1.2f + index) * tall * 0.2f
    val path = Path()
    path.moveTo(x, size.height)
    path.cubicTo(
        x - tall * 0.3f,
        size.height - tall * 0.4f,
        x + tall * 0.3f,
        size.height - tall * 0.6f,
        x + sway,
        size.height - tall,
    )
    drawPath(
        path,
        listOf(colours.leaf, colours.leafDark)[index % 2],
        style = Stroke(tall * 0.14f, cap = StrokeCap.Round),
    )
}

/** The boat with a bear, its rod, and the hook. */
internal fun DrawScope.boat(
    look: StageLook,
    board: FishBoard,
    seconds: Float,
) {
    val colours = look.brush.colours
    val surface = size.height * (1f - WATER)
    val thing = look.thing.toPx()
    val deep = look.thing.toPx() * 0.8f
    val x = thing / 2 + (size.width - thing) * boatPlace(board)
    val width = minOf(size.width * 0.3f, surface * 1.15f)
    val rock = sin(seconds * 1.6f) * 2f
    val tip = Offset(x, surface - width * 0.62f)
    rotate(rock, Offset(x, surface)) { boatAndBear(colours, Offset(x + width * 0.5f, surface), width, tip) }
    val floor =
        board.cast?.let {
            size.height * (WATER - SWIM) + deep * 0.3f + (size.height * SWIM - deep) * board.spot(it.fish).y
        } ?: 0f
    val end = Offset(x, surface + size.height * 0.01f + floor * hookDepth(board))
    drawLine(colours.outline, tip, end, 3f)
    drawArc(
        colours.outline,
        0f,
        200f,
        false,
        end + Offset(-width * 0.12f, 0f),
        Size(width * 0.12f, width * 0.14f),
        style = Stroke(width * 0.03f, cap = StrokeCap.Round),
    )
    drawCircle(colours.bright(0), width * 0.05f, end - Offset(0f, width * 0.02f))
}

private fun DrawScope.boatAndBear(
    colours: PrizePalette,
    middle: Offset,
    width: Float,
    tip: Offset,
) {
    val head = middle + Offset(0f, -width * 0.42f)
    listOf(-1f, 1f).forEach {
        drawCircle(
            colours.woodDark,
            width * 0.075f,
            head + Offset(it * width * 0.13f, -width * 0.13f),
        )
    }
    drawOval(colours.bright(3), middle + Offset(-width * 0.17f, -width * 0.34f), Size(width * 0.34f, width * 0.4f))
    drawCircle(colours.wood, width * 0.18f, head)
    drawOval(colours.cream, head + Offset(-width * 0.08f, -width * 0.01f), Size(width * 0.16f, width * 0.13f))
    face(head - Offset(0f, width * 0.01f), width * 0.26f, colours.outline)
    drawLine(colours.woodDark, middle + Offset(-width * 0.12f, -width * 0.2f), tip, width * 0.035f, StrokeCap.Round)
    val hull = Path()
    hull.moveTo(middle.x - width * 0.48f, middle.y - width * 0.12f)
    hull.lineTo(middle.x + width * 0.48f, middle.y - width * 0.12f)
    hull.quadraticTo(
        middle.x + width * 0.4f,
        middle.y + width * 0.16f,
        middle.x + width * 0.22f,
        middle.y + width * 0.16f,
    )
    hull.lineTo(middle.x - width * 0.24f, middle.y + width * 0.16f)
    hull.quadraticTo(
        middle.x - width * 0.42f,
        middle.y + width * 0.14f,
        middle.x - width * 0.48f,
        middle.y - width * 0.12f,
    )
    hull.close()
    shape(hull, colours.bright(0), colours.outline, width * 0.02f)
    drawLine(
        colours.cream,
        middle + Offset(-width * 0.4f, 0f),
        middle + Offset(width * 0.4f, 0f),
        width * 0.04f,
        StrokeCap.Round,
    )
}

/** One fish that looks to the right and fills the drawing. [tail] moves the tail from -1 to 1. */
internal fun DrawScope.fish(
    colours: PrizePalette,
    colour: Color,
    mark: FishMark,
    tail: Float,
) {
    val w = size.width
    val middle = size.height / 2
    val line = w * 0.025f
    val edge = colours.outline.copy(alpha = 0.7f)
    val dark =
        androidx.compose.ui.graphics
            .lerp(colour, Color.Black, 0.18f)
    val back = Path()
    back.moveTo(w * 0.24f, middle)
    back.lineTo(w * 0.02f, middle - w * (0.22f + tail * 0.04f))
    back.quadraticTo(w * 0.1f, middle, w * 0.02f, middle + w * (0.22f - tail * 0.04f))
    back.close()
    shape(back, dark, edge, line)
    val fin = Path()
    fin.moveTo(w * 0.36f, middle - w * 0.26f)
    fin.quadraticTo(w * 0.5f, middle - w * 0.48f, w * 0.66f, middle - w * 0.28f)
    fin.close()
    shape(fin, dark, edge, line)
    val body = Path().apply { addOval(Rect(w * 0.15f, middle - w * 0.32f, w * 0.98f, middle + w * 0.32f)) }
    shape(body, colour, edge, line)
    drawOval(lighter(colour), Offset(w * 0.3f, middle - w * 0.27f), Size(w * 0.4f, w * 0.12f))
    drawCircle(colours.tag, w * 0.2f, Offset(w * 0.45f, middle + w * 0.02f))
    drawPath(markPath(mark, Offset(w * 0.45f, middle + w * 0.02f), w * 0.125f), colours.ink)
    drawCircle(Color.White, w * 0.075f, Offset(w * 0.79f, middle - w * 0.08f))
    drawCircle(colours.outline, w * 0.042f, Offset(w * 0.81f, middle - w * 0.08f))
    drawArc(
        colours.outline,
        20f,
        110f,
        false,
        Offset(w * 0.76f, middle - w * 0.02f),
        Size(w * 0.16f, w * 0.13f),
        style = Stroke(w * 0.025f, cap = StrokeCap.Round),
    )
}

/** The picture on the card: a fish and its bubbles. */
internal fun DrawScope.fishHero(
    colours: PrizePalette,
    seconds: Float,
) {
    val width = size.minDimension * 0.85f
    val at = Offset(size.width / 2, size.height * 0.55f + sin(seconds * 1.5f) * width * 0.04f)
    inside(at, Size(width, width * 0.8f)) { fish(colours, colours.bright(1), FishMark.STAR, sin(seconds * 6f)) }
    listOf(0.1f to 0.3f, 0.06f to 0.17f, 0.04f to 0.08f).forEach { (radius, y) ->
        val bubble = Offset(size.width / 2 + width * 0.55f, size.height * y)
        drawCircle(colours.bright(3), width * radius * 0.6f, bubble, style = Stroke(width * 0.02f))
    }
}

private fun Modifier.pondBehind(
    state: PrizeUiState,
    board: FishBoard,
    look: StageLook,
): Modifier =
    drawBehind {
        pond(look.brush.colours, state.sceneSeconds)
        boat(look, board, state.sceneSeconds)
    }

private fun Modifier.fishBehind(
    state: PrizeUiState,
    fish: PondFish,
    look: StageLook,
    index: Int,
): Modifier =
    drawBehind {
        val tail = sin(state.sceneSeconds * 7f + index)
        rotate(state.shake(index) * 16f) {
            scale(if (fish.facesRight) 1f else -1f, 1f) {
                fish(look.brush.colours, look.brush.colours.bright(index), fish.mark, tail)
            }
        }
    }

/** The confetti at the boat. */
private fun Modifier.catchBehind(
    state: PrizeUiState,
    board: FishBoard,
    look: StageLook,
): Modifier =
    drawBehind {
        val at = Offset(size.width * boatPlace(board), size.height * (1f - WATER))
        burst(look.brush.colours, at, look.thing.toPx() * 0.5f, state.hitOn(state.cue.item))
    }
