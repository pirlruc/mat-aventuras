package pt.mataventuras.app.prize

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import kotlin.math.abs
import kotlin.math.sin
import pt.mataventuras.app.R
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizeUiState
import pt.mataventuras.domain.prize.RunnerBoard

/** Where the road meets the sky. */
private const val HORIZON: Float = 0.26f

/** Where the fox runs. */
private const val FOX_LINE: Float = 0.86f

/** The size of a thing at [near] on the road, from about 0.3 far away to 1 at the fox. */
internal fun roadScale(near: Float): Float = 1f / (1f + (1f - near) * 2.2f)

/** The height of a place at [near] on the road, as a part of the field. */
internal fun roadLine(near: Float): Float {
    val far = roadScale(0f)
    return HORIZON + (FOX_LINE - HORIZON) * (roadScale(near) - far) / (1f - far)
}

/** The middle of [lane], as a part of the field. */
internal fun roadLane(
    lane: Int,
    lanes: Int,
    near: Float,
): Float = 0.5f + (lane - (lanes - 1) / 2f) * roadScale(near) * 0.94f / lanes

/**
 * Ages 6–8. A fox runs on a road with gates. The child taps the whole lane, so the
 * target is big when the gate is still far away.
 */
@Composable
internal fun RunnerStage(
    state: PrizeUiState,
    board: RunnerBoard,
    look: StageLook,
    onMove: (PrizeMove) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Spacer(Modifier.fillMaxSize().runBehind(state, board, look))
        Row(Modifier.fillMaxSize()) {
            board.gates.forEachIndexed { index, value ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics { selected = index == board.lane }
                        .prizeThing("prize-gate-$index", stringResource(R.string.prize_gate, value)) {
                            onMove(PrizeMove.Choose(index))
                        },
                )
            }
        }
    }
}

/** Sun, hills, trees that come closer, and the road. */
internal fun DrawScope.road(
    colours: PrizePalette,
    seconds: Float,
    lanes: Int,
    lane: Int,
) {
    val scene = colours.scenes.getValue(ComposePrize.RUNNER)
    sky(scene.top, scene.bottom)
    drawCircle(colours.light, size.minDimension * 0.13f, Offset(size.width * 0.5f, size.height * (HORIZON - 0.05f)))
    cloudRow(colours.cloud.copy(alpha = 0.8f), seconds, size.height * 0.03f)
    hills(scene.far, size.height * HORIZON, size.height * 0.025f, 0.8f)
    drawRect(scene.near, Offset(0f, size.height * (HORIZON + 0.015f)), size)
    strip(colours.cream, -0.5f * lanes, 0.5f * lanes, lanes)
    strip(colours.light.copy(alpha = 0.75f), lane - lanes / 2f, lane + 1 - lanes / 2f, lanes)
    repeat(lanes - 1) { line ->
        repeat(7) { dash ->
            val near = (dash / 7f + seconds * 0.16f) % 1f
            val x = size.width * (0.5f + (line + 1 - lanes / 2f) * roadScale(near) * 0.94f / lanes)
            val at = Offset(x, size.height * roadLine(near))
            val tall = size.height * 0.035f * roadScale(near)
            drawLine(colours.wood, at, at + Offset(0f, tall), size.width * 0.012f * roadScale(near), StrokeCap.Round)
        }
    }
    List(6) { (it / 6f + seconds * 0.16f) % 1f to it }
        .sortedBy { it.first }
        .forEach { (near, index) -> tree(colours, near, if (index % 2 == 0) -1f else 1f) }
}

/** A part of the road between two lines, in lanes from the middle. */
private fun DrawScope.strip(
    colour: Color,
    from: Float,
    to: Float,
    lanes: Int,
) {
    val low = 1.6f
    val near = 0.94f / lanes
    val far = roadScale(0f) * near
    val path = Path()
    path.moveTo(size.width * (0.5f + from * far), size.height * HORIZON)
    path.lineTo(size.width * (0.5f + to * far), size.height * HORIZON)
    val end = HORIZON + (FOX_LINE - HORIZON) * low
    val wide = far + (near - far) * low
    path.lineTo(size.width * (0.5f + to * wide), size.height * end)
    path.lineTo(size.width * (0.5f + from * wide), size.height * end)
    path.close()
    drawPath(path, colour)
}

private fun DrawScope.tree(
    colours: PrizePalette,
    near: Float,
    side: Float,
) {
    val scale = roadScale(near)
    val at = Offset(size.width * (0.5f + side * scale * 0.62f), size.height * roadLine(near))
    val tall = size.minDimension * 0.3f * scale
    drawRect(colours.woodDark, at - Offset(tall * 0.07f, tall * 0.3f), Size(tall * 0.14f, tall * 0.3f))
    drawCircle(colours.leafDark, tall * 0.34f, at - Offset(0f, tall * 0.55f))
    drawCircle(colours.leaf, tall * 0.26f, at - Offset(tall * 0.06f, tall * 0.66f))
}

/** An arch with the answer on it. */
private fun DrawScope.gate(
    brush: PrizeBrush,
    index: Int,
    board: RunnerBoard,
    text: String,
) {
    val colours = brush.colours
    val lanes = board.gates.size
    val scale = roadScale(board.near)
    val width = size.width * 0.86f / lanes * scale
    val base = Offset(size.width * roadLane(index, lanes, board.near), size.height * roadLine(board.near))
    val tall = minOf(width * 1.05f, size.height * 0.34f * scale)
    val pole = width * 0.1f
    val chosen = index == board.lane
    listOf(-1f, 1f).forEach { side ->
        val foot = base + Offset(side * (width / 2 - pole / 2), 0f)
        drawLine(colours.outline, foot, foot - Offset(0f, tall), pole * 1.3f, StrokeCap.Round)
        drawLine(colours.bright(index + 3), foot, foot - Offset(0f, tall), pole, StrokeCap.Round)
    }
    val sign = Size(width * 1.02f, tall * 0.56f)
    val middle = base - Offset(0f, tall)
    drawRoundRect(
        colours.bright(index + 3),
        middle - Offset(sign.width / 2, sign.height / 2),
        sign,
        CornerRadius(sign.height * 0.4f),
    )
    plate(colours, middle, sign * 0.86f, if (chosen) colours.star else colours.outline)
    write(brush, text, middle, minOf(sign.height * 0.62f, sign.width * 0.42f))
}

/** The fox from behind. It hops while it runs. */
internal fun DrawScope.fox(
    colours: PrizePalette,
    base: Offset,
    height: Float,
    seconds: Float,
) {
    val fur = colours.paints.values.elementAt(4)
    val hop = abs(sin(seconds * 9f)) * height * 0.08f
    val step = sin(seconds * 9f) * height * 0.06f
    val line = height * 0.025f
    drawOval(
        Color.Black.copy(alpha = 0.2f),
        base - Offset(height * 0.3f, height * 0.05f),
        Size(
            height * 0.6f,
            height * 0.12f,
        ),
    )
    val feet = base - Offset(0f, hop)
    listOf(-1f, 1f).forEach { side ->
        val foot = feet + Offset(side * height * 0.12f, side * step)
        drawLine(colours.woodDark, foot - Offset(0f, height * 0.18f), foot, height * 0.1f, StrokeCap.Round)
    }
    val body = Path().apply { addOval(Rect(feet - Offset(0f, height * 0.34f), height * 0.23f)) }
    shape(body, fur, colours.outline, line)
    listOf(-1f, 1f).forEach { side ->
        val ear = Path()
        val at = feet - Offset(-side * height * 0.17f, height * 0.78f)
        ear.moveTo(at.x - height * 0.09f, at.y)
        ear.lineTo(at.x + side * height * 0.05f, at.y - height * 0.2f)
        ear.lineTo(at.x + height * 0.09f, at.y + height * 0.04f)
        ear.close()
        shape(ear, fur, colours.outline, line)
    }
    shape(Path().apply { addOval(Rect(feet - Offset(0f, height * 0.66f), height * 0.24f)) }, fur, colours.outline, line)
    tail(colours, feet, height, sin(seconds * 6f) * height * 0.12f, fur)
}

private fun DrawScope.tail(
    colours: PrizePalette,
    feet: Offset,
    height: Float,
    swing: Float,
    fur: Color,
) {
    val root = feet - Offset(0f, height * 0.22f)
    val tip = feet + Offset(height * 0.34f + swing, -height * 0.52f)
    val path = Path()
    path.moveTo(root.x, root.y)
    path.quadraticTo(root.x + height * 0.4f, root.y + height * 0.1f, tip.x, tip.y)
    drawPath(path, colours.outline, style = Stroke(height * 0.21f, cap = StrokeCap.Round))
    drawPath(path, fur, style = Stroke(height * 0.16f, cap = StrokeCap.Round))
    drawCircle(colours.cream, height * 0.08f, tip)
}

/** The picture on the card: the fox looks at the child. */
internal fun DrawScope.runnerHero(
    colours: PrizePalette,
    seconds: Float,
) {
    val side = size.minDimension
    val middle = Offset(size.width / 2, side * 0.56f + sin(seconds * 2f) * side * 0.02f)
    val fur = colours.paints.values.elementAt(4)
    val line = side * 0.016f
    listOf(-1f, 1f).forEach { ear ->
        val path = Path()
        path.moveTo(middle.x + ear * side * 0.36f, middle.y - side * 0.12f)
        path.lineTo(middle.x + ear * side * 0.32f, middle.y - side * 0.5f)
        path.lineTo(middle.x + ear * side * 0.06f, middle.y - side * 0.26f)
        path.close()
        shape(path, fur, colours.outline, line)
    }
    val head = Path()
    head.moveTo(middle.x - side * 0.42f, middle.y - side * 0.08f)
    head.quadraticTo(middle.x, middle.y - side * 0.5f, middle.x + side * 0.42f, middle.y - side * 0.08f)
    head.quadraticTo(middle.x + side * 0.3f, middle.y + side * 0.24f, middle.x, middle.y + side * 0.38f)
    head.quadraticTo(middle.x - side * 0.3f, middle.y + side * 0.24f, middle.x - side * 0.42f, middle.y - side * 0.08f)
    shape(head, fur, colours.outline, line)
    listOf(-1f, 1f).forEach { cheek ->
        val path = Path()
        path.moveTo(middle.x + cheek * side * 0.38f, middle.y)
        path.quadraticTo(middle.x + cheek * side * 0.2f, middle.y - side * 0.02f, middle.x, middle.y + side * 0.16f)
        path.lineTo(middle.x, middle.y + side * 0.35f)
        path.quadraticTo(
            middle.x + cheek * side * 0.27f,
            middle.y + side * 0.22f,
            middle.x + cheek * side * 0.38f,
            middle.y,
        )
        drawPath(path, colours.cream)
        val eye = middle + Offset(cheek * side * 0.16f, -side * 0.04f)
        drawCircle(colours.outline, side * 0.045f, eye)
        drawCircle(Color.White, side * 0.016f, eye - Offset(side * 0.012f, side * 0.014f))
    }
    drawCircle(colours.outline, side * 0.05f, middle + Offset(0f, side * 0.33f))
}

private fun Modifier.runBehind(
    state: PrizeUiState,
    board: RunnerBoard,
    look: StageLook,
): Modifier =
    drawBehind {
        road(look.brush.colours, state.sceneSeconds, board.gates.size, board.lane)
        board.gates.forEachIndexed { index, value ->
            gate(look.brush, index, board, value.toString())
        }
        val fox = Offset(size.width * roadLane(board.lane, board.gates.size, 1f), size.height * FOX_LINE)
        fox(look.brush.colours, fox, size.minDimension * 0.24f, state.sceneSeconds)
        burst(look.brush.colours, fox, size.minDimension * 0.18f, state.hitOn(state.cue.item))
    }
