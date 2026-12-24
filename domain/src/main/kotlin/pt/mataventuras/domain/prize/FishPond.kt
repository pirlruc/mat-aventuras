package pt.mataventuras.domain.prize

import kotlin.math.abs
import kotlin.random.Random

/**
 * The drawing on the side of a fish.
 */
enum class FishMark {
    CIRCLE,
    TRIANGLE,
    SQUARE,
    STAR,
    HEART,
    MOON,
}

/**
 * One fish. It swims from side to side in [lane], between [from] and [to].
 */
data class PondFish(
    val mark: FishMark,
    val lane: Int,
    val from: Float,
    val to: Float,
    val swum: Float,
) {
    private val turn: Float get() = swum % 2f

    /** Where the fish is, from the left side. */
    val x: Float get() = from + (to - from) * (1f - abs(1f - turn))

    /** True while the fish swims to the right. */
    val facesRight: Boolean get() = turn < 1f
}

/**
 * The hook on its way. It reaches the fish at 1 and is back in the boat at 2.
 */
data class FishCast(
    val fish: Int,
    val way: Float,
    val right: Boolean,
) {
    /** How deep the hook is, from 0 in the boat to 1 at the fish. */
    val depth: Float get() = 1f - abs(1f - way)

    /** True while the hook pulls the fish up. */
    val holds: Boolean get() = right && way >= 1f
}

/**
 * Ages 3–5. A pond with fish. [caught] holds the ones in the bucket.
 */
data class FishBoard(
    val fish: List<PondFish>,
    val target: Int,
    val lanes: Int,
    val needed: Int,
    val speed: Float,
    val caught: Set<Int> = emptySet(),
    val cast: FishCast? = null,
) : PrizeBoard {
    override val ask: PrizeAsk get() = PrizeAsk.Fish(fish[target].mark)

    /** Where the fish [index] is. */
    fun spot(index: Int): PrizePoint = PrizePoint(fish[index].x, fish[index].lane / (lanes - 1f))
}

internal class FishRules(
    private val random: Random,
    private val calm: Boolean,
) : PrizeRules<FishBoard> {
    override fun deal(
        round: Int,
        previous: FishBoard?,
    ): FishBoard {
        val level = LEVELS[round]
        val marks = FishMark.entries.shuffled(random).take(level.fish)
        val last = previous?.let { it.fish[it.target].mark }
        return FishBoard(
            fish = marks.mapIndexed { index, mark -> hatch(index, mark, level) },
            target = marks.indexOf(random.other(marks, last)),
            lanes = level.lanes,
            needed = level.needed,
            speed = if (calm) CALM_SPEED else level.speed,
        )
    }

    private fun hatch(
        index: Int,
        mark: FishMark,
        level: Level,
    ): PondFish {
        val alone = level.fish == level.lanes
        val second = index >= level.lanes
        return PondFish(
            mark = mark,
            lane = index % level.lanes,
            from = if (second) 1f - SHARE else 0f,
            to = if (alone || second) 1f else SHARE,
            swum = random.nextFloat() * 2f,
        )
    }

    override fun tick(
        board: FishBoard,
        seconds: Float,
    ): PrizeTurn<FishBoard> {
        val held = board.cast?.fish ?: NO_ITEM
        val fish =
            board.fish.mapIndexed { index, one ->
                if (index == held) one else one.copy(swum = one.swum + seconds * board.speed / (one.to - one.from))
            }
        val swum = board.copy(fish = fish)
        val cast = board.cast ?: return PrizeTurn(swum)
        return reel(swum, cast, cast.copy(way = cast.way + seconds / CAST_S))
    }

    private fun reel(
        board: FishBoard,
        before: FishCast,
        after: FishCast,
    ): PrizeTurn<FishBoard> {
        val moved = board.copy(cast = after)
        return when {
            before.way < 1f && after.way >= 1f -> {
                val outcome = if (after.right) PrizeOutcome.HIT else PrizeOutcome.MISS
                PrizeTurn(moved, outcome, after.fish, if (after.right) 1 else 0)
            }
            after.way < 2f -> PrizeTurn(moved)
            after.right -> land(board, after.fish)
            else -> PrizeTurn(board.copy(cast = null))
        }
    }

    private fun land(
        board: FishBoard,
        index: Int,
    ): PrizeTurn<FishBoard> {
        val caught = board.caught + index
        val next = board.copy(cast = null, caught = caught)
        if (caught.size >= board.needed) return PrizeTurn(next, PrizeOutcome.CLEARED, index)
        val left = board.fish.indices.filter { it !in caught }
        return PrizeTurn(next.copy(target = random.other(left, null)))
    }

    override fun play(
        board: FishBoard,
        move: PrizeMove,
    ): PrizeTurn<FishBoard> {
        if (move !is PrizeMove.Choose || move.index !in board.fish.indices) return PrizeTurn(board)
        if (board.cast != null || move.index in board.caught) return PrizeTurn(board)
        return PrizeTurn(board.copy(cast = FishCast(move.index, 0f, move.index == board.target)))
    }

    private class Level(
        val fish: Int,
        val lanes: Int,
        val needed: Int,
        val speed: Float,
    )

    private companion object {
        const val CAST_S: Float = 0.7f
        const val CALM_SPEED: Float = 0.03f

        /** Two fish in one lane each keep to this part of it, so they never overlap. */
        const val SHARE: Float = 0.3f
        val LEVELS = listOf(Level(3, 3, 2, 0.14f), Level(4, 2, 3, 0.12f), Level(6, 3, 3, 0.15f))
    }
}
