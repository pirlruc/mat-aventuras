package pt.mataventuras.domain.prize

import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Where the child is in a prize.
 */
enum class PrizePhase {
    INTRO,
    COUNTDOWN,
    PLAYING,
    ROUND_CLEAR,
    PAUSED,
    WON,
}

/**
 * The last thing that happened, for the sound, the vibration, and the effect.
 * [serial] grows with each one, so two equal cues are still two cues.
 */
data class PrizeCue(
    val outcome: PrizeOutcome = PrizeOutcome.NONE,
    val item: Int = NO_ITEM,
    val serial: Int = 0,
    val atMs: Long = 0L,
)

/**
 * All that a prize screen draws.
 */
data class PrizeUiState(
    val board: PrizeBoard,
    val calm: Boolean = false,
    val phase: PrizePhase = PrizePhase.INTRO,
    val round: Int = 0,
    val stars: Int = 0,
    val misses: Int = 0,
    val cue: PrizeCue = PrizeCue(),
    val clockMs: Long = 0L,
    val timerMs: Long = 0L,
    val resumeTo: PrizePhase = PrizePhase.COUNTDOWN,
) {
    /** 3, 2, or 1 while the game is about to start. */
    val countdown: Int get() = ((timerMs + PrizeSession.COUNT_STEP_MS - 1) / PrizeSession.COUNT_STEP_MS).toInt()

    /** How much of the effect of the last cue is left, from 1 to 0. */
    val cueLeft: Float
        get() {
            if (cue.serial == 0) return 0f
            return (1f - (clockMs - cue.atMs) / PrizeSession.CUE_MS.toFloat()).coerceIn(0f, 1f)
        }

    /** [cueLeft] when the last cue was a good one on [item], and 0 for any other thing. */
    fun hitOn(item: Int): Float {
        val good = cue.outcome == PrizeOutcome.HIT || cue.outcome == PrizeOutcome.CLEARED
        return if (good && cue.item == item) cueLeft else 0f
    }

    /** [cueLeft] when the last cue was a miss on [item], and 0 for any other thing. */
    fun missOn(item: Int): Float = if (cue.outcome == PrizeOutcome.MISS && cue.item == item) cueLeft else 0f
}

/**
 * One prize from the intro card to the win card. The screen sends events and draws [state].
 * Time comes in with [PrizeUiEvent.Tick] and chance with [random], so a test controls both.
 * With [calm] the things of the game move slowly or one step at a time.
 */
class PrizeSession(
    val prize: ComposePrize,
    random: Random,
    calm: Boolean = false,
) {
    private val table: PrizeTable<*> = tableFor(prize, random, calm)
    private val current = MutableStateFlow(PrizeUiState(board = table.board, calm = calm))

    /** What the screen draws. */
    val state: StateFlow<PrizeUiState> = current.asStateFlow()

    /**
     * The only way to change [state].
     */
    fun onEvent(event: PrizeUiEvent) {
        current.value = next(current.value, event)
    }

    private fun next(
        state: PrizeUiState,
        event: PrizeUiEvent,
    ): PrizeUiState =
        when (event) {
            PrizeUiEvent.Start -> start(state)
            PrizeUiEvent.Pause -> pause(state)
            PrizeUiEvent.Resume -> resume(state)
            PrizeUiEvent.Win -> state.copy(phase = PrizePhase.WON)
            is PrizeUiEvent.Tick -> tick(state, event.deltaMs.coerceIn(0L, MAX_STEP_MS))
            is PrizeMove -> if (state.phase == PrizePhase.PLAYING) settle(state, table.play(event)) else state
        }

    private fun start(state: PrizeUiState): PrizeUiState =
        if (state.phase == PrizePhase.INTRO) countIn(state) else state

    private fun countIn(state: PrizeUiState): PrizeUiState =
        state.copy(phase = PrizePhase.COUNTDOWN, timerMs = COUNT_STEP_MS * COUNT_FROM)

    private fun pause(state: PrizeUiState): PrizeUiState =
        when (state.phase) {
            PrizePhase.COUNTDOWN, PrizePhase.PLAYING -> {
                state.copy(phase = PrizePhase.PAUSED, resumeTo = PrizePhase.COUNTDOWN)
            }
            PrizePhase.ROUND_CLEAR -> {
                state.copy(phase = PrizePhase.PAUSED, resumeTo = PrizePhase.ROUND_CLEAR)
            }
            PrizePhase.INTRO, PrizePhase.PAUSED, PrizePhase.WON -> {
                state
            }
        }

    private fun resume(state: PrizeUiState): PrizeUiState =
        when {
            state.phase != PrizePhase.PAUSED -> state
            state.resumeTo == PrizePhase.COUNTDOWN -> countIn(state)
            else -> state.copy(phase = state.resumeTo)
        }

    private fun tick(
        state: PrizeUiState,
        deltaMs: Long,
    ): PrizeUiState {
        val later = state.copy(clockMs = state.clockMs + deltaMs)
        return when (state.phase) {
            PrizePhase.INTRO, PrizePhase.WON -> later
            PrizePhase.PAUSED -> state
            PrizePhase.PLAYING -> settle(later, table.tick(deltaMs / 1_000f))
            PrizePhase.COUNTDOWN -> wait(later, deltaMs) { it.copy(phase = PrizePhase.PLAYING) }
            PrizePhase.ROUND_CLEAR -> wait(later, deltaMs, ::nextRound)
        }
    }

    private fun wait(
        state: PrizeUiState,
        deltaMs: Long,
        done: (PrizeUiState) -> PrizeUiState,
    ): PrizeUiState {
        val left = state.timerMs - deltaMs
        return if (left > 0L) state.copy(timerMs = left) else done(state.copy(timerMs = 0L))
    }

    private fun nextRound(state: PrizeUiState): PrizeUiState {
        val round = state.round + 1
        if (round >= ROUNDS) return state.copy(phase = PrizePhase.WON)
        return state.copy(phase = PrizePhase.PLAYING, round = round, board = table.deal(round))
    }

    private fun settle(
        state: PrizeUiState,
        turn: PrizeTurn<*>,
    ): PrizeUiState {
        val moved = state.copy(board = turn.board)
        if (turn.outcome == PrizeOutcome.NONE) return moved
        val cue = PrizeCue(turn.outcome, turn.item, state.cue.serial + 1, state.clockMs)
        val told = moved.copy(cue = cue, stars = state.stars + turn.stars)
        return when (turn.outcome) {
            PrizeOutcome.MISS -> told.copy(misses = state.misses + 1)
            PrizeOutcome.CLEARED -> told.copy(phase = PrizePhase.ROUND_CLEAR, timerMs = ROUND_CLEAR_MS)
            else -> told
        }
    }

    companion object {
        /** Every prize has this many rounds. */
        const val ROUNDS: Int = 3

        /** The count goes 3, 2, 1. */
        const val COUNT_FROM: Int = 3

        /** Time each number of the count stays. */
        const val COUNT_STEP_MS: Long = 700L

        /** Time a pop, a wiggle, or a message stays. */
        const val CUE_MS: Long = 900L

        /** Time the round banner stays. */
        const val ROUND_CLEAR_MS: Long = 1_400L

        /** A longer frame counts as this one, so a slow phone never makes things jump. */
        const val MAX_STEP_MS: Long = 50L
    }
}

/**
 * Keeps the board of one game together with its rules.
 */
internal class PrizeTable<B : PrizeBoard>(
    private val rules: PrizeRules<B>,
) {
    var board: B = rules.deal(0, null)
        private set

    fun deal(round: Int): B = rules.deal(round, board).also { board = it }

    fun tick(seconds: Float): PrizeTurn<B> = rules.tick(board, seconds).also { board = it.board }

    fun play(move: PrizeMove): PrizeTurn<B> = rules.play(board, move).also { board = it.board }
}

private fun tableFor(
    prize: ComposePrize,
    random: Random,
    calm: Boolean,
): PrizeTable<*> =
    when (prize) {
        ComposePrize.BALLOONS -> PrizeTable(BalloonRules(random, calm))
        ComposePrize.FISHING -> PrizeTable(FishRules(random, calm))
        ComposePrize.COLOURING -> PrizeTable(ColourRules(random))
        ComposePrize.BUBBLES -> PrizeTable(BubbleRules(random, calm))
        ComposePrize.SNAKE -> PrizeTable(SnakeRules(random, calm))
        ComposePrize.BREAKOUT -> PrizeTable(BreakoutRules(random, calm))
        ComposePrize.TOWER -> PrizeTable(TowerRules(random, calm))
        ComposePrize.RUNNER -> PrizeTable(RunnerRules(random, calm))
    }
