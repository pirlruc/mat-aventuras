package pt.mataventuras.app.prize

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.mataventuras.app.debugInstantWin
import pt.mataventuras.app.ui.animatorDurationScale
import pt.mataventuras.app.ui.lesson.AnswerCuePlayer
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PrizeOutcome
import pt.mataventuras.domain.prize.PrizePhase
import pt.mataventuras.domain.prize.PrizeSession
import pt.mataventuras.domain.prize.PrizeUiEvent
import pt.mataventuras.domain.prize.PrizeUiState

/**
 * One Compose prize: the intro card, 3-2-1, three rounds, and the win card.
 * All rules are in [session]. This function draws its state and sends events.
 */
@Composable
internal fun PrizeScreen(
    session: PrizeSession,
    calls: PrizeCallbacks,
) {
    val state by session.state.collectAsStateWithLifecycle()
    val palette = prizePalette()
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val brush = remember(palette, measurer) { PrizeBrush(palette, measurer) }
    val card = remember(brush) { CardLook(session.prize, brush, targetFor(session.prize)) }
    PrizeHeart(session)
    PrizeVoice(session.prize, state, calls)
    PrizeCues(state)
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { session.onEvent(PrizeUiEvent.Pause) }
    BackHandler(enabled = isRunning(state.phase)) { session.onEvent(PrizeUiEvent.Pause) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (state.phase) {
            PrizePhase.INTRO -> PrizeIntroCard(state, card, calls.onExit, session::onEvent)
            PrizePhase.PAUSED -> PrizePauseCard(state, card, calls.onExit, session::onEvent)
            PrizePhase.WON -> PrizeWinCard(state, card, calls.onFinished)
            else -> PrizePlay(state, card, calls.speak, session::onEvent)
        }
    }
}

/** True while the field is on the screen. */
internal fun isRunning(phase: PrizePhase): Boolean =
    phase == PrizePhase.COUNTDOWN || phase == PrizePhase.PLAYING || phase == PrizePhase.ROUND_CLEAR

/** The smallest button for the age of [prize]. */
internal fun targetFor(prize: ComposePrize): Dp =
    if (ageFor(prize) == AgeBand.THREE_TO_FIVE) YOUNG_TARGET else OLDER_TARGET

/**
 * True when things should move slowly: the system animations are off, or a screen
 * reader needs time to find them.
 */
internal fun calmGame(context: Context): Boolean {
    val reader = context.getSystemService(AccessibilityManager::class.java)
    return animatorDurationScale(context.contentResolver) == 0f || reader?.isTouchExplorationEnabled == true
}

/** Sends the time of each frame to the game. */
@Composable
private fun PrizeHeart(session: PrizeSession) {
    LaunchedEffect(session) {
        var last = 0L
        while (true) {
            withInfiniteAnimationFrameMillis { now ->
                if (last > 0L) session.onEvent(PrizeUiEvent.Tick(now - last))
                last = now
            }
        }
    }
}

/** Says each new line and tells the host about the start and the win. */
@Composable
private fun PrizeVoice(
    prize: ComposePrize,
    state: PrizeUiState,
    calls: PrizeCallbacks,
) {
    val line = LocalContext.current.prizeLine(prize, state)
    LaunchedEffect(line, state.misses) { if (line.isNotEmpty()) calls.speak(line) }
    LaunchedEffect(state.phase) {
        when (state.phase) {
            PrizePhase.PLAYING -> calls.onPlay()
            PrizePhase.WON -> calls.onWon()
            else -> Unit
        }
    }
}

/** The sound and the vibration of each cue. */
@Composable
private fun PrizeCues(state: PrizeUiState) {
    val view = LocalView.current
    val player = remember { AnswerCuePlayer.device() }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(state.cue.serial) {
        if (state.cue.serial > 0) {
            player.play(state.cue.outcome != PrizeOutcome.MISS, gentle = true) { view.performHapticFeedback(it) }
        }
    }
}

/** True when the buttons go next to the field and not under it. */
internal fun sideBySide(
    width: Dp,
    height: Dp,
): Boolean = width > height

@Composable
private fun PrizePlay(
    state: PrizeUiState,
    card: CardLook,
    speak: (String) -> Unit,
    onEvent: (PrizeUiEvent) -> Unit,
) {
    val context = LocalContext.current
    val look = StageLook(card.brush, YOUNG_TARGET)
    val hear = { speak(context.prizeAsk(state.board.ask)) }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
        if (sideBySide(maxWidth, maxHeight)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.width(300.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrizeScore(state, card.brush.colours)
                    PrizeAskBar(state, look, card.target, hear, onEvent)
                    Spacer(Modifier.weight(1f))
                    PrizeControls(state, look, onEvent)
                }
                PrizeField(state, card, Modifier.weight(1f).fillMaxHeight(), onEvent)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrizeScore(state, card.brush.colours)
                PrizeAskBar(state, look, card.target, hear, onEvent)
                PrizeField(state, card, Modifier.weight(1f).fillMaxWidth(), onEvent)
                PrizeControls(state, look, onEvent)
            }
        }
    }
}

@Composable
private fun PrizeField(
    state: PrizeUiState,
    card: CardLook,
    modifier: Modifier,
    onEvent: (PrizeUiEvent) -> Unit,
) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(28.dp)).testTag("prize-field")) {
        PrizeStage(state, StageLook(card.brush, thingSize(maxWidth)), onEvent)
        if (state.phase == PrizePhase.COUNTDOWN) CountdownBadge(state.countdown)
        if (state.phase == PrizePhase.ROUND_CLEAR) RoundBadge(state, card.brush.colours)
        if (state.phase == PrizePhase.PLAYING && state.cueLeft > 0f) {
            CueBubble(state, Modifier.align(Alignment.TopCenter))
        }
        if (debugInstantWin) {
            Box(Modifier.align(Alignment.BottomStart)) { DebugWinButton { onEvent(PrizeUiEvent.Win) } }
        }
    }
}
