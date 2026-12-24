package pt.mataventuras.app.prize

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.stringResource
import kotlin.math.sin
import pt.mataventuras.app.R
import pt.mataventuras.domain.prize.BubbleBoard
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizeUiState

/**
 * Ages 3–5. Bubbles over a bath with a duck. The next one shines with the beat.
 */
@Composable
internal fun BubbleStage(
    state: PrizeUiState,
    board: BubbleBoard,
    look: StageLook,
    onMove: (PrizeMove) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Spacer(Modifier.fillMaxSize().bathBehind(state, look))
        board.numbers.forEachIndexed { index, number ->
            if (!board.gone(index)) {
                key(number) {
                    Spacer(
                        Modifier
                            .fieldSpot(board.spot(index))
                            .size(look.thing)
                            .prizeThing("prize-bubble-$index", stringResource(R.string.prize_bubble, number)) {
                                onMove(PrizeMove.Choose(index))
                            }.bubbleBehind(state, board, look, index),
                    )
                }
            }
        }
        Spacer(Modifier.fillMaxSize().dropsBehind(state, board, look))
    }
}

/** The drops of the last bubble. */
internal fun DrawScope.bubblePops(
    state: PrizeUiState,
    board: BubbleBoard,
    look: StageLook,
) {
    val thing = Size(look.thing.toPx(), look.thing.toPx())
    board.numbers.indices.filter(board::gone).forEach { index ->
        burst(look.brush.colours, spotCentre(board.spot(index), thing), thing.width * 0.6f, state.hitOn(index))
    }
}

/** Tiles, water, foam, and a duck that rocks. */
internal fun DrawScope.bath(
    colours: PrizePalette,
    seconds: Float,
) {
    val scene = colours.scenes.getValue(ComposePrize.BUBBLES)
    sky(scene.top, scene.bottom)
    val tile = size.minDimension / 5f
    var x = tile
    while (x < size.width) {
        drawLine(scene.far.copy(alpha = 0.6f), Offset(x, 0f), Offset(x, size.height), tile * 0.04f)
        x += tile
    }
    var y = tile
    while (y < size.height) {
        drawLine(scene.far.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), tile * 0.04f)
        y += tile
    }
    val water = size.height * 0.88f
    duck(colours, Offset(size.width * 0.78f, water + sin(seconds * 1.8f) * tile * 0.06f), tile * 0.95f)
    drawRect(scene.far, Offset(0f, water + tile * 0.12f), Size(size.width, size.height))
    repeat(12) { foam ->
        val at = Offset(size.width * foam / 11f, water + tile * (0.2f + (foam % 3) * 0.08f))
        drawCircle(scene.near, tile * (0.2f + (foam % 4) * 0.05f), at)
    }
    drawRoundRect(
        colours.cream,
        Offset(-tile * 0.2f, size.height * 0.955f),
        Size(size.width + tile * 0.4f, size.height * 0.1f),
        CornerRadius(tile * 0.2f),
    )
}

private fun DrawScope.duck(
    colours: PrizePalette,
    base: Offset,
    width: Float,
) {
    val yellow = colours.star
    val line = width * 0.025f
    val body = Path().apply { addOval(Rect(base + Offset(-width * 0.5f, -width * 0.36f), Size(width, width * 0.6f))) }
    shape(body, yellow, colours.outline, line)
    val beak = Path()
    beak.moveTo(base.x - width * 0.44f, base.y - width * 0.6f)
    beak.lineTo(base.x - width * 0.72f, base.y - width * 0.5f)
    beak.lineTo(base.x - width * 0.44f, base.y - width * 0.42f)
    beak.close()
    shape(beak, colours.paints.values.elementAt(4), colours.outline, line)
    val head = base + Offset(-width * 0.26f, -width * 0.52f)
    shape(Path().apply { addOval(Rect(head, width * 0.24f)) }, yellow, colours.outline, line)
    drawCircle(colours.outline, width * 0.045f, head + Offset(-width * 0.09f, -width * 0.04f))
    val wing = Rect(base + Offset(-width * 0.02f, -width * 0.24f), Size(width * 0.36f, width * 0.24f))
    drawArc(
        colours.outline,
        20f,
        150f,
        false,
        wing.topLeft,
        wing.size,
        style = Stroke(line * 1.4f, cap = StrokeCap.Round),
    )
}

/** One bubble that fills the drawing. [beat] lights its ring. */
internal fun DrawScope.bubble(
    brush: PrizeBrush,
    colour: Color,
    number: Int,
    beat: Float,
) {
    val w = size.width
    val middle = Offset(w / 2, w / 2)
    val radius = w * 0.4f
    if (beat > 0f) {
        drawCircle(brush.colours.star.copy(alpha = 0.25f + beat * 0.5f), radius * (1.05f + beat * 0.2f), middle)
        drawCircle(brush.colours.star, radius * 1.1f, middle, style = Stroke(w * (0.02f + beat * 0.03f)))
    }
    val glass = listOf(Color.White.copy(alpha = 0.85f), colour.copy(alpha = 0.55f), colour.copy(alpha = 0.95f))
    drawCircle(Brush.radialGradient(glass, middle - Offset(w * 0.08f, w * 0.1f), radius * 1.1f), radius, middle)
    drawCircle(brush.colours.outline.copy(alpha = 0.35f), radius, middle, style = Stroke(w * 0.02f))
    drawCircle(brush.colours.tag, w * 0.23f, middle)
    write(brush, number.toString(), middle, w * 0.34f)
    drawArc(
        Color.White,
        200f,
        60f,
        false,
        middle - Offset(radius * 0.8f, radius * 0.8f),
        Size(radius * 1.6f, radius * 1.6f),
        style = Stroke(w * 0.045f, cap = StrokeCap.Round),
    )
}

/** The picture on the card: the duck under three bubbles. */
internal fun DrawScope.bubbleHero(
    brush: PrizeBrush,
    seconds: Float,
) {
    val side = size.minDimension
    val middle = size.width / 2
    duck(brush.colours, Offset(middle + side * 0.06f, size.height * 0.86f), side * 0.6f)
    listOf(-0.42f to 0.3f, 0f to 0.18f, 0.42f to 0.34f).forEachIndexed { index, (x, y) ->
        val at = Offset(middle + side * x, size.height * y + sin(seconds * 1.5f + index) * side * 0.02f)
        inside(at, Size(side * 0.36f, side * 0.36f)) { bubble(brush, brush.colours.bright(index + 3), index + 1, 0f) }
    }
}

private fun Modifier.bathBehind(
    state: PrizeUiState,
    look: StageLook,
): Modifier = drawBehind { bath(look.brush.colours, state.sceneSeconds) }

private fun Modifier.bubbleBehind(
    state: PrizeUiState,
    board: BubbleBoard,
    look: StageLook,
    index: Int,
): Modifier {
    val number = board.numbers[index]
    val beat = if (index == board.next) board.beat else 0f
    return drawBehind {
        translate(left = state.shake(index) * size.width * 0.12f) {
            bubble(look.brush, look.brush.colours.bright(number), number, beat)
        }
    }
}

private fun Modifier.dropsBehind(
    state: PrizeUiState,
    board: BubbleBoard,
    look: StageLook,
): Modifier = drawBehind { bubblePops(state, board, look) }
