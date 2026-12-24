package pt.mataventuras.app.prize

import pt.mataventuras.domain.prize.BalloonBoard
import pt.mataventuras.domain.prize.BreakoutBoard
import pt.mataventuras.domain.prize.BubbleBoard
import pt.mataventuras.domain.prize.ColourBoard
import pt.mataventuras.domain.prize.FishBoard
import pt.mataventuras.domain.prize.PrizeBoard
import pt.mataventuras.domain.prize.PrizeDirection
import pt.mataventuras.domain.prize.PrizePhase
import pt.mataventuras.domain.prize.PrizeSession
import pt.mataventuras.domain.prize.PrizeUiEvent
import pt.mataventuras.domain.prize.RunnerBoard
import pt.mataventuras.domain.prize.SnakeBoard
import pt.mataventuras.domain.prize.SnakeCell
import pt.mataventuras.domain.prize.TowerBoard

/** Finds the control a child should tap next, by its test tag. Null means wait. */
internal object PrizeRobot {
    fun rightTag(board: PrizeBoard): String? =
        when (board) {
            is BalloonBoard -> "prize-balloon-${board.round.labels.indexOf(board.round.target)}"
            is FishBoard -> if (board.cast == null) "prize-fish-${board.target}" else null
            is ColourBoard ->
                if (board.held == board.colour) {
                    "prize-part-${board.part}"
                } else {
                    "prize-pot-${board.pots.indexOf(board.colour)}"
                }
            is BubbleBoard -> "prize-bubble-${board.next}"
            is SnakeBoard -> steer(board)?.let { "prize-steer-${it.name.lowercase()}" }
            is BreakoutBoard -> paddle(board)
            is TowerBoard -> "prize-answer-${board.answers.indexOf(board.visitors[board.front].sum.result)}"
            is RunnerBoard -> if (board.sprint) null else "prize-gate-${board.right}"
        }

    /** A control that is wrong on [board], or null when the game has none. */
    fun wrongTag(board: PrizeBoard): String? =
        when (board) {
            is BalloonBoard -> "prize-balloon-${board.round.labels.indices.first { it != rightIndex(board) }}"
            is FishBoard -> "prize-fish-${(board.target + 1) % board.fish.size}"
            is ColourBoard -> "prize-part-${board.order.first { it != board.part }}"
            is BubbleBoard -> "prize-bubble-${board.numbers.indices.last { it != board.next }}"
            is TowerBoard -> "prize-answer-${board.answers.indexOfFirst {
                it != board.visitors[board.front].sum.result
            }}"
            is RunnerBoard -> "prize-gate-${(board.right + 1) % board.gates.size}"
            is SnakeBoard, is BreakoutBoard -> null
        }

    private fun rightIndex(board: BalloonBoard): Int = board.round.labels.indexOf(board.round.target)

    private fun paddle(board: BreakoutBoard): String? =
        when {
            board.ball.x < board.paddle - 0.1f -> "prize-steer-left"
            board.ball.x > board.paddle + 0.1f -> "prize-steer-right"
            else -> null
        }

    private fun steer(board: SnakeBoard): PrizeDirection? =
        wayToApple(board).takeIf { it != board.heading || board.pace <= 0f }

    /** The first step of the shortest way to the right apple that misses the wrong ones. */
    private fun wayToApple(board: SnakeBoard): PrizeDirection {
        val apple = board.apples[board.round.correct] ?: return board.heading
        val seen = (board.apples - board.round.correct).values.toMutableSet()
        seen += board.body.take(2)
        var ways = step(board.body.first(), seen)
        while (ways.isNotEmpty()) {
            ways.firstOrNull { it.second == apple }?.let { return it.first }
            ways = ways.flatMap { (way, cell) -> step(cell, seen).map { way to it.second } }
        }
        return board.heading
    }

    private fun step(
        from: SnakeCell,
        seen: MutableSet<SnakeCell>,
    ): List<Pair<PrizeDirection, SnakeCell>> =
        PrizeDirection.entries
            .map { it to SnakeCell(from.column + it.dx, from.row + it.dy) }
            .filter { (_, cell) ->
                cell.column in 0 until SnakeBoard.COLUMNS && cell.row in 0 until SnakeBoard.ROWS && seen.add(cell)
            }

    /** Lets [ms] of game time pass. */
    fun pass(
        session: PrizeSession,
        ms: Long,
    ) {
        repeat((ms / STEP_MS).toInt()) { session.onEvent(PrizeUiEvent.Tick(STEP_MS)) }
    }

    /** Starts the game and counts in. */
    fun begin(session: PrizeSession) {
        session.onEvent(PrizeUiEvent.Start)
        while (session.state.value.phase == PrizePhase.COUNTDOWN) session.onEvent(PrizeUiEvent.Tick(STEP_MS))
    }

    const val STEP_MS: Long = 50L
}
