package pt.mataventuras.app.prize

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.mataventuras.app.R
import pt.mataventuras.app.debugInstantWin
import pt.mataventuras.domain.prize.PrizeOutcome
import pt.mataventuras.domain.prize.PrizeSession
import pt.mataventuras.domain.prize.PrizeUiEvent
import pt.mataventuras.domain.prize.PrizeUiState

/** The rounds on the left and the stars on the right. */
@Composable
internal fun PrizeScore(
    state: PrizeUiState,
    colours: PrizePalette,
    onEvent: (PrizeUiEvent) -> Unit,
) {
    val rounds = stringResource(R.string.prize_round, state.round + 1, PrizeSession.ROUNDS)
    val line = MaterialTheme.colorScheme.onBackground
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(
            Modifier
                .size(104.dp, 32.dp)
                .testTag("prize-rounds")
                .semantics { contentDescription = rounds }
                .dotsBehind(colours, line, state.round),
        )
        if (debugInstantWin) DebugWinButton { onEvent(PrizeUiEvent.Win) }
        StarCount(state.stars, colours)
    }
}

/** How many stars the child has. */
@Composable
internal fun StarCount(
    stars: Int,
    colours: PrizePalette,
) {
    val name = stringResource(R.string.prize_stars, stars)
    Row(
        Modifier.testTag("prize-stars").clearAndSetSemantics { contentDescription = name },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Spacer(Modifier.size(32.dp).starBehind(colours))
        Text(
            stars.toString(),
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

/** One dot for each round. A finished round is a star and this round has a ring. */
internal fun DrawScope.roundDots(
    colours: PrizePalette,
    line: Color,
    round: Int,
) {
    val slot = size.width / PrizeSession.ROUNDS
    repeat(PrizeSession.ROUNDS) { index ->
        val at = Offset(slot * (index + 0.5f), size.height / 2)
        val radius = size.height * 0.3f
        when {
            index < round -> shape(starPath(at, size.height * 0.46f), colours.star, colours.outline, 3f)
            index == round -> {
                drawCircle(line, size.height * 0.42f, at, style = Stroke(size.height * 0.1f))
                drawCircle(colours.star, radius, at)
            }
            else -> drawCircle(line.copy(alpha = 0.5f), radius, at, style = Stroke(size.height * 0.08f))
        }
    }
}

/** The question. A tap says it again. Next to it is the pause button. */
@Composable
internal fun PrizeAskBar(
    state: PrizeUiState,
    look: StageLook,
    target: Dp,
    onHear: () -> Unit,
    onEvent: (PrizeUiEvent) -> Unit,
) {
    val context = LocalContext.current
    val ask = state.board.ask
    val hear = stringResource(R.string.prize_hear, context.prizeAsk(ask))
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            onClick = onHear,
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 2.dp,
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = target)
                    .testTag("prize-ask")
                    .semantics {
                        contentDescription = hear
                        liveRegion = LiveRegionMode.Polite
                    },
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painterResource(R.drawable.prize_ic_hear),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                if (hasPicture(ask)) {
                    Canvas(Modifier.weight(1f).height(target - 12.dp)) { askPicture(look.brush, ask) }
                } else {
                    AskWords(context.prizeAskShown(ask))
                }
            }
        }
        FilledTonalIconButton(
            onClick = { onEvent(PrizeUiEvent.Pause) },
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.size(target).testTag("prize-pause"),
        ) {
            Icon(painterResource(R.drawable.prize_ic_pause), stringResource(R.string.prize_pause), Modifier.size(36.dp))
        }
    }
}

/** A sum is short, so it is big. A sentence is smaller. */
@Composable
private fun RowScope.AskWords(words: String) {
    Text(
        words,
        modifier = Modifier.weight(1f).clearAndSetSemantics { },
        fontSize = if (words.length < 14) 30.sp else 19.sp,
        lineHeight = if (words.length < 14) 34.sp else 23.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}

/** The short message after a tap. A face says it too, so the words are not needed. */
@Composable
internal fun CueBubble(
    state: PrizeUiState,
    modifier: Modifier = Modifier,
) {
    val miss = state.cue.outcome == PrizeOutcome.MISS
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 4.dp,
        modifier =
            modifier
                .padding(8.dp)
                .alpha((state.cueLeft * 3f).coerceAtMost(1f))
                .testTag("prize-cue")
                .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painterResource(if (miss) R.drawable.prize_ic_think else R.drawable.prize_ic_smile),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(stringResource(cueText(state.cue.outcome)), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** 3, 2, 1 in a big circle over the field. */
@Composable
internal fun CountdownBadge(count: Int) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shadowElevation = 8.dp,
            modifier = Modifier.size(160.dp).testTag("prize-countdown"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(count.toString(), fontSize = 88.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

/** A star and confetti between two rounds. */
@Composable
internal fun RoundBadge(
    state: PrizeUiState,
    colours: PrizePalette,
) {
    Box(Modifier.fillMaxSize().testTag("prize-round-clear"), contentAlignment = Alignment.Center) {
        Spacer(Modifier.fillMaxSize().roundStarBehind(colours, state.cueLeft))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.align(Alignment.Center).padding(top = 160.dp),
        ) {
            Text(
                stringResource(R.string.prize_round_clear),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
    }
}

private fun Modifier.dotsBehind(
    colours: PrizePalette,
    line: Color,
    round: Int,
): Modifier = drawBehind { roundDots(colours, line, round) }

private fun Modifier.starBehind(colours: PrizePalette): Modifier =
    drawBehind { shape(starPath(size.center, size.width * 0.48f), colours.star, colours.outline, 3f) }

private fun Modifier.roundStarBehind(
    colours: PrizePalette,
    left: Float,
): Modifier =
    drawBehind {
        val middle = Offset(size.width / 2, size.height * 0.4f)
        val wide = size.minDimension
        burst(colours, middle, wide * 0.3f, left)
        shape(starPath(middle, wide * 0.22f), colours.star, colours.outline, wide * 0.012f)
        face(middle, wide * 0.2f, colours.outline)
    }
