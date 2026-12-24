package pt.mataventuras.app.ui.parent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import pt.mataventuras.app.R
import pt.mataventuras.app.ui.text.BAND_NAMES
import pt.mataventuras.app.ui.text.SKILL_NAMES
import pt.mataventuras.app.ui.text.TOPIC_NAMES
import pt.mataventuras.domain.parent.MasteryBand
import pt.mataventuras.domain.parent.MasteryCell
import pt.mataventuras.domain.parent.ParentSummary
import pt.mataventuras.domain.parent.masteryGrid

/** How one child is doing. */
@Composable
internal fun ProgressReport(
    summary: ParentSummary,
    modifier: Modifier = Modifier,
) {
    Column(modifier, Arrangement.spacedBy(12.dp)) {
        Figure(stringResource(R.string.parent_accuracy), "${percent(summary.accuracy)} %")
        LinearProgressIndicator(progress = { summary.accuracy.toFloat() }, Modifier.fillMaxWidth().height(12.dp))
        Figure(stringResource(R.string.parent_right_wrong), "${summary.hits} / ${summary.misses}")
        Figure(stringResource(R.string.parent_time), duration(summary.totalTimeMs))
        Heading(R.string.parent_needs_work)
        if (summary.needsWork.isEmpty()) Text(stringResource(R.string.parent_needs_none))
        summary.needsWork.forEach { Text("• " + stringResource(SKILL_NAMES.getValue(it))) }
        Heading(R.string.parent_mastery)
        masteryGrid(summary).groupBy { it.topic }.forEach { (topic, cells) ->
            Text(stringResource(TOPIC_NAMES.getValue(topic)), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                cells.forEach { MasteryCard(it) }
            }
        }
        summary.byModule.forEach { row ->
            Text(
                stringResource(
                    R.string.parent_skill_line,
                    stringResource(SKILL_NAMES.getValue(row.module)),
                    percent(row.accuracy),
                    row.hits,
                    duration(row.timeMs),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun Heading(text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Figure(
    title: String,
    value: String,
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

/** The band is written as well as coloured. */
@Composable
private fun MasteryCard(cell: MasteryCell) {
    val colours = MaterialTheme.colorScheme
    val fill =
        when (cell.band) {
            MasteryBand.BELOW_50 -> colours.errorContainer
            MasteryBand.FROM_50_TO_79 -> colours.tertiaryContainer
            MasteryBand.FROM_80 -> colours.secondaryContainer
        }
    Surface(shape = MaterialTheme.shapes.small, color = fill, contentColor = colours.onSurface) {
        Column(Modifier.widthIn(min = 120.dp).padding(10.dp)) {
            Text(stringResource(SKILL_NAMES.getValue(cell.module)), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(BAND_NAMES.getValue(cell.band)), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
@ReadOnlyComposable
private fun duration(ms: Long): String =
    stringResource(R.string.parent_duration, (ms / 60_000).toInt(), (ms / 1_000 % 60).toInt())

private fun percent(share: Double): Int = (share * 100).toInt()
