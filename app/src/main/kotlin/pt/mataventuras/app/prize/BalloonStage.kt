package pt.mataventuras.app.prize

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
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
import androidx.compose.ui.res.stringResource
import kotlin.math.sin
import pt.mataventuras.app.R
import pt.mataventuras.domain.prize.BalloonBoard
import pt.mataventuras.domain.prize.BalloonFace
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizeUiState

/** A balloon is this much taller than wide, with its string. */
private const val BALLOON_TALL: Float = 1.35f

/**
 * Ages 3–5. Balloons float up over the hills.
 */
@Composable
internal fun BalloonStage(
    state: PrizeUiState,
    board: BalloonBoard,
    look: StageLook,
    onMove: (PrizeMove) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Spacer(Modifier.fillMaxSize().skyBehind(state, look))
        board.round.labels.forEachIndexed { index, label ->
            if (index !in board.popped) {
                key(index) {
                    val name = stringResource(R.string.prize_balloon, label.toInt())
                    Spacer(
                        Modifier
                            .fieldSpot(board.spot(index))
                            .size(look.thing, look.thing * BALLOON_TALL)
                            .prizeThing("prize-balloon-$index", name) { onMove(PrizeMove.Choose(index)) }
                            .balloonBehind(state, board, look, index),
                    )
                }
            }
        }
        Spacer(Modifier.fillMaxSize().popsBehind(state, board, look))
    }
}

/** The confetti of the last balloon. */
internal fun DrawScope.balloonPops(
    state: PrizeUiState,
    board: BalloonBoard,
    look: StageLook,
) {
    val thing = Size(look.thing.toPx(), look.thing.toPx() * BALLOON_TALL)
    board.popped.forEach { index ->
        burst(look.brush.colours, spotCentre(board.spot(index), thing), thing.width * 0.6f, state.hitOn(index))
    }
}

/** Sky, sun, clouds, and two lines of hills with a small house. */
internal fun DrawScope.balloonSky(
    colours: PrizePalette,
    seconds: Float,
) {
    val scene = colours.scenes.getValue(ComposePrize.BALLOONS)
    sky(scene.top, scene.bottom)
    if (colours.night) twinkles(colours.light, seconds, size.height * 0.5f)
    sunOrMoon(colours, seconds)
    cloudRow(colours.cloud.copy(alpha = 0.9f), seconds, size.height * 0.1f)
    hills(scene.far, size.height * 0.84f, size.height * 0.035f, 0.6f)
    house(colours, Offset(size.width * 0.2f, size.height * 0.86f), size.minDimension * 0.13f)
    hills(scene.near, size.height * 0.92f, size.height * 0.025f, 3.4f)
    repeat(7) { flower ->
        val at = Offset(size.width * (0.06f + flower * 0.15f), size.height * (0.955f + (flower % 2) * 0.02f))
        drawCircle(colours.bright(flower), size.minDimension * 0.013f, at)
        drawCircle(colours.light, size.minDimension * 0.005f, at)
    }
}

/** The sun by day. The moon has no rays and has two soft spots. */
private fun DrawScope.sunOrMoon(
    colours: PrizePalette,
    seconds: Float,
) {
    val middle = Offset(size.width * 0.83f, size.height * 0.13f)
    val radius = size.minDimension * 0.1f
    val rays = if (colours.night) 0 else 10
    repeat(rays) { ray ->
        val turn = ray / 10f + seconds * 0.01f
        val start = around(middle, radius * 1.2f, turn)
        drawLine(colours.light, start, around(middle, radius * 1.55f, turn), radius * 0.16f, StrokeCap.Round)
    }
    drawCircle(colours.light, radius, middle)
    if (colours.night) {
        val shade = colours.star.copy(alpha = 0.35f)
        drawCircle(shade, radius * 0.2f, middle + Offset(-radius * 0.55f, -radius * 0.45f))
        drawCircle(shade, radius * 0.13f, middle + Offset(radius * 0.6f, radius * 0.5f))
    }
    face(middle, radius * 1.5f, colours.outline)
}

private fun DrawScope.house(
    colours: PrizePalette,
    base: Offset,
    width: Float,
) {
    drawRect(colours.cream, base + Offset(-width / 2, -width * 0.6f), Size(width, width * 0.8f))
    val roof = Path()
    roof.moveTo(base.x - width * 0.65f, base.y - width * 0.55f)
    roof.lineTo(base.x, base.y - width * 1.15f)
    roof.lineTo(base.x + width * 0.65f, base.y - width * 0.55f)
    roof.close()
    drawPath(roof, colours.bright(0))
    drawRect(colours.woodDark, base + Offset(-width * 0.12f, -width * 0.25f), Size(width * 0.24f, width * 0.45f))
}

/** One balloon that fills the drawing. Its number is on a white plate. */
internal fun DrawScope.balloon(
    brush: PrizeBrush,
    colour: Color,
    number: Int,
    face: BalloonFace,
) {
    val width = size.width
    val middle = Offset(width / 2, width * 0.5f)
    val string = Path()
    string.moveTo(middle.x, width * 1.02f)
    string.cubicTo(width * 0.36f, width * 1.12f, width * 0.64f, width * 1.2f, width * 0.5f, size.height)
    val thread = if (brush.colours.night) brush.colours.light else brush.colours.outline
    drawPath(string, thread.copy(alpha = 0.7f), style = Stroke(width * 0.02f))
    val knot = Path()
    knot.moveTo(middle.x, width * 0.9f)
    knot.lineTo(middle.x + width * 0.08f, width * 1.04f)
    knot.lineTo(middle.x - width * 0.08f, width * 1.04f)
    knot.close()
    drawPath(knot, colour)
    val body = Rect(width * 0.06f, 0f, width * 0.94f, width * 0.96f)
    val shine =
        Brush.radialGradient(
            listOf(lighter(colour), colour),
            Offset(width * 0.34f, width * 0.26f),
            width * 0.6f,
        )
    drawOval(shine, body.topLeft, body.size)
    drawOval(brush.colours.outline.copy(alpha = 0.35f), body.topLeft, body.size, style = Stroke(width * 0.025f))
    drawOval(Color.White.copy(alpha = 0.55f), Offset(width * 0.2f, width * 0.1f), Size(width * 0.16f, width * 0.24f))
    balloonNumber(brush, number, face, middle, width)
}

private fun DrawScope.balloonNumber(
    brush: PrizeBrush,
    number: Int,
    face: BalloonFace,
    middle: Offset,
    width: Float,
) {
    val ink = brush.colours.ink
    drawCircle(brush.colours.tag, width * 0.29f, middle)
    when (face) {
        BalloonFace.NUMBER -> write(brush, number.toString(), middle, width * 0.4f)
        BalloonFace.DOTS -> dots(number, middle, width * 0.13f, ink)
        BalloonFace.NUMBER_AND_DOTS -> {
            write(brush, number.toString(), middle - Offset(0f, width * 0.07f), width * 0.32f)
            repeat(number) { dot ->
                val x = middle.x + (dot - (number - 1) / 2f) * width * 0.09f
                drawCircle(ink, width * 0.032f, Offset(x, middle.y + width * 0.17f))
            }
        }
    }
}

/** [colour] with more light in it. */
internal fun lighter(colour: Color): Color =
    androidx.compose.ui.graphics
        .lerp(colour, Color.White, 0.45f)

/** The picture on the card: three balloons that swing. */
internal fun DrawScope.balloonHero(
    brush: PrizeBrush,
    seconds: Float,
) {
    listOf(3 to 0.2f, 1 to 0.5f, 2 to 0.8f).forEachIndexed { index, (number, x) ->
        val width = size.minDimension * 0.42f
        val at =
            Offset(
                size.width * x,
                size.height * (if (index == 1) 0.4f else 0.56f) + sin(seconds * 1.4f + index) * width * 0.05f,
            )
        inside(at, Size(width, width * BALLOON_TALL)) {
            balloon(brush, brush.colours.bright(index + 1), number, BalloonFace.NUMBER_AND_DOTS)
        }
    }
}

private fun Modifier.skyBehind(
    state: PrizeUiState,
    look: StageLook,
): Modifier = drawBehind { balloonSky(look.brush.colours, state.sceneSeconds) }

private fun Modifier.balloonBehind(
    state: PrizeUiState,
    board: BalloonBoard,
    look: StageLook,
    index: Int,
): Modifier =
    drawBehind {
        rotate(state.shake(index) * 14f) {
            balloon(look.brush, look.brush.colours.bright(index), board.round.labels[index].toInt(), board.face)
        }
    }

private fun Modifier.popsBehind(
    state: PrizeUiState,
    board: BalloonBoard,
    look: StageLook,
): Modifier = drawBehind { balloonPops(state, board, look) }
