package pt.mataventuras.domain.prize

import kotlin.math.abs
import kotlin.random.Random

/**
 * One bite for the answer snake. [length] is one more than the bites of this round.
 */
data class SnakeRound(
    val sum: PrizeSum,
    val options: List<String>,
    val correct: Int,
    val length: Int,
)

/**
 * Ages 6–8. The snake grows when it eats the right answer.
 */
object AnswerSnake {
    private const val FULL: Int = 4
    private const val APPLES: Int = 3

    /**
     * A sum for [level] and its answers. The result is never the result of [last].
     */
    fun round(
        random: Random,
        length: Int = 1,
        level: Int = 0,
        last: PrizeSum? = null,
    ): SnakeRound {
        val sum = PrizeSums.next(random, level, last)
        val options = PrizeSums.options(random, sum, APPLES).map { it.toString() }
        return SnakeRound(sum, options, options.indexOf(sum.result.toString()), length)
    }

    /**
     * A correct bite grows the snake. A miss keeps the same round.
     */
    fun bite(
        round: SnakeRound,
        index: Int,
        random: Random,
        level: Int = 0,
    ): SnakeRound = if (index == round.correct) round(random, round.length + 1, level, round.sum) else round

    /**
     * The snake is full after three correct bites.
     */
    fun full(round: SnakeRound): Boolean = round.length >= FULL
}

/**
 * One square of the snake's garden.
 */
data class SnakeCell(
    val column: Int,
    val row: Int,
)

/**
 * The garden. [body] starts with the head. [apples] has the square of each answer, and
 * an answer the snake already tried has none. A step takes [pace] seconds.
 */
data class SnakeBoard(
    val round: SnakeRound,
    val level: Int,
    val body: List<SnakeCell>,
    val heading: PrizeDirection,
    val apples: Map<Int, SnakeCell>,
    val pace: Float,
    val waited: Float = 0f,
) : PrizeBoard {
    override val ask: PrizeAsk get() = PrizeAsk.Answer(round.sum)

    /** The square in front of the head. It can be outside the garden. */
    val ahead: SnakeCell get() = SnakeCell(body.first().column + heading.dx, body.first().row + heading.dy)

    /** How much of the last step the snake has done, from 0 to 1. */
    val stride: Float get() = if (pace <= 0f) 1f else (waited / pace).coerceIn(0f, 1f)

    /** True when the head touches the hedge and waits for a turn. */
    val resting: Boolean get() = !inside(ahead)

    companion object {
        /** Squares from left to right. */
        const val COLUMNS: Int = 7

        /** Squares from top to bottom. */
        const val ROWS: Int = 8

        internal fun inside(cell: SnakeCell): Boolean = cell.column in 0 until COLUMNS && cell.row in 0 until ROWS
    }
}

internal class SnakeRules(
    private val random: Random,
    private val calm: Boolean,
) : PrizeRules<SnakeBoard> {
    override fun deal(
        round: Int,
        previous: SnakeBoard?,
    ): SnakeBoard {
        val question = AnswerSnake.round(random, level = round, last = previous?.round?.sum)
        val body = previous?.body ?: START
        return SnakeBoard(
            round = question,
            level = round,
            body = body,
            heading = previous?.heading ?: PrizeDirection.RIGHT,
            apples = plant(question, body),
            pace = if (calm) 0f else PACE_S[round],
        )
    }

    /** Puts each answer on a free square. Answers never touch, so there is always a way to the right one. */
    private fun plant(
        round: SnakeRound,
        body: List<SnakeCell>,
    ): Map<Int, SnakeCell> {
        val head = body.first()
        val squares =
            (0 until SnakeBoard.COLUMNS * SnakeBoard.ROWS).map {
                SnakeCell(it % SnakeBoard.COLUMNS, it / SnakeBoard.COLUMNS)
            }
        var free = squares.filter { it !in body && it.column != head.column && it.row != head.row }.shuffled(random)
        return round.options.indices.associateWith {
            val square = free.first()
            free = free.filterNot { other -> touches(square, other) }
            square
        }
    }

    private fun touches(
        one: SnakeCell,
        other: SnakeCell,
    ): Boolean = abs(one.column - other.column) <= 1 && abs(one.row - other.row) <= 1

    /** The calm snake moves only when the child steers. */
    override fun tick(
        board: SnakeBoard,
        seconds: Float,
    ): PrizeTurn<SnakeBoard> {
        if (calm) return PrizeTurn(board)
        val waited = board.waited + seconds
        return if (waited < board.pace) {
            PrizeTurn(board.copy(waited = waited))
        } else {
            crawl(board.copy(waited = 0f))
        }
    }

    override fun play(
        board: SnakeBoard,
        move: PrizeMove,
    ): PrizeTurn<SnakeBoard> {
        if (move !is PrizeMove.Steer) return PrizeTurn(board)
        val turned = board.copy(heading = move.direction)
        val next = if (turned.ahead == board.body[1]) board else turned
        return if (calm) crawl(next) else PrizeTurn(next)
    }

    private fun crawl(board: SnakeBoard): PrizeTurn<SnakeBoard> {
        if (board.resting) return PrizeTurn(board.copy(waited = board.pace))
        val body = listOf(board.ahead) + board.body
        val bitten =
            board.apples.entries
                .firstOrNull { it.value == board.ahead }
                ?.key
        return when (bitten) {
            null -> PrizeTurn(board.copy(body = body.dropLast(1)))
            board.round.correct -> eat(board, body, bitten)
            else -> {
                val left = board.copy(body = body.dropLast(1), apples = board.apples - bitten)
                PrizeTurn(left, PrizeOutcome.MISS, bitten)
            }
        }
    }

    private fun eat(
        board: SnakeBoard,
        body: List<SnakeCell>,
        apple: Int,
    ): PrizeTurn<SnakeBoard> {
        val round = AnswerSnake.bite(board.round, apple, random, board.level)
        if (AnswerSnake.full(round)) {
            return PrizeTurn(board.copy(body = body, apples = emptyMap()), PrizeOutcome.CLEARED, apple, 1)
        }
        val next = board.copy(round = round, body = body, apples = plant(round, body))
        return PrizeTurn(next, PrizeOutcome.HIT, apple, 1)
    }

    private companion object {
        val START = listOf(SnakeCell(3, 4), SnakeCell(2, 4), SnakeCell(1, 4), SnakeCell(0, 4))
        val PACE_S = listOf(0.62f, 0.54f, 0.46f)
    }
}
