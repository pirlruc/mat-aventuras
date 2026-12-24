package pt.mataventuras.app.ui.lesson

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.delay
import pt.mataventuras.app.R
import pt.mataventuras.app.speech.Speaker
import pt.mataventuras.app.ui.lesson.board.BoardView
import pt.mataventuras.app.ui.lesson.board.ChoiceBoard
import pt.mataventuras.app.ui.lesson.board.OrderBoard
import pt.mataventuras.app.ui.lesson.board.PairsBoard
import pt.mataventuras.app.ui.lesson.board.SceneView
import pt.mataventuras.app.ui.lesson.board.SortBoard
import pt.mataventuras.app.ui.lesson.board.SoupBoard
import pt.mataventuras.app.ui.lesson.board.SudokuBoard
import pt.mataventuras.app.ui.text.phrase
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.play.Face
import pt.mataventuras.domain.play.Play
import pt.mataventuras.domain.play.PlayLanguage
import pt.mataventuras.domain.play.Scene
import pt.mataventuras.domain.play.TapResult

/** What the lesson screen may ask for. */
internal class LessonActions(
    val onPrize: () -> Unit,
    val onLeave: () -> Unit,
)

/** One question after another. [quiet] is true while the win card covers the lesson. */
@Composable
internal fun LessonScreen(
    state: LessonState,
    profile: ChildProfile,
    speaker: Speaker,
    actions: LessonActions,
    modifier: Modifier = Modifier,
    quiet: Boolean = false,
) {
    var leaving by rememberSaveable { mutableStateOf(false) }
    val resources = LocalResources.current
    val listen = { speaker.say(resources.phrase(state.exercise.spoken)) }
    BackHandler { leaving = true }
    ReadAloud(state, speaker, quiet)
    AnswerEffects(state, speaker)
    val onPrize by rememberUpdatedState(actions.onPrize)
    LaunchedEffect(state.prize) {
        if (state.prize != PrizeStep.DUE) return@LaunchedEffect
        state.openPrize()
        onPrize()
    }
    Column(modifier.fillMaxSize().padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp)) {
        LessonBar(state.completed, profile.pace.every) { leaving = true }
        PromptBubble(state.exercise.prompt, profile.favouriteMascot, listen)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LessonBody(state, resources.playLanguage())
            CueBanner(state.cue, state.number, Modifier.align(Alignment.BottomCenter))
        }
    }
    if (leaving) LeaveDialog(onStay = { leaving = false }, onLeave = actions.onLeave)
}

/** Says each question once, and again when the child comes back to the app. */
@Composable
private fun ReadAloud(
    state: LessonState,
    speaker: Speaker,
    quiet: Boolean,
) {
    val resources = LocalResources.current
    val silent = quiet || state.prize != PrizeStep.NONE
    LifecycleStartEffect(state.number, silent) {
        if (!silent) speaker.queue(resources.phrase(state.exercise.spoken))
        onStopOrDispose { }
    }
}

/** Chime, voice, and the pause before the lesson goes on. */
@Composable
private fun AnswerEffects(
    state: LessonState,
    speaker: Speaker,
) {
    val resources = LocalResources.current
    val view = LocalView.current
    val chime = remember { AnswerCuePlayer.device() }
    DisposableEffect(chime) { onDispose { chime.release() } }
    LaunchedEffect(state.cue) {
        val cue = state.cue ?: return@LaunchedEffect
        chime.play(cue.result != TapResult.MISS) { view.performHapticFeedback(it) }
        if (cue.result == TapResult.STEP) return@LaunchedEffect
        speaker.say(resources.getString(cueLine(cue, state.number)))
        delay(if (cue.result == TapResult.SOLVED) RIGHT_MS else WRONG_MS)
        state.advance()
    }
}

/** Praise changes from question to question. */
internal fun cueLine(
    cue: Cue,
    number: Int,
): Int = if (cue.result == TapResult.SOLVED) PRAISE[number % PRAISE.size] else R.string.lesson_wrong

/** The picture and the answers, side by side on a wide screen. It scrolls when letters are very large. */
@Composable
private fun LessonBody(
    state: LessonState,
    language: PlayLanguage,
) {
    val scene = state.exercise.scene
    val share = sceneShare(scene)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight && share > 0f
        val height = maxHeight - SPACE * 2
        val width = maxWidth
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.Center) {
            if (wide) {
                val half = DpSize((width - SPACE) / 2, height.coerceAtLeast(LEAST_PLAY))
                Row(Modifier.padding(vertical = SPACE), Arrangement.spacedBy(SPACE), Alignment.CenterVertically) {
                    SceneView(scene, half, language, found = foundWords(state))
                    PlayBoard(state, half)
                }
            } else {
                Column(Modifier.padding(vertical = SPACE), Arrangement.spacedBy(SPACE)) {
                    val top = if (share == 0f) 0.dp else (height * share).coerceAtLeast(LEAST_SCENE)
                    if (share > 0f) SceneView(scene, DpSize(width, top), language, found = foundWords(state))
                    val rest: Dp = (height - top - SPACE).coerceAtLeast(LEAST_PLAY)
                    PlayBoard(state, DpSize(width, rest))
                }
            }
        }
    }
}

/** Words of a soup that have been found, to mark them in the list above it. */
private fun foundWords(state: LessonState): Set<Int> =
    if (state.exercise.play is Play.Soup) state.board.done else emptySet()

/** Part of the height that [scene] needs. */
internal fun sceneShare(scene: Scene): Float =
    when (scene) {
        is Scene.None -> 0f
        is Scene.Big -> if (scene.face is Face.Text || scene.face is Face.Number) 0.22f else 0.38f
        is Scene.Grid -> if (scene.cells.size == scene.columns) 0.2f else 0.42f
        is Scene.Coins, is Scene.Word -> 0.36f
        is Scene.Groups, is Scene.Search, is Scene.Cipher -> 0.42f
    }

@Composable
private fun PlayBoard(
    state: LessonState,
    area: DpSize,
) {
    val view = BoardView(state.board, state.next, state.hint, state::tap, state::trace, state::focus)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        when (val play = state.exercise.play) {
            is Play.Choice -> ChoiceBoard(play, view, area)
            is Play.Order -> OrderBoard(play, view, area)
            is Play.Sort -> SortBoard(play, view, area)
            is Play.Sudoku -> SudokuBoard(play, view, area)
            is Play.Soup -> SoupBoard(play, view, area)
            is Play.Pairs -> PairsBoard(play, view, area)
        }
    }
}

private val PRAISE = listOf(R.string.lesson_right, R.string.lesson_right_2, R.string.lesson_right_3)
private val SPACE = 8.dp
private val LEAST_SCENE = 96.dp
private val LEAST_PLAY = 220.dp
private const val RIGHT_MS = 1_300L
private const val WRONG_MS = 1_000L
