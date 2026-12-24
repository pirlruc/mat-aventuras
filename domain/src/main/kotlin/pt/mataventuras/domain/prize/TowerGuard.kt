package pt.mataventuras.domain.prize

import kotlin.random.Random

/**
 * One visitor from space. It comes down to the tower with a sum. [y] goes from 0 at the
 * top to 1 at the tower, and is under 0 while it waits its turn.
 */
data class Visitor(
    val sum: PrizeSum,
    val answers: List<Int>,
    val lane: Int,
    val y: Float,
    val gone: Boolean = false,
)

/**
 * Ages 6–8. A right answer sends the nearest visitor home. One that gets to the tower
 * only tickles it and goes up again, so nobody loses.
 */
data class TowerBoard(
    val visitors: List<Visitor>,
    val speed: Float,
    val tickles: Int = 0,
) : PrizeBoard {
    /** The visitor whose sum is asked. When all are gone it is the lowest one. */
    val front: Int
        get() {
            val here = visitors.indices.filter { !visitors[it].gone }.ifEmpty { visitors.indices.toList() }
            return here.maxBy { visitors[it].y }
        }

    /** The answers on the buttons. */
    val answers: List<Int> get() = visitors[front].answers

    override val ask: PrizeAsk get() = PrizeAsk.Answer(visitors[front].sum)

    companion object {
        /** Ways down to the tower. */
        const val LANES: Int = 3
    }
}

internal class TowerRules(
    private val random: Random,
    private val calm: Boolean,
) : PrizeRules<TowerBoard> {
    override fun deal(
        round: Int,
        previous: TowerBoard?,
    ): TowerBoard {
        val wave = ArrayList<Visitor>()
        var last = previous?.let { it.visitors[it.front].sum }
        repeat(FEWEST + round) { index ->
            val sum = PrizeSums.next(random, round, last)
            val lane = random.other((0 until TowerBoard.LANES).toList(), wave.lastOrNull()?.lane)
            wave += Visitor(sum, PrizeSums.options(random, sum, ANSWERS), lane, FIRST_Y - index * APART)
            last = sum
        }
        return TowerBoard(wave, SPEED[round] * if (calm) CALM else 1f)
    }

    override fun tick(
        board: TowerBoard,
        seconds: Float,
    ): PrizeTurn<TowerBoard> {
        val moved = board.visitors.map { if (it.gone) it else it.copy(y = it.y + board.speed * seconds) }
        val arrived = moved.count { !it.gone && it.y >= 1f }
        val sentUp = moved.map { if (!it.gone && it.y >= 1f) it.copy(y = 0f) else it }
        return PrizeTurn(board.copy(visitors = sentUp, tickles = board.tickles + arrived))
    }

    override fun play(
        board: TowerBoard,
        move: PrizeMove,
    ): PrizeTurn<TowerBoard> {
        val answer = (move as? PrizeMove.Choose)?.let { board.answers.getOrNull(it.index) } ?: return PrizeTurn(board)
        val front = board.front
        val right = answer == board.visitors[front].sum.result
        return if (right) sendHome(board, front) else PrizeTurn(board, PrizeOutcome.MISS, move.index)
    }

    private fun sendHome(
        board: TowerBoard,
        front: Int,
    ): PrizeTurn<TowerBoard> {
        val left = board.copy(visitors = change(board.visitors, front) { it.copy(gone = true) })
        if (left.visitors.all { it.gone }) return PrizeTurn(left, PrizeOutcome.CLEARED, front, 1)
        val shown = change(left.visitors, left.front) { it.copy(y = it.y.coerceAtLeast(0f)) }
        return PrizeTurn(left.copy(visitors = shown), PrizeOutcome.HIT, front, 1)
    }

    private fun change(
        visitors: List<Visitor>,
        index: Int,
        how: (Visitor) -> Visitor,
    ): List<Visitor> = visitors.mapIndexed { at, one -> if (at == index) how(one) else one }

    private companion object {
        const val FEWEST: Int = 3
        const val ANSWERS: Int = 4
        const val FIRST_Y: Float = 0.05f
        const val APART: Float = 0.4f
        const val CALM: Float = 0.3f
        val SPEED = listOf(0.05f, 0.06f, 0.07f)
    }
}
