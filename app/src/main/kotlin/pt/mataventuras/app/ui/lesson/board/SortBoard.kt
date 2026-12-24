package pt.mataventuras.app.ui.lesson.board

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import pt.mataventuras.app.R
import pt.mataventuras.domain.play.Face
import pt.mataventuras.domain.play.Play

/** Things to put in baskets. The child taps a basket or drags the thing to it. */
@Composable
internal fun SortBoard(
    play: Play.Sort,
    view: BoardView,
    area: DpSize,
    modifier: Modifier = Modifier,
) {
    val places = remember(play) { mutableStateMapOf<Int, Rect>() }
    val drop by rememberUpdatedState { at: Offset -> places.entries.firstOrNull { at in it.value }?.key }
    val tap by rememberUpdatedState(view.onTap)
    Column(modifier, Arrangement.spacedBy(CELL_GAP), Alignment.CenterHorizontally) {
        val item = play.items.getOrNull(view.board.focus)
        Box(Modifier.size(area.height * 0.34f).zIndex(1f)) {
            if (item != null) InHand(item, view.board.focus) { at -> drop(at)?.let(tap) }
        }
        Text(
            stringResource(
                R.string.lesson_item,
                view.board.done.size
                    .coerceAtMost(play.items.size - 1) + 1,
                play.items.size,
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        val room = DpSize(area.width, area.height * 0.5f)
        EvenGrid(planCells(play.baskets.size, room, columns = play.baskets.size)) { index ->
            Column(Modifier.onGloballyPositioned { places[index] = it.boundsInRoot() }) {
                Box(Modifier.weight(1f)) {
                    AnswerCard(
                        play.baskets[index],
                        { view.onTap(index) },
                        Modifier.testTag(view.tagOf(index)),
                        view.lookOf(index),
                    )
                }
                Sorted(play, view, index)
            }
        }
    }
}

/** The thing to sort. [onDrop] gets the place of its centre on the screen. */
@Composable
private fun InHand(
    item: Face,
    turn: Int,
    onDrop: (Offset) -> Unit,
) {
    var moved by remember(turn) { mutableStateOf(Offset.Zero) }
    var home by remember(turn) { mutableStateOf(Rect.Zero) }
    Box(
        Modifier
            .onGloballyPositioned { home = it.boundsInRoot() }
            .offset { moved.round() }
            .testTag("sort-item")
            .pointerInput(turn) {
                detectDragGestures(
                    onDragEnd = {
                        val at = home.center + moved
                        moved = Offset.Zero
                        onDrop(at)
                    },
                    onDragCancel = { moved = Offset.Zero },
                ) { change, step ->
                    change.consume()
                    moved += step
                }
            },
    ) {
        Tile(focus = true) { FaceView(item) }
    }
}

/** The things already in basket [index], small, under its card. */
@Composable
private fun Sorted(
    play: Play.Sort,
    view: BoardView,
    index: Int,
) {
    Row(Modifier.fillMaxWidth().height(28.dp), Arrangement.Center) {
        view.board.done.filter { play.home[it] == index }.forEach { item ->
            Box(Modifier.weight(1f, fill = false).size(26.dp)) { FaceView(play.items[item]) }
        }
    }
}
