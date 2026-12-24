package pt.mataventuras.app.ui.lesson.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import pt.mataventuras.app.R
import pt.mataventuras.domain.play.Face
import pt.mataventuras.domain.play.Play

/** One right answer among some cards. */
@Composable
internal fun ChoiceBoard(
    play: Play.Choice,
    view: BoardView,
    area: DpSize,
    modifier: Modifier = Modifier,
) {
    EvenGrid(planCells(play.options.size, area, faceRatio(play.options).coerceIn(1f, 2.4f)), modifier) { index ->
        val look =
            when {
                index in view.board.done -> CardLook.WRONG
                view.next == null && index == play.answer -> CardLook.RIGHT
                else -> view.lookOf(index)
            }
        AnswerCard(play.options[index], { view.onTap(index) }, Modifier.testTag(view.tagOf(index)), look)
    }
}

/** Cards to tap in order. The chosen ones go up to the row of places. */
@Composable
internal fun OrderBoard(
    play: Play.Order,
    view: BoardView,
    area: DpSize,
    modifier: Modifier = Modifier,
) {
    val count = play.tiles.size
    val done = view.board.done
    Column(modifier, Arrangement.spacedBy(CELL_GAP), Alignment.CenterHorizontally) {
        EvenGrid(planCells(count, DpSize(area.width, area.height * 0.34f), columns = count, gap = 6.dp)) { index ->
            Tile(focus = index == done.size, done = index < done.size) {
                if (index < done.size) FaceView(play.order[index], Modifier.padding(4.dp))
            }
        }
        EvenGrid(planCells(count, DpSize(area.width, area.height * 0.62f))) { index ->
            if (index in done) return@EvenGrid
            AnswerCard(
                play.tiles[index],
                { view.onTap(index) },
                Modifier.testTag(view.tagOf(index)),
                view.lookOf(index),
            )
        }
    }
}

/** Cards to turn over two at a time. */
@Composable
internal fun PairsBoard(
    play: Play.Pairs,
    view: BoardView,
    area: DpSize,
    modifier: Modifier = Modifier,
) {
    val plan = planCells(play.cards.size, area)
    EvenGrid(plan, modifier) { index ->
        val tag = Modifier.testTag(view.tagOf(index))
        when (index) {
            in view.board.done ->
                AnswerCard(play.cards[index], { view.onTap(index) }, tag.alpha(FOUND), CardLook.RIGHT)
            in view.board.open -> AnswerCard(play.cards[index], { view.onTap(index) }, tag, CardLook.FOCUS)
            else ->
                CardBack(stringResource(R.string.lesson_cell, index.row(plan), index.column(plan)), view.tagOf(index)) {
                    view.onTap(index)
                }
        }
    }
}

private fun Int.row(plan: CellPlan): Int = this / plan.columns + 1

private fun Int.column(plan: CellPlan): Int = this % plan.columns + 1

@Composable
private fun CardBack(
    name: String,
    tag: String,
    onTap: () -> Unit,
) {
    Surface(
        onClick = onTap,
        modifier = Modifier.testTag(tag).semantics { contentDescription = name },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 3.dp,
    ) {
        androidx.compose.material3.Icon(
            painterResource(R.drawable.ic_star),
            contentDescription = null,
            modifier = Modifier.padding(14.dp).size(MOST_STAR),
        )
    }
}

private val MOST_STAR = 160.dp
private const val FOUND = 0.6f

/** The empty face of a cell without a symbol. */
internal val BLANK: Face = Face.Text(" ")
