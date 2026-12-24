package pt.mataventuras.domain.prize

import kotlin.random.Random

/**
 * Ages 6–8. The runner goes through the gate of its [lane]. [near] goes from 0, far away,
 * to 1, when the gates get to the runner.
 */
data class RunnerBoard(
    val sum: PrizeSum,
    val gates: List<Int>,
    val lane: Int,
    val level: Int,
    val near: Float = 0f,
    val passed: Int = 0,
    val sprint: Boolean = false,
) : PrizeBoard {
    override val ask: PrizeAsk get() = PrizeAsk.Answer(sum)

    /** The gate with the answer. */
    val right: Int get() = gates.indexOf(sum.result)

    companion object {
        /** Right gates that end a round. */
        const val NEEDED: Int = 3
    }
}

internal class RunnerRules(
    private val random: Random,
    private val calm: Boolean,
) : PrizeRules<RunnerBoard> {
    override fun deal(
        round: Int,
        previous: RunnerBoard?,
    ): RunnerBoard = gatesFor(round, previous?.sum, previous?.lane ?: 0)

    private fun gatesFor(
        level: Int,
        last: PrizeSum?,
        lane: Int,
    ): RunnerBoard {
        val sum = PrizeSums.next(random, level, last)
        return RunnerBoard(sum, PrizeSums.options(random, sum, GATES[level]), lane, level)
    }

    /** The gates of the calm game wait for the child. */
    override fun tick(
        board: RunnerBoard,
        seconds: Float,
    ): PrizeTurn<RunnerBoard> {
        if (calm) return PrizeTurn(board)
        val pace = if (board.sprint) SPRINT_S else PACE_S[board.level]
        val near = board.near + seconds / pace
        return if (near < 1f) PrizeTurn(board.copy(near = near)) else pass(board)
    }

    override fun play(
        board: RunnerBoard,
        move: PrizeMove,
    ): PrizeTurn<RunnerBoard> =
        when (move) {
            is PrizeMove.Choose -> choose(board, move.index)
            is PrizeMove.Steer -> {
                val lane = (board.lane + move.direction.dx).coerceIn(board.gates.indices)
                PrizeTurn(board.copy(lane = lane, sprint = false))
            }
            else -> PrizeTurn(board)
        }

    /** A second tap on the same gate makes the runner sprint. */
    private fun choose(
        board: RunnerBoard,
        lane: Int,
    ): PrizeTurn<RunnerBoard> {
        if (lane !in board.gates.indices) return PrizeTurn(board)
        val there = board.copy(lane = lane, sprint = lane == board.lane)
        return if (calm) pass(there) else PrizeTurn(there)
    }

    private fun pass(board: RunnerBoard): PrizeTurn<RunnerBoard> {
        val right = board.lane == board.right
        val passed = board.passed + if (right) 1 else 0
        if (passed == RunnerBoard.NEEDED) {
            return PrizeTurn(board.copy(near = 1f, passed = passed), PrizeOutcome.CLEARED, board.lane, 1)
        }
        val next = gatesFor(board.level, board.sum, board.lane).copy(passed = passed)
        val outcome = if (right) PrizeOutcome.HIT else PrizeOutcome.MISS
        return PrizeTurn(next, outcome, board.lane, if (right) 1 else 0)
    }

    private companion object {
        const val SPRINT_S: Float = 1.2f
        val GATES = listOf(2, 3, 3)
        val PACE_S = listOf(7f, 6.5f, 6f)
    }
}
