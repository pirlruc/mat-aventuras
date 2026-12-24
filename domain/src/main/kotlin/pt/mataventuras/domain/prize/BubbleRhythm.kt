package pt.mataventuras.domain.prize

import kotlin.math.sin
import kotlin.random.Random

/**
 * Ages 3–5. Bubbles to pop in the order of [sequence]. [numbers] is the number of each bubble.
 */
data class BubbleBoard(
    val sequence: List<Int>,
    val numbers: List<Int>,
    val calm: Boolean,
    val step: Int = 0,
    val elapsed: Float = 0f,
) : PrizeBoard {
    override val ask: PrizeAsk get() = PrizeAsk.Count(sequence, step)

    /** The bubble to pop now. When all are gone it is the last one. */
    val next: Int get() = numbers.indexOf(sequence[step.coerceAtMost(sequence.lastIndex)])

    /** The beat, from 1 when it sounds to 0 just before the next one. */
    val beat: Float get() = if (calm) 1f else 1f - (elapsed / BEAT_S) % 1f

    /** True when a pop now is in time with the music. There is always time in the calm game. */
    val onBeat: Boolean get() = beat >= 1f - BEAT_WINDOW

    /** True when the bubble [index] is gone. */
    fun gone(index: Int): Boolean = sequence.indexOf(numbers[index]) < step

    /** Where the bubble [index] is. */
    fun spot(index: Int): PrizePoint {
        val lane = index % LANES
        val drift = if (calm) 0f else sin(elapsed * 1.1f + index * 1.7f) * DRIFT
        val y = if (numbers.size <= LANES) 0.25f + (lane % 2) * 0.5f else 0.1f + (index / LANES) * 0.62f
        return PrizePoint(lane / (LANES - 1f), y + (lane % 2) * 0.1f + drift)
    }

    private companion object {
        const val LANES: Int = 3
        const val BEAT_S: Float = 1.1f
        const val BEAT_WINDOW: Float = 0.45f
        const val DRIFT: Float = 0.05f
    }
}

internal class BubbleRules(
    private val random: Random,
    private val calm: Boolean,
) : PrizeRules<BubbleBoard> {
    override fun deal(
        round: Int,
        previous: BubbleBoard?,
    ): BubbleBoard {
        val first = random.other((1..HIGHEST_FIRST).toList(), previous?.sequence?.min())
        val up = (first until first + FEWEST + round).toList()
        val sequence = if (round == BACKWARDS_ROUND && random.nextBoolean()) up.reversed() else up
        return BubbleBoard(sequence, up.shuffled(random), calm)
    }

    override fun tick(
        board: BubbleBoard,
        seconds: Float,
    ): PrizeTurn<BubbleBoard> = PrizeTurn(board.copy(elapsed = board.elapsed + seconds))

    override fun play(
        board: BubbleBoard,
        move: PrizeMove,
    ): PrizeTurn<BubbleBoard> {
        val index = (move as? PrizeMove.Choose)?.index ?: NO_ITEM
        if (index !in board.numbers.indices || board.gone(index)) return PrizeTurn(board)
        if (index != board.next) return PrizeTurn(board, PrizeOutcome.MISS, index)
        val next = board.copy(step = board.step + 1)
        val outcome = if (next.step == board.sequence.size) PrizeOutcome.CLEARED else PrizeOutcome.HIT
        return PrizeTurn(next, outcome, index, if (board.onBeat) 2 else 1)
    }

    private companion object {
        const val FEWEST: Int = 3
        const val HIGHEST_FIRST: Int = 4
        const val BACKWARDS_ROUND: Int = 2
    }
}
