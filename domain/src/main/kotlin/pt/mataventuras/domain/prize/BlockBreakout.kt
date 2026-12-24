package pt.mataventuras.domain.prize

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Which blocks the child breaks.
 */
sealed interface BlockRule {
    /** Blocks with an even number. */
    data object Even : BlockRule

    /** Blocks with an odd number. */
    data object Odd : BlockRule

    /** Blocks with more than [number]. */
    data class MoreThan(
        val number: Int,
    ) : BlockRule

    /** Blocks with less than [number]. */
    data class LessThan(
        val number: Int,
    ) : BlockRule

    /** Blocks with a sum that makes [number]. */
    data class Makes(
        val number: Int,
    ) : BlockRule

    /** True when a block worth [value] is one to break. */
    fun wants(value: Int): Boolean =
        when (this) {
            Even -> value % 2 == 0
            Odd -> value % 2 == 1
            is MoreThan -> value > number
            is LessThan -> value < number
            is Makes -> value == number
        }
}

/**
 * One block. [sum] is null when the block shows a plain [value].
 */
data class PrizeBlock(
    val value: Int,
    val sum: PrizeSum?,
    val asked: Boolean,
    val place: PrizeRect,
    val broken: Boolean = false,
)

/**
 * The ball. [vx] and [vy] are its speed for each second. While [rest] is over 0 it waits on the paddle.
 */
data class PrizeBall(
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val rest: Float = 0f,
    val aimed: Boolean = false,
)

/**
 * Ages 6–8. Break the asked blocks with the ball. The other ones only bounce it.
 * [bumped] is the last block that only bounced it. [tries] counts the bounces without a broken block.
 */
data class BreakoutBoard(
    val rule: BlockRule,
    val blocks: List<PrizeBlock>,
    val ball: PrizeBall,
    val speed: Float,
    val paddle: Float = 0.5f,
    val paddleWidth: Float = 0.3f,
    val bumped: Int = NO_ITEM,
    val tries: Int = 0,
) : PrizeBoard {
    override val ask: PrizeAsk get() = PrizeAsk.Blocks(rule)

    /** How many asked blocks are still there. */
    val left: Int get() = blocks.count { it.asked && !it.broken }

    companion object {
        /** Height of the paddle on the field. */
        const val PADDLE_Y: Float = 0.92f

        /** Half the size of the ball. */
        const val BALL_RADIUS: Float = 0.025f

        /** Most blocks in a row. */
        const val COLUMNS: Int = 3
    }
}

internal class BreakoutRules(
    private val random: Random,
    private val calm: Boolean,
) : PrizeRules<BreakoutBoard> {
    override fun deal(
        round: Int,
        previous: BreakoutBoard?,
    ): BreakoutBoard {
        val rule = random.other(rulesFor(round), previous?.rule)
        val level = LEVELS[round]
        val faces = faces(rule, level)
        val paddle = previous?.paddle ?: 0.5f
        return BreakoutBoard(
            rule = rule,
            blocks = faces.mapIndexed { index, face -> block(index, face, rule) },
            ball = waiting(paddle),
            speed = if (calm) CALM_SPEED else level.speed,
            paddle = paddle,
            paddleWidth = if (calm) WIDE_PADDLE else PADDLE,
        )
    }

    private fun rulesFor(round: Int): List<BlockRule> =
        when (round) {
            0 -> listOf(BlockRule.Even, BlockRule.Odd)
            1 -> {
                val middle = 7 + random.nextInt(6)
                listOf(BlockRule.MoreThan(middle), BlockRule.LessThan(middle))
            }
            else -> (6..10).map { BlockRule.Makes(it) }
        }

    private fun faces(
        rule: BlockRule,
        level: Level,
    ): List<PrizeSum> {
        val pool = if (rule is BlockRule.Makes) sums() else PLAIN
        val (asked, others) = pool.shuffled(random).partition { rule.wants(it.result) }
        return (asked.take(level.asked) + others.take(level.blocks - level.asked)).shuffled(random)
    }

    private fun sums(): List<PrizeSum> {
        val all = (1..9).flatMap { left -> (1..9).map { right -> PrizeSum(left, SumSign.PLUS, right) } }
        return all.filter { it.result <= 12 }
    }

    private fun block(
        index: Int,
        face: PrizeSum,
        rule: BlockRule,
    ): PrizeBlock {
        val column = index % BreakoutBoard.COLUMNS
        val top = 0.03f + (index / BreakoutBoard.COLUMNS) * ROW
        val left = column * COLUMN
        val place = PrizeRect(left + GAP, top + GAP, left + COLUMN - GAP, top + ROW - GAP)
        val sum = face.takeIf { rule is BlockRule.Makes }
        return PrizeBlock(face.result, sum, rule.wants(face.result), place)
    }

    override fun play(
        board: BreakoutBoard,
        move: PrizeMove,
    ): PrizeTurn<BreakoutBoard> {
        val half = board.paddleWidth / 2
        val paddle =
            when (move) {
                is PrizeMove.Steer -> board.paddle + move.direction.dx * PADDLE_STEP
                is PrizeMove.SlideTo -> move.x
                else -> board.paddle
            }
        return PrizeTurn(board.copy(paddle = paddle.coerceIn(half, 1f - half)))
    }

    override fun tick(
        board: BreakoutBoard,
        seconds: Float,
    ): PrizeTurn<BreakoutBoard> {
        val ball = board.ball
        if (ball.rest <=
            0f
        ) {
            return fly(board, ball.copy(x = ball.x + ball.vx * seconds, y = ball.y + ball.vy * seconds))
        }
        val held = waiting(board.paddle).copy(rest = ball.rest - seconds)
        if (held.rest > 0f) return PrizeTurn(board.copy(ball = held))
        return PrizeTurn(throwUp(board, held.copy(rest = 0f)))
    }

    private fun waiting(paddle: Float): PrizeBall =
        PrizeBall(paddle, BreakoutBoard.PADDLE_Y - BreakoutBoard.BALL_RADIUS, rest = REST_S)

    private fun fly(
        board: BreakoutBoard,
        moved: PrizeBall,
    ): PrizeTurn<BreakoutBoard> {
        val ball = bounceOffWalls(moved)
        val touched = board.blocks.indices.firstOrNull { touches(board.blocks[it], ball) }
        val here = board.copy(ball = ball)
        return when {
            touched != null -> hit(here, touched)
            landsOnPaddle(board, ball) -> PrizeTurn(throwUp(here, ball))
            ball.y > 1f -> PrizeTurn(here.copy(ball = waiting(board.paddle)))
            else -> PrizeTurn(here)
        }
    }

    private fun bounceOffWalls(ball: PrizeBall): PrizeBall {
        val radius = BreakoutBoard.BALL_RADIUS
        val vx =
            when {
                ball.x < radius -> abs(ball.vx)
                ball.x > 1f - radius -> -abs(ball.vx)
                else -> ball.vx
            }
        val vy = if (ball.y < radius) abs(ball.vy) else ball.vy
        return ball.copy(x = ball.x.coerceIn(radius, 1f - radius), y = ball.y.coerceAtLeast(radius), vx = vx, vy = vy)
    }

    /**
     * A block that is not asked stops only a ball that goes up. A helped ball and a ball
     * that comes down fly through it, so the ball is never caught behind the wall.
     */
    private fun touches(
        block: PrizeBlock,
        ball: PrizeBall,
    ): Boolean {
        val soft = !block.asked && (ball.aimed || ball.vy > 0f)
        if (block.broken || soft) return false
        val radius = BreakoutBoard.BALL_RADIUS
        val across = ball.x in (block.place.left - radius)..(block.place.right + radius)
        return across && ball.y in (block.place.top - radius)..(block.place.bottom + radius)
    }

    private fun hit(
        board: BreakoutBoard,
        index: Int,
    ): PrizeTurn<BreakoutBoard> {
        val back = board.ball.copy(vy = -board.ball.vy)
        if (!board.blocks[index].asked) return PrizeTurn(board.copy(ball = back, bumped = index))
        val blocks = board.blocks.mapIndexed { at, one -> if (at == index) one.copy(broken = true) else one }
        val next = board.copy(blocks = blocks, ball = back.copy(aimed = false), tries = 0, bumped = NO_ITEM)
        val outcome = if (next.left == 0) PrizeOutcome.CLEARED else PrizeOutcome.HIT
        return PrizeTurn(next, outcome, index, 1)
    }

    /** The whole floor of the calm game is a paddle. */
    private fun landsOnPaddle(
        board: BreakoutBoard,
        ball: PrizeBall,
    ): Boolean {
        if (ball.vy <= 0f || ball.y < BreakoutBoard.PADDLE_Y - BreakoutBoard.BALL_RADIUS) return false
        return calm || abs(ball.x - board.paddle) <= board.paddleWidth / 2 + BreakoutBoard.BALL_RADIUS
    }

    /**
     * Sends the ball up. The side of the paddle decides the angle. After some tries
     * without a block, the ball goes straight to one that is asked.
     */
    private fun throwUp(
        board: BreakoutBoard,
        from: PrizeBall,
    ): BreakoutBoard {
        val start = from.copy(y = BreakoutBoard.PADDLE_Y - BreakoutBoard.BALL_RADIUS)
        val tries = board.tries + 1
        val goal =
            board.blocks
                .filter { it.asked && !it.broken }
                .minBy { abs(it.place.left - start.x) }
                .place
        val helped = tries > TRIES
        val side = (start.x - board.paddle) / board.paddleWidth + (random.nextFloat() - 0.5f) * 0.4f
        val dx = if (helped) (goal.left + goal.right) / 2 - start.x else side.coerceIn(-0.8f, 0.8f)
        val dy = if (helped) (goal.top + goal.bottom) / 2 - start.y else -1f
        val length = sqrt(dx * dx + dy * dy)
        val ball = start.copy(vx = dx / length * board.speed, vy = dy / length * board.speed, aimed = helped)
        return board.copy(ball = ball, tries = tries, bumped = NO_ITEM)
    }

    private class Level(
        val blocks: Int,
        val asked: Int,
        val speed: Float,
    )

    private companion object {
        const val ROW: Float = 0.1f
        const val COLUMN: Float = 1f / BreakoutBoard.COLUMNS
        const val GAP: Float = 0.01f
        const val PADDLE: Float = 0.3f
        const val WIDE_PADDLE: Float = 0.45f
        const val PADDLE_STEP: Float = 0.14f
        const val REST_S: Float = 0.7f
        const val CALM_SPEED: Float = 0.3f
        const val TRIES: Int = 2
        val PLAIN = (1..19).map { PrizeSum(it, SumSign.PLUS, 0) }
        val LEVELS = listOf(Level(6, 3, 0.55f), Level(9, 4, 0.62f), Level(12, 5, 0.7f))
    }
}
