package pt.mataventuras.app.ui.lesson.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Space between two cells unless the caller says otherwise. */
internal val CELL_GAP: Dp = 10.dp

/** How [count] cells are laid out: [columns] in a row and the room for each one. */
internal data class CellPlan(
    val count: Int,
    val columns: Int,
    val cell: DpSize,
    val gap: Dp = CELL_GAP,
) {
    /** Number of rows. The last one may be shorter. */
    val rows: Int get() = (count + columns - 1) / columns
}

/**
 * The largest cells that fit [count] of them in [area], in the squarest of the
 * layouts that allow them. [ratio] is the width of
 * a cell over its height. [columns] fixes the row length.
 */
internal fun planCells(
    count: Int,
    area: DpSize,
    ratio: Float = 1f,
    columns: Int? = null,
    gap: Dp = CELL_GAP,
): CellPlan {
    val choices = if (columns == null) 1..count else columns..columns
    return choices
        .map { CellPlan(count, it, cellFor(count, it, area, ratio, gap), gap) }
        .maxWith(compareBy({ it.cell.width }, { -abs(it.columns - it.rows) }))
}

private fun cellFor(
    count: Int,
    columns: Int,
    area: DpSize,
    ratio: Float,
    gap: Dp,
): DpSize {
    val rows = (count + columns - 1) / columns
    val wide = (area.width - gap * (columns - 1)) / columns
    val high = (area.height - gap * (rows - 1)) / rows
    val height = minOf(wide / ratio, high).coerceIn(LEAST, MOST)
    return DpSize(minOf(height * ratio, wide), height)
}

/** Cells in centred rows. */
@Composable
internal fun EvenGrid(
    plan: CellPlan,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(plan.gap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        List(plan.count) { it }.chunked(plan.columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(plan.gap)) {
                row.forEach { index ->
                    Box(Modifier.size(plan.cell), contentAlignment = Alignment.Center) { content(index) }
                }
            }
        }
    }
}

private val LEAST = 28.dp
private val MOST = 168.dp
