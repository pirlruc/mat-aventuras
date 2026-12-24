package pt.mataventuras.app.ui.lesson

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import pt.mataventuras.app.R
import pt.mataventuras.app.ui.art.Confetti
import pt.mataventuras.app.ui.art.MASCOT_PICTURES
import pt.mataventuras.app.ui.parts.RoundButton
import pt.mataventuras.app.ui.text.phraseText
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.domain.play.TapResult
import pt.mataventuras.domain.text.Phrase

/** Way out and the path to the next prize. */
@Composable
internal fun LessonBar(
    completed: Int,
    every: Int,
    onLeave: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        RoundButton(R.drawable.ic_close, stringResource(R.string.lesson_exit), onLeave, Modifier.testTag("lesson-exit"))
        PrizePath(completed, every, Modifier.weight(1f))
    }
}

/** How far the child is from the prize at the end of the bar. */
@Composable
internal fun PrizePath(
    completed: Int,
    every: Int,
    modifier: Modifier = Modifier,
) {
    val done = prizeSteps(completed, every)
    val name = stringResource(R.string.prize_progress, done, every)
    val share by animateFloatAsState(done / every.toFloat(), label = "prize")
    Row(
        modifier.clearAndSetSemantics { contentDescription = name },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LinearProgressIndicator(
            progress = { share },
            modifier = Modifier.weight(1f).height(16.dp).clip(CircleShape),
            color = MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Icon(
            painterResource(R.drawable.ic_gift),
            contentDescription = null,
            modifier = Modifier.padding(start = 8.dp).size(36.dp),
            tint = MaterialTheme.colorScheme.tertiary,
        )
    }
}

/** Steps done of the current stretch. The bar is full at the prize itself. */
internal fun prizeSteps(
    completed: Int,
    every: Int,
): Int = if (completed > 0 && completed % every == 0) every else completed % every

/** The friend asks the question. Touching it repeats the question. */
@Composable
internal fun PromptBubble(
    prompt: Phrase,
    mascot: Mascot,
    onListen: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Image(painterResource(MASCOT_PICTURES.getValue(mascot)), contentDescription = null, Modifier.size(64.dp))
        Surface(
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
        ) {
            Row(Modifier.padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    phraseText(prompt),
                    Modifier.weight(1f).padding(vertical = 10.dp).testTag("prompt"),
                    style = MaterialTheme.typography.titleLarge,
                )
                RoundButton(
                    R.drawable.ic_listen,
                    stringResource(R.string.lesson_listen),
                    onListen,
                    Modifier.testTag("listen"),
                )
            }
        }
    }
}

/** Says on the screen whether the answer was right. */
@Composable
internal fun CueBanner(
    cue: Cue?,
    number: Int,
    modifier: Modifier = Modifier,
) {
    val last = remember { mutableStateOf(cue) }
    if (cue != null) last.value = cue
    val shown = last.value ?: return
    val right = shown.result == TapResult.SOLVED
    if (cue == shown && right) Confetti()
    AnimatedVisibility(
        visible = cue != null && cue.result != TapResult.STEP,
        modifier = modifier.padding(bottom = 12.dp),
        enter = scaleIn() + fadeIn(),
        exit = scaleOut() + fadeOut(),
    ) {
        val colours = MaterialTheme.colorScheme
        Surface(
            Modifier.testTag("cue").semantics { liveRegion = LiveRegionMode.Polite },
            shape = CircleShape,
            color = if (right) colours.secondary else colours.tertiary,
            contentColor = if (right) colours.onSecondary else colours.onTertiary,
            shadowElevation = 6.dp,
        ) {
            Row(
                Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(if (right) R.drawable.ic_check else R.drawable.ic_retry),
                    null,
                    Modifier.size(28.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(stringResource(cueLine(shown, number)), style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

/** Asks before a game is left, so that a stray touch does not end it. */
@Composable
internal fun LeaveDialog(
    onStay: () -> Unit,
    onLeave: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onStay,
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = { Text(stringResource(R.string.lesson_leave_ask), style = MaterialTheme.typography.headlineSmall) },
        confirmButton = {
            Button(onClick = onStay, modifier = Modifier.testTag("lesson-stay")) {
                Text(stringResource(R.string.lesson_stay))
            }
        },
        dismissButton = {
            TextButton(onClick = onLeave, modifier = Modifier.testTag("lesson-leave")) {
                Text(stringResource(R.string.lesson_leave))
            }
        },
    )
}
