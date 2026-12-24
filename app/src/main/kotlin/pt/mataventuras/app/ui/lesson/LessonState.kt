package pt.mataventuras.app.ui.lesson

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import pt.mataventuras.app.ui.lesson.board.BoardView
import pt.mataventuras.domain.model.PrizePace
import pt.mataventuras.domain.play.Exercise
import pt.mataventuras.domain.play.Play
import pt.mataventuras.domain.play.SessionDirector
import pt.mataventuras.domain.play.TapResult
import pt.mataventuras.domain.play.Tapped
import pt.mataventuras.domain.progress.RewardsEngine

/** What the last answer did. [serial] makes two equal results two events. */
internal data class Cue(
    val result: TapResult,
    val serial: Int,
)

/** Where the prize is. */
internal enum class PrizeStep {
    /** Not yet. */
    NONE,

    /** Earned. The screen opens it. */
    DUE,

    /** On the screen. The lesson keeps quiet. */
    OPEN,
}

/**
 * One lesson. The screen draws it and sends taps; every decision is here, so it
 * survives a rotation and tests need no screen.
 */
internal class LessonState(
    private val director: SessionDirector,
    private val ledger: LessonLedger,
    private val pace: PrizePace,
    private val scope: CoroutineScope,
    private val rewards: RewardsEngine = RewardsEngine(),
) {
    /** The question on the screen. */
    var exercise: Exercise by mutableStateOf(director.next())
        private set

    /** What the child has done of it. */
    var board by mutableStateOf(exercise.play.start())
        private set

    /** Number of the question, from 1. */
    var number by mutableIntStateOf(1)
        private set

    /** Result of the last answer, until the screen has shown it. */
    var cue: Cue? by mutableStateOf(null)
        private set

    /** Where the prize is. */
    var prize by mutableStateOf(PrizeStep.NONE)
        private set

    /** Questions solved on this profile, which count towards the prize. */
    var completed by mutableIntStateOf(pace.completed)
        private set

    /** True when the child has missed enough to be shown the way. */
    val hint: Boolean get() = misses >= HINT_AFTER

    /** A right tap, or null once the question is solved. */
    val next: Int? get() = if (finished) null else exercise.play.nextTap(board)

    /** What a board draws and where its taps go. */
    val view: BoardView get() = BoardView(board, next, hint, toTap, toTrace, toFocus)

    private val toTap: (Int) -> Unit = ::tap
    private val toTrace: (List<Int>) -> Unit = ::trace
    private val toFocus: (Int) -> Unit = ::focus
    private var misses by mutableIntStateOf(0)

    /** The question is solved. It stays so while the prize is due or open, because the board has no step left. */
    private var finished by mutableStateOf(false)
    private var solved = 0
    private var helped = 0
    private var serial = 0

    /** The child tapped [index]. */
    fun tap(index: Int) = play { exercise.play.tap(board, index) }

    /** The child drew a line over the cells of [path]. */
    fun trace(path: List<Int>) = play { (exercise.play as Play.Soup).trace(board, path) }

    /** The child chose which sudoku cell to fill. */
    fun focus(cell: Int) {
        if (!finished) board = (exercise.play as Play.Sudoku).focus(board, cell)
    }

    /** Clears a wrong answer from the screen, or goes on after a right one. */
    fun advance() {
        val solvedNow = cue?.result == TapResult.SOLVED
        cue = null
        if (!solvedNow) return
        if (rewards.shouldOpenReward(completed, pace.every)) prize = PrizeStep.DUE else deal()
    }

    /** The screen is opening the prize. Badges are due as well, since a child may stop here. */
    fun openPrize() {
        prize = PrizeStep.OPEN
        scope.launch { ledger.close() }
    }

    /** The prize is over. */
    fun prizeBack() {
        if (prize == PrizeStep.NONE) return
        prize = PrizeStep.NONE
        ledger.restart()
        deal()
    }

    /** The child left. */
    suspend fun close() = ledger.close()

    private fun play(move: () -> Tapped) {
        if (finished) return
        val tapped = move()
        board = tapped.board
        if (tapped.result == TapResult.NONE) return
        serial += 1
        cue = Cue(tapped.result, serial)
        if (tapped.result == TapResult.MISS) misses += 1
        if (tapped.result == TapResult.SOLVED) solve()
        if (tapped.result != TapResult.STEP) save(tapped.result == TapResult.SOLVED)
    }

    private fun solve() {
        finished = true
        solved += 1
        if (misses > 0) helped += 1
        completed = rewards.nextCompleted(completed, true)
    }

    private fun save(right: Boolean) {
        val skill = exercise.skill
        val spent = ledger.lap()
        scope.launch { ledger.answer(skill, right, spent) }
    }

    private fun deal() {
        exercise = director.next(SessionDirector.levelFor(solved, helped))
        board = exercise.play.start()
        finished = false
        misses = 0
        number += 1
    }

    private companion object {
        const val HINT_AFTER: Int = 3
    }
}
