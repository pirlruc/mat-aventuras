package pt.mataventuras.app.prize

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp as mix
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PrizeDirection
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizeUiState
import pt.mataventuras.domain.prize.SnakeBoard
import pt.mataventuras.domain.prize.SnakeCell

/**
 * Ages 6–8. A garden with a hedge. A swipe steers the snake too.
 */
@Composable
internal fun SnakeStage(
    state: PrizeUiState,
    board: SnakeBoard,
    look: StageLook,
    onMove: (PrizeMove) -> Unit,
) {
    val garden = LocalContext.current.gardenLine(board)
    Spacer(
        Modifier
            .fillMaxSize()
            .testTag("prize-garden")
            .semantics { contentDescription = garden }
            .pointerInput(onMove) {
                var way = Offset.Zero
                detectDragGestures(onDragStart = { way = Offset.Zero }) { change, step ->
                    change.consume()
                    way += step
                    swipeDirection(way, 24.dp.toPx())?.let {
                        way = Offset.Zero
                        onMove(PrizeMove.Steer(it))
                    }
                }
            }.gardenBehind(state, board, look),
    )
}

/** Four arrows, placed as on a keyboard. */
@Composable
internal fun SnakeArrows(onMove: (PrizeMove) -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SteerButton(PrizeDirection.UP, onMove, Modifier)
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            SteerButton(PrizeDirection.LEFT, onMove, Modifier)
            SteerButton(PrizeDirection.DOWN, onMove, Modifier)
            SteerButton(PrizeDirection.RIGHT, onMove, Modifier)
        }
    }
}

/** The squares of the garden on the field. The hedge takes half a square on each side. */
internal class GardenGrid(
    field: Size,
) {
    val cell: Float = minOf(field.width / (SnakeBoard.COLUMNS + 1), field.height / (SnakeBoard.ROWS + 1))
    val origin: Offset =
        Offset((field.width - cell * SnakeBoard.COLUMNS) / 2, (field.height - cell * SnakeBoard.ROWS) / 2)

    fun middle(square: SnakeCell): Offset = origin + Offset((square.column + 0.5f) * cell, (square.row + 0.5f) * cell)
}

/**
 * The line of the snake from the head. The two ends slide and the middle follows the
 * squares, so a bend keeps its corner. The slide ends early, so the head is at the
 * apple when the bite counts.
 */
internal fun snakeLine(
    board: SnakeBoard,
    grid: GardenGrid,
): List<Offset> {
    val places = board.body.map(grid::middle)
    val way = (board.stride * 2f).coerceAtMost(1f)
    val head = lerp(places[1], places[0], way)
    val tail = lerp(places[places.lastIndex], places[places.lastIndex - 1], way)
    return listOf(head) + places.subList(1, places.lastIndex) + tail
}

/** Grass, hedge, flowers, apples, and the snake. */
internal fun DrawScope.garden(
    brush: PrizeBrush,
    state: PrizeUiState,
    board: SnakeBoard,
) {
    val colours = brush.colours
    val grid = GardenGrid(size)
    grass(colours, grid)
    board.apples.forEach { (index, square) ->
        apple(brush, grid.middle(square), grid.cell, board.round.options[index])
    }
    snake(colours, snakeLine(board, grid), grid.cell, board.heading, state.sceneSeconds)
    burst(colours, grid.middle(board.body.first()), grid.cell * 0.9f, state.hitOn(state.cue.item))
}

private fun DrawScope.grass(
    colours: PrizePalette,
    grid: GardenGrid,
) {
    val scene = colours.scenes.getValue(ComposePrize.SNAKE)
    drawRect(scene.near)
    repeat(60) { leaf ->
        val x = size.width * ((leaf * 0.7549f) % 1f)
        val y = size.height * ((leaf * 0.5698f) % 1f)
        drawCircle(colours.leafDark.copy(alpha = 0.55f), grid.cell * 0.4f, Offset(x, y))
        drawCircle(
            colours.leaf.copy(alpha = 0.5f),
            grid.cell * 0.22f,
            Offset(x + grid.cell * 0.2f, y - grid.cell * 0.1f),
        )
    }
    val whole = Size(grid.cell * SnakeBoard.COLUMNS, grid.cell * SnakeBoard.ROWS)
    drawRoundRect(scene.top, grid.origin, whole, CornerRadius(grid.cell * 0.25f))
    repeat(SnakeBoard.COLUMNS * SnakeBoard.ROWS) { index ->
        val square = SnakeCell(index % SnakeBoard.COLUMNS, index / SnakeBoard.COLUMNS)
        if ((square.column + square.row) % 2 == 0) {
            val at = grid.middle(square) - Offset(grid.cell / 2, grid.cell / 2)
            drawRoundRect(scene.far, at, Size(grid.cell, grid.cell), CornerRadius(grid.cell * 0.2f))
        }
    }
    repeat(8) { flower ->
        val x = if (flower % 2 == 0) grid.origin.x * 0.5f else size.width - grid.origin.x * 0.5f
        val place = Offset(x, size.height * (0.08f + flower * 0.12f))
        repeat(5) { drawCircle(colours.bright(flower), grid.cell * 0.09f, around(place, grid.cell * 0.11f, it / 5f)) }
        drawCircle(colours.light, grid.cell * 0.08f, place)
    }
}

private fun DrawScope.apple(
    brush: PrizeBrush,
    centre: Offset,
    cell: Float,
    text: String,
) {
    val colours = brush.colours
    drawOval(
        Color.Black.copy(alpha = 0.16f),
        centre + Offset(-cell * 0.36f, cell * 0.28f),
        Size(
            cell * 0.72f,
            cell * 0.2f,
        ),
    )
    drawLine(
        colours.woodDark,
        centre - Offset(0f, cell * 0.3f),
        centre + Offset(cell * 0.06f, -cell * 0.5f),
        cell * 0.07f,
        StrokeCap.Round,
    )
    drawOval(colours.leaf, centre + Offset(cell * 0.06f, -cell * 0.52f), Size(cell * 0.24f, cell * 0.13f))
    drawCircle(colours.bright(0), cell * 0.29f, centre + Offset(-cell * 0.14f, 0f))
    drawCircle(colours.bright(0), cell * 0.29f, centre + Offset(cell * 0.14f, 0f))
    drawCircle(colours.tag, cell * 0.27f, centre + Offset(0f, cell * 0.02f))
    write(brush, text, centre + Offset(0f, cell * 0.02f), cell * 0.36f)
}

/** The snake along [line]. The head comes first. */
internal fun DrawScope.snake(
    colours: PrizePalette,
    line: List<Offset>,
    cell: Float,
    heading: PrizeDirection,
    seconds: Float,
) {
    val path = Path()
    line.forEachIndexed { index, at -> if (index == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y) }
    val skin = colours.bright(4)
    path.let {
        drawPath(it, colours.outline, style = Stroke(cell * 0.7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(it, skin, style = Stroke(cell * 0.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(it, lighter(skin), style = Stroke(cell * 0.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    line.drop(1).dropLast(1).forEach { drawCircle(colours.star, cell * 0.1f, it) }
    val head = line.first()
    val ahead = Offset(heading.dx.toFloat(), heading.dy.toFloat())
    val side = Offset(-ahead.y, ahead.x)
    if (sin(seconds * 3f) > 0f) {
        val lip = head + ahead * (cell * 0.4f)
        drawLine(colours.bright(0), lip, lip + ahead * (cell * 0.24f), cell * 0.07f, StrokeCap.Round)
    }
    drawCircle(colours.outline, cell * 0.44f, head)
    drawCircle(skin, cell * 0.39f, head)
    listOf(-1f, 1f).forEach {
        val eye = head + ahead * (cell * 0.12f) + side * (it * cell * 0.18f)
        drawCircle(Color.White, cell * 0.13f, eye)
        drawCircle(colours.outline, cell * 0.07f, eye + ahead * (cell * 0.04f))
        drawCircle(
            mix(skin, colours.bright(5), 0.7f),
            cell * 0.06f,
            head - ahead * (cell * 0.12f) + side * (it * cell * 0.24f),
        )
    }
}

/** The picture on the card: the snake in a bend. */
internal fun DrawScope.snakeHero(
    brush: PrizeBrush,
    seconds: Float,
) {
    val cell = size.minDimension * 0.34f
    val middle = Offset(size.width / 2, size.height / 2)
    val line =
        listOf(0.7f to -0.5f, -0.2f to -0.5f, -1f to -0.5f, -1f to 0.5f, 0f to 0.5f, 1f to 0.5f)
            .map { (x, y) -> middle + Offset(x * cell, y * cell + cell * 0.1f) }
    snake(brush.colours, line, cell, PrizeDirection.RIGHT, seconds)
    apple(brush, middle + Offset(cell * 1.75f, -cell * 0.4f), cell, HERO_NUMBER.toString())
}

/** The number on the apple of the card. */
private const val HERO_NUMBER: Int = 7

private fun Modifier.gardenBehind(
    state: PrizeUiState,
    board: SnakeBoard,
    look: StageLook,
): Modifier = drawBehind { garden(look.brush, state, board) }
