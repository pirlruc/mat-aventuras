package pt.mataventuras.app.prize

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import pt.mataventuras.app.R
import pt.mataventuras.domain.prize.BreakoutBoard
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PrizeBlock
import pt.mataventuras.domain.prize.PrizeDirection
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizeUiState

/**
 * Ages 6–8. Blocks of candy in the evening sky. The bar follows the finger, and a screen
 * reader moves it as a slider.
 */
@Composable
internal fun BreakoutStage(
    state: PrizeUiState,
    board: BreakoutBoard,
    look: StageLook,
    onMove: (PrizeMove) -> Unit,
) {
    val context = LocalContext.current
    val name = stringResource(R.string.prize_wall, board.left)
    Spacer(
        Modifier
            .fillMaxSize()
            .testTag("prize-wall")
            .semantics {
                contentDescription = name
                progressBarRangeInfo = ProgressBarRangeInfo(board.paddle, 0f..1f)
                setProgress {
                    onMove(PrizeMove.SlideTo(it))
                    true
                }
            }.pointerInput(onMove) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.filter { it.pressed }.forEach {
                            it.consume()
                            onMove(PrizeMove.SlideTo(it.position.x / size.width))
                        }
                    }
                }
            }.wallBehind(state, board, look, context),
    )
}

/** Left and right for a child who does not drag. */
@Composable
internal fun PaddleArrows(onMove: (PrizeMove) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        SteerButton(PrizeDirection.LEFT, onMove, Modifier.width(112.dp))
        SteerButton(PrizeDirection.RIGHT, onMove, Modifier.width(112.dp))
    }
}

/** An evening sky with stars, a planet, and clouds of sugar. */
internal fun DrawScope.candySky(
    colours: PrizePalette,
    seconds: Float,
) {
    val scene = colours.scenes.getValue(ComposePrize.BREAKOUT)
    sky(scene.top, scene.bottom)
    twinkles(colours.light, seconds, size.height * 0.75f)
    val planet = Offset(size.width * 0.82f, size.height * 0.6f)
    val radius = size.minDimension * 0.09f
    drawCircle(colours.bright(1), radius, planet)
    drawCircle(lighter(colours.bright(1)), radius * 0.3f, planet - Offset(radius * 0.35f, radius * 0.35f))
    rotate(-18f, planet) {
        drawOval(
            colours.cream,
            planet - Offset(radius * 1.7f, radius * 0.35f),
            Size(radius * 3.4f, radius * 0.7f),
            style = Stroke(radius * 0.14f),
        )
    }
    cloudRow(scene.far.copy(alpha = 0.55f), seconds, size.height * 0.84f)
}

private fun DrawScope.wall(
    brush: PrizeBrush,
    state: PrizeUiState,
    board: BreakoutBoard,
    context: Context,
) {
    board.blocks.forEachIndexed { index, block ->
        val place = block.place
        val box =
            Rect(
                place.left * size.width,
                place.top * size.height,
                place.right * size.width,
                place.bottom * size.height,
            )
        if (block.broken) {
            burst(brush.colours, box.center, box.height, state.hitOn(index))
        } else {
            val tilt = if (index == board.bumped) 3f else 0f
            rotate(tilt, box.center) { candy(brush, box, brush.colours.bright(index), blockText(context, block)) }
        }
    }
}

/** What a block shows: its sum or its number. */
internal fun blockText(
    context: Context,
    block: PrizeBlock,
): String = block.sum?.let(context::sumShown) ?: block.value.toString()

private fun DrawScope.candy(
    brush: PrizeBrush,
    box: Rect,
    colour: Color,
    text: String,
) {
    val corner = CornerRadius(box.height * 0.34f)
    drawRoundRect(Color.Black.copy(alpha = 0.2f), box.topLeft + Offset(0f, box.height * 0.08f), box.size, corner)
    drawRoundRect(
        Brush.verticalGradient(listOf(lighter(colour), colour), box.top, box.bottom),
        box.topLeft,
        box.size,
        corner,
    )
    drawRoundRect(brush.colours.outline.copy(alpha = 0.6f), box.topLeft, box.size, corner, Stroke(box.height * 0.04f))
    val shown = Size(box.width * 0.72f, box.height * 0.68f)
    drawRoundRect(
        brush.colours.tag,
        box.center - Offset(shown.width / 2, shown.height / 2),
        shown,
        CornerRadius(shown.height / 2),
    )
    write(brush, text, box.center, minOf(box.height * 0.46f, box.width * 0.2f))
}

private fun DrawScope.paddle(
    colours: PrizePalette,
    board: BreakoutBoard,
) {
    val width = board.paddleWidth * size.width
    val height = size.height * 0.035f
    val at = Offset(board.paddle * size.width - width / 2, BreakoutBoard.PADDLE_Y * size.height)
    val corner = CornerRadius(height / 2)
    drawRoundRect(colours.star, at, Size(width, height), corner)
    drawRoundRect(colours.cream, at + Offset(width * 0.3f, 0f), Size(width * 0.4f, height))
    drawRoundRect(colours.outline, at, Size(width, height), corner, Stroke(height * 0.12f))
}

private fun DrawScope.ball(
    colours: PrizePalette,
    board: BreakoutBoard,
    seconds: Float,
) {
    val centre = Offset(board.ball.x * size.width, board.ball.y * size.height)
    val radius = size.minDimension * 0.035f
    repeat(3) { ghost ->
        val back = Offset(board.ball.vx * size.width, board.ball.vy * size.height) * (0.03f * (ghost + 1))
        drawCircle(colours.light.copy(alpha = 0.3f - ghost * 0.08f), radius * (0.9f - ghost * 0.15f), centre - back)
    }
    if (board.ball.aimed) {
        repeat(6) { drawPath(starPath(around(centre, radius * 1.7f, it / 6f + seconds), radius * 0.35f), colours.star) }
    }
    smilingBall(colours, centre, radius)
}

private fun DrawScope.smilingBall(
    colours: PrizePalette,
    centre: Offset,
    radius: Float,
) {
    drawCircle(colours.bright(5), radius, centre)
    drawCircle(colours.outline, radius, centre, style = Stroke(radius * 0.12f))
    face(centre, radius * 1.5f, colours.outline)
}

/** The picture on the card: the ball over the bar, under a block. */
internal fun DrawScope.breakoutHero(brush: PrizeBrush) {
    val side = size.minDimension
    val middle = size.width / 2
    listOf(-1, 0, 1).forEach { index ->
        val box = Rect(Offset(middle + index * side * 0.44f, side * 0.18f), side * 0.2f)
        val low = Rect(box.left, box.top + side * 0.04f, box.right, box.bottom - side * 0.08f)
        candy(brush, low, brush.colours.bright(index + 1), (index + 3).toString())
    }
    smilingBall(brush.colours, Offset(middle + side * 0.1f, side * 0.6f), side * 0.13f)
    val bar = Size(side * 0.7f, side * 0.1f)
    val at = Offset(middle - bar.width / 2, side * 0.84f)
    drawRoundRect(brush.colours.star, at, bar, CornerRadius(bar.height / 2))
    drawRoundRect(brush.colours.outline, at, bar, CornerRadius(bar.height / 2), Stroke(bar.height * 0.12f))
}

private fun Modifier.wallBehind(
    state: PrizeUiState,
    board: BreakoutBoard,
    look: StageLook,
    context: Context,
): Modifier =
    drawBehind {
        candySky(look.brush.colours, state.sceneSeconds)
        wall(look.brush, state, board, context)
        paddle(look.brush.colours, board)
        ball(look.brush.colours, board, state.sceneSeconds)
    }
