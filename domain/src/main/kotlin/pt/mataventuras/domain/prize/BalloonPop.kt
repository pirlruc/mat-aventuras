package pt.mataventuras.domain.prize

import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * The numbers on the balloons and the one to pop.
 */
data class BalloonRound(
    val labels: List<String>,
    val target: String,
)

/**
 * Ages 3–5. Pop the balloon the game asks for.
 */
object BalloonPop {
    /**
     * [count] balloons with different numbers from 1 to [highest]. The one to pop is not [last].
     */
    fun round(
        random: Random,
        highest: Int = 4,
        count: Int = highest,
        last: String? = null,
    ): BalloonRound {
        val labels = (1..highest).shuffled(random).take(count).map { it.toString() }
        return BalloonRound(labels, random.other(labels, last))
    }

    /**
     * True when [index] is the balloon to pop.
     */
    fun popped(
        round: BalloonRound,
        index: Int,
    ): Boolean = round.labels.getOrNull(index) == round.target
}

/**
 * How a balloon shows its number.
 */
enum class BalloonFace {
    NUMBER_AND_DOTS,
    NUMBER,
    DOTS,
}

/**
 * Balloons that float up. [popped] holds the ones that are gone.
 */
data class BalloonBoard(
    val round: BalloonRound,
    val face: BalloonFace,
    val needed: Int,
    val speed: Float,
    val calm: Boolean,
    val popped: Set<Int> = emptySet(),
    val elapsed: Float = 0f,
) : PrizeBoard {
    override val ask: PrizeAsk get() = PrizeAsk.Balloon(round.target.toInt())

    /**
     * Where the balloon [index] is. A little under 0 or over 1 is outside the sky.
     */
    fun spot(index: Int): PrizePoint {
        val lane = index % LANES
        val row = index / LANES
        val x = lane / (LANES - 1f)
        if (calm) {
            val hop = if (floor(elapsed / CALM_HOP_S).toInt() % 2 == 0) 0f else CALM_HOP
            return PrizePoint(x, 0.62f - row * 0.5f - lane * 0.05f + hop)
        }
        val risen = (elapsed * speed + 0.42f + lane * 0.14f + row * LOOP / 2) % LOOP
        val sway = sin(elapsed * 1.3f + index * 2f) * SWAY
        return PrizePoint((x + sway).coerceIn(0f, 1f), START - risen)
    }

    private companion object {
        const val LANES: Int = 3
        const val START: Float = 1.2f
        const val LOOP: Float = 1.4f
        const val SWAY: Float = 0.05f
        const val CALM_HOP: Float = 0.04f
        const val CALM_HOP_S: Float = 1.5f
    }
}

internal class BalloonRules(
    private val random: Random,
    private val calm: Boolean,
) : PrizeRules<BalloonBoard> {
    override fun deal(
        round: Int,
        previous: BalloonBoard?,
    ): BalloonBoard {
        val level = LEVELS[round]
        return BalloonBoard(
            round = BalloonPop.round(random, level.highest, level.count, previous?.round?.target),
            face = level.face,
            needed = level.needed,
            speed = level.speed,
            calm = calm,
        )
    }

    override fun tick(
        board: BalloonBoard,
        seconds: Float,
    ): PrizeTurn<BalloonBoard> = PrizeTurn(board.copy(elapsed = board.elapsed + seconds))

    override fun play(
        board: BalloonBoard,
        move: PrizeMove,
    ): PrizeTurn<BalloonBoard> {
        if (move !is PrizeMove.Choose || move.index in board.popped) return PrizeTurn(board)
        val right = BalloonPop.popped(board.round, move.index)
        return if (right) pop(board, move.index) else PrizeTurn(board, PrizeOutcome.MISS, move.index)
    }

    private fun pop(
        board: BalloonBoard,
        index: Int,
    ): PrizeTurn<BalloonBoard> {
        val popped = board.popped + index
        val next = board.copy(popped = popped)
        if (popped.size >= board.needed) return PrizeTurn(next, PrizeOutcome.CLEARED, index, 1)
        val left = board.round.labels.filterIndexed { at, _ -> at !in popped }
        val asked = board.round.copy(target = random.other(left, null))
        return PrizeTurn(next.copy(round = asked), PrizeOutcome.HIT, index, 1)
    }

    private class Level(
        val highest: Int,
        val count: Int,
        val needed: Int,
        val face: BalloonFace,
        val speed: Float,
    )

    private companion object {
        val LEVELS =
            listOf(
                Level(4, 3, 2, BalloonFace.NUMBER_AND_DOTS, 0.09f),
                Level(6, 4, 3, BalloonFace.NUMBER, 0.12f),
                Level(6, 5, 3, BalloonFace.DOTS, 0.14f),
            )
    }
}
