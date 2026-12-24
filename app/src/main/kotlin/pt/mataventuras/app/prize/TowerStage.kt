package pt.mataventuras.app.prize

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin
import pt.mataventuras.app.R
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizeUiState
import pt.mataventuras.domain.prize.TowerBoard
import pt.mataventuras.domain.prize.Visitor

/** The tower starts at this part of the field. */
private const val TOWER_TOP: Float = 0.76f

/**
 * Ages 6–8. Soft visitors float down to a tower. A right answer sends one home in a bubble.
 */
@Composable
internal fun TowerStage(
    state: PrizeUiState,
    board: TowerBoard,
    look: StageLook,
) {
    val context = LocalContext.current
    Spacer(Modifier.fillMaxSize().towerBehind(state, board, look, context))
}

/** The four answers. */
@Composable
internal fun TowerAnswers(
    board: TowerBoard,
    onMove: (PrizeMove) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        board.answers.forEachIndexed { index, answer ->
            val name = stringResource(R.string.prize_answer, answer)
            Button(
                onClick = { onMove(PrizeMove.Choose(index)) },
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(4.dp),
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = 72.dp)
                        .testTag("prize-answer-$index")
                        .semantics { contentDescription = name },
            ) { Text(answer.toString(), fontSize = 28.sp, fontWeight = FontWeight.Black, maxLines = 1) }
        }
    }
}

/** Stars, a moon, and two lines of hills. */
internal fun DrawScope.towerNight(
    colours: PrizePalette,
    seconds: Float,
) {
    val scene = colours.scenes.getValue(ComposePrize.TOWER)
    sky(scene.top, scene.bottom)
    twinkles(colours.light, seconds, size.height * 0.6f)
    val moon = Offset(size.width * 0.14f, size.height * 0.1f)
    drawCircle(colours.light, size.minDimension * 0.07f, moon)
    drawCircle(colours.star.copy(alpha = 0.35f), size.minDimension * 0.018f, moon + Offset(size.width * 0.02f, 0f))
    hills(scene.far, size.height * 0.82f, size.height * 0.03f, 1.2f)
    hills(scene.near, size.height * 0.92f, size.height * 0.018f, 4f)
}

/** The tower with a face. It is happy after a right answer. */
private fun DrawScope.tower(
    colours: PrizePalette,
    state: PrizeUiState,
) {
    val top = size.height * TOWER_TOP
    val width = size.minDimension * 0.34f
    val left = size.width / 2 - width / 2
    val tall = size.height - top
    val line = width * 0.03f
    drawRect(colours.stone, Offset(left, top + tall * 0.2f), Size(width, tall))
    repeat(4) { tooth ->
        val tile = width / 5.5f
        val at = Offset(left - tile * 0.25f + tooth * tile * 1.5f + tile * 0.25f, top + tall * 0.04f)
        drawRect(colours.stone, at, Size(tile, tall * 0.2f))
        drawRect(colours.outline, at, Size(tile, tall * 0.2f), style = Stroke(line))
    }
    drawRect(colours.stone, Offset(left + line, top + tall * 0.22f), Size(width - 2 * line, tall))
    drawRect(colours.outline, Offset(left, top + tall * 0.2f), Size(width, tall), style = Stroke(line))
    listOf(0.08f to 0.32f, 0.7f to 0.36f, 0.1f to 0.86f, 0.66f to 0.82f).forEach { (x, y) ->
        val at = Offset(left + width * x, top + tall * y)
        drawRoundRect(colours.stoneDark, at, Size(width * 0.2f, tall * 0.06f), CornerRadius(4f))
    }
    face(Offset(size.width / 2, top + tall * 0.55f), width * 0.55f, colours.outline, state.missOn(state.cue.item) <= 0f)
    flag(colours, Offset(size.width / 2, top + tall * 0.06f), width * 0.5f, state.sceneSeconds)
}

private fun DrawScope.flag(
    colours: PrizePalette,
    base: Offset,
    height: Float,
    seconds: Float,
) {
    val top = base - Offset(0f, height)
    drawLine(colours.woodDark, base, top, height * 0.08f, StrokeCap.Round)
    val wind = sin(seconds * 3f) * height * 0.06f
    val cloth = Path()
    cloth.moveTo(top.x, top.y)
    cloth.lineTo(top.x + height * 0.7f, top.y + height * 0.2f + wind)
    cloth.lineTo(top.x, top.y + height * 0.4f)
    cloth.close()
    shape(cloth, colours.bright(0), colours.outline, height * 0.04f)
}

private fun DrawScope.visitors(
    brush: PrizeBrush,
    state: PrizeUiState,
    board: TowerBoard,
    context: Context,
) {
    val width = minOf(size.width / TowerBoard.LANES * 0.94f, size.height * 0.3f)
    val box = Size(width, width)
    val way = size.height * TOWER_TOP - width * 0.9f
    val front = board.front
    board.visitors.forEachIndexed { index, one ->
        val x = size.width * (one.lane + 0.5f) / TowerBoard.LANES
        val sway = sin(state.sceneSeconds * 1.5f + index) * width * 0.03f
        val centre = Offset(x + sway, width / 2 + one.y * way)
        if (one.gone) {
            goesHome(brush, centre, box, index, state.hitOn(index))
        } else if (one.y > -0.5f) {
            inside(centre, box) { visitor(brush, one, index, index == front, context.sumShown(one.sum)) }
        }
    }
}

private fun DrawScope.goesHome(
    brush: PrizeBrush,
    centre: Offset,
    box: Size,
    index: Int,
    left: Float,
) {
    if (left <= 0f) return
    val up = centre - Offset(0f, (1f - left) * size.height * 0.5f)
    inside(up, box * (0.4f + left * 0.5f)) { blob(brush.colours, brush.colours.bright(index + 2)) }
    drawCircle(Color.White.copy(alpha = 0.5f * left), box.width * 0.45f, up)
    drawCircle(Color.White, box.width * 0.45f, up, style = Stroke(box.width * 0.025f))
    burst(brush.colours, centre, box.width * 0.4f, left)
}

private fun DrawScope.visitor(
    brush: PrizeBrush,
    one: Visitor,
    index: Int,
    front: Boolean,
    sum: String,
) {
    val colours = brush.colours
    val w = size.width
    umbrella(colours, colours.bright(index))
    inside(Offset(w * 0.5f, w * 0.55f), Size(w * 0.62f, w * 0.62f)) { blob(colours, colours.bright(index + 2)) }
    val plate = Size(w * 0.86f, w * 0.3f)
    val middle = Offset(w * 0.5f, w * 0.85f)
    plate(colours, middle, plate, if (front) colours.star else colours.outline)
    write(brush, sum, middle, w * if (one.sum.left > 9 && one.sum.right > 9) 0.17f else 0.2f)
}

/** The umbrella that lets a visitor float. */
private fun DrawScope.umbrella(
    colours: PrizePalette,
    colour: Color,
) {
    val w = size.width
    drawLine(colours.outline, Offset(w * 0.5f, w * 0.1f), Offset(w * 0.5f, w * 0.4f), w * 0.025f)
    drawArc(colour, 180f, 180f, true, Offset(w * 0.14f, w * 0.02f), Size(w * 0.72f, w * 0.5f))
    drawArc(lighter(colour), 180f, 180f, true, Offset(w * 0.36f, w * 0.02f), Size(w * 0.28f, w * 0.5f))
    drawArc(
        colours.outline,
        180f,
        180f,
        true,
        Offset(w * 0.14f, w * 0.02f),
        Size(w * 0.72f, w * 0.5f),
        style = Stroke(w * 0.02f),
    )
}

/** A soft visitor with two feelers. It fills the drawing. */
private fun DrawScope.blob(
    colours: PrizePalette,
    colour: Color,
) {
    val w = size.width
    listOf(-1f, 1f).forEach { side ->
        val tip = Offset(w * (0.5f + side * 0.26f), w * 0.04f)
        drawLine(colours.outline, Offset(w * (0.5f + side * 0.1f), w * 0.26f), tip, w * 0.04f, StrokeCap.Round)
        drawCircle(colours.star, w * 0.065f, tip)
        drawOval(colour, Offset(w * (0.5f + side * 0.2f) - w * 0.13f, w * 0.78f), Size(w * 0.26f, w * 0.18f))
    }
    val body = Path().apply { addOval(Rect(w * 0.1f, w * 0.16f, w * 0.9f, w * 0.92f)) }
    shape(body, colour, colours.outline, w * 0.03f)
    drawOval(lighter(colour), Offset(w * 0.28f, w * 0.58f), Size(w * 0.44f, w * 0.28f))
    face(Offset(w * 0.5f, w * 0.46f), w * 0.6f, colours.outline)
}

/** The picture on the card: a visitor under its umbrella. */
internal fun DrawScope.towerHero(
    colours: PrizePalette,
    seconds: Float,
) {
    val side = size.minDimension
    val at = Offset(size.width / 2, side * 0.5f + sin(seconds * 1.4f) * side * 0.03f)
    inside(at, Size(side, side)) {
        umbrella(colours, colours.bright(0))
        inside(Offset(side * 0.5f, side * 0.62f), Size(side * 0.7f, side * 0.7f)) { blob(colours, colours.bright(2)) }
    }
}

private fun Modifier.towerBehind(
    state: PrizeUiState,
    board: TowerBoard,
    look: StageLook,
    context: Context,
): Modifier =
    drawBehind {
        towerNight(look.brush.colours, state.sceneSeconds)
        tower(look.brush.colours, state)
        visitors(look.brush, state, board, context)
    }
