package pt.mataventuras.app.ui.lesson.board

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import pt.mataventuras.domain.play.Play

/**
 * Letters or numbers to search. The child draws a line over a word, or taps its
 * first and last letters. A lone cell takes one tap.
 */
@Composable
internal fun SoupBoard(
    play: Play.Soup,
    view: BoardView,
    area: DpSize,
    modifier: Modifier = Modifier,
) {
    val words = play.paths.any { it.size > 1 }
    val plan = planCells(play.cells.size, area, columns = play.columns, gap = if (words) 0.dp else 6.dp)
    var line by remember(play) { mutableStateOf<List<Int>>(emptyList()) }
    val trace by rememberUpdatedState(view.onTrace)
    val found = play.foundCells(view.board)
    val goals = view.next?.let { play.nextPath(view.board) }.orEmpty()
    val tap: (Int) -> Unit = { cell ->
        val from = line.singleOrNull()
        when {
            !words -> view.onTap(cell)
            from == null || from == cell -> line = if (from == cell) emptyList() else listOf(cell)
            else -> {
                line = emptyList()
                view.onTrace(play.line(from, cell))
            }
        }
    }
    val drag =
        Modifier.pointerInput(play, plan) {
            val at = { spot: Offset -> cellAt(spot, size.width / play.columns.toFloat(), play.columns) }
            var from = 0
            detectDragGestures(
                // The first letter is where the finger came down, not where it was noticed.
                onDragStart = { down, _, _ ->
                    from = at(down.position)
                    line = listOf(from)
                },
                onDragEnd = {
                    trace(line)
                    line = emptyList()
                },
                onDragCancel = { line = emptyList() },
                shouldAwaitTouchSlop = { true },
                orientationLock = null,
            ) { change, _ ->
                change.consume()
                line = play.line(from, at(change.position)).ifEmpty { line }
            }
        }
    Box(modifier) {
        val colours = MaterialTheme.colorScheme
        val board = DpSize(plan.cell.width * play.columns, plan.cell.height * play.columns)
        if (words) {
            Canvas(Modifier.size(board)) {
                view.board.done.forEach { drawTrace(play.paths[it], play.columns, colours.secondaryContainer) }
                drawTrace(line, play.columns, colours.primaryContainer)
            }
        }
        EvenGrid(plan, if (words) drag else Modifier) { cell ->
            val tag = Modifier.testTag(if (cell in goals.ends()) soupTag(goals, cell) else answerTag(false))
            if (words) {
                Surface({ tap(cell) }, tag, color = letterFill(view, goals, cell), contentColor = colours.onSurface) {
                    FaceView(play.cells[cell])
                }
            } else {
                AnswerCard(play.cells[cell], { tap(cell) }, tag, lookIn(view, found, cell))
            }
        }
    }
}

private fun List<Int>.ends(): Set<Int> = setOfNotNull(firstOrNull(), lastOrNull())

/** The first cell of the next word is the right tap; its last cell ends the line. */
private fun soupTag(
    goal: List<Int>,
    cell: Int,
): String =
    if (cell == goal.first()) {
        answerTag(true)
    } else if (debugAnswerTags) {
        "soup-end"
    } else {
        answerTag(false)
    }

@Composable
@ReadOnlyComposable
private fun letterFill(
    view: BoardView,
    goal: List<Int>,
    cell: Int,
): Color = if (view.hint && cell in goal.ends()) MaterialTheme.colorScheme.tertiaryContainer else Color.Transparent

private fun lookIn(
    view: BoardView,
    found: Set<Int>,
    cell: Int,
): CardLook = if (cell in found) CardLook.RIGHT else view.lookOf(cell)

/** The cell under [spot]. A finger outside the board counts as the nearest cell. */
internal fun cellAt(
    spot: Offset,
    side: Float,
    columns: Int,
): Int {
    val column = (spot.x / side).toInt().coerceIn(0, columns - 1)
    val row = (spot.y / side).toInt().coerceIn(0, columns - 1)
    return row * columns + column
}

private fun DrawScope.drawTrace(
    path: List<Int>,
    columns: Int,
    colour: Color,
) {
    if (path.isEmpty()) return
    val side = size.width / columns
    val centre = { cell: Int -> Offset((cell % columns + 0.5f) * side, (cell / columns + 0.5f) * side) }
    drawLine(colour, centre(path.first()), centre(path.last()), side * 0.8f, StrokeCap.Round)
}
