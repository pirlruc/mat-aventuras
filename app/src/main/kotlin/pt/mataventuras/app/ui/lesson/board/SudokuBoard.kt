package pt.mataventuras.app.ui.lesson.board

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import pt.mataventuras.app.R
import pt.mataventuras.domain.play.Play

/** A small sudoku over the symbols to fill it with. */
@Composable
internal fun SudokuBoard(
    play: Play.Sudoku,
    view: BoardView,
    area: DpSize,
    modifier: Modifier = Modifier,
) {
    Column(modifier, Arrangement.spacedBy(CELL_GAP), Alignment.CenterHorizontally) {
        val grid = DpSize(area.width, area.height * 0.7f)
        EvenGrid(planCells(play.size * play.size, grid, columns = play.size, gap = 3.dp)) { SudokuCell(play, view, it) }
        val pad = DpSize(area.width, area.height * 0.26f)
        EvenGrid(planCells(play.size, pad, columns = play.size)) { index ->
            AnswerCard(
                play.symbols[index],
                { view.onTap(index) },
                Modifier.testTag(view.tagOf(index)),
                view.lookOf(index),
            )
        }
    }
}

@Composable
private fun SudokuCell(
    play: Play.Sudoku,
    view: BoardView,
    cell: Int,
) {
    val colours = MaterialTheme.colorScheme
    val resources = LocalResources.current
    val shown = play.shown(view.board, cell)
    val focused = view.next != null && cell == view.board.focus
    val place = resources.getString(R.string.lesson_cell, cell / play.size + 1, cell % play.size + 1)
    val name = shown?.let { "$place, ${resources.faceName(it)}" } ?: place
    val fill =
        when {
            focused -> colours.primaryContainer
            boxOf(cell, play.size) % 2 == 0 -> colours.surface
            else -> colours.surfaceVariant
        }
    val choose = { view.onFocus(cell) }
    Surface(
        onClick = choose,
        modifier =
            Modifier.fillMaxSize().testTag("sudoku-cell").clearAndSetSemantics {
                contentDescription = name
                selected = focused
                onClick {
                    choose()
                    true
                }
            },
        shape = MaterialTheme.shapes.extraSmall,
        color = fill,
        contentColor = if (cell in play.blanks) colours.primary else colours.onSurface,
        border = BorderStroke(if (focused) 3.dp else 1.dp, if (focused) colours.primary else colours.outline),
    ) {
        FaceView(shown ?: BLANK)
    }
}

/** Number of the box that holds [cell]. Neighbours differ by one, so shades alternate. */
internal fun boxOf(
    cell: Int,
    size: Int,
): Int {
    val columns = if (size == 6) 3 else 2
    return cell / size / 2 + cell % size / columns
}
