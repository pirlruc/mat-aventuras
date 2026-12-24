package pt.mataventuras.domain.prize

import kotlin.random.Random

/**
 * The sign of a [PrizeSum].
 */
enum class SumSign {
    PLUS,
    MINUS,
    TIMES,
}

/**
 * One sum for ages 6–8.
 */
data class PrizeSum(
    val left: Int,
    val sign: SumSign,
    val right: Int,
) {
    val result: Int
        get() =
            when (sign) {
                SumSign.PLUS -> left + right
                SumSign.MINUS -> left - right
                SumSign.TIMES -> left * right
            }
}

/**
 * Sums that grow with the round: up to 10, then up to 20 with take-aways, then
 * the times tables of 2, 5, and 10.
 */
object PrizeSums {
    private val TABLES: List<Int> = listOf(2, 5, 10)
    private val NEAR: List<Int> = listOf(-3, -2, -1, 1, 2, 3)

    /**
     * A sum for [level]. Its result is never the result of [last].
     */
    fun next(
        random: Random,
        level: Int,
        last: PrizeSum? = null,
    ): PrizeSum = generateSequence { draw(random, level) }.first { it.result != last?.result }

    /**
     * [count] different answers in any order. One is the result of [sum].
     */
    fun options(
        random: Random,
        sum: PrizeSum,
        count: Int,
    ): List<Int> {
        val wrong = NEAR.map { sum.result + it }.filter { it >= 0 }.shuffled(random)
        return (wrong.take(count - 1) + sum.result).shuffled(random)
    }

    private fun draw(
        random: Random,
        level: Int,
    ): PrizeSum =
        when {
            level <= 0 -> plus(random, 5)
            level == 1 -> if (random.nextBoolean()) plus(random, 10) else minus(random)
            else -> hard(random)
        }

    private fun hard(random: Random): PrizeSum =
        when (random.nextInt(3)) {
            0 -> plus(random, 10)
            1 -> minus(random)
            else -> PrizeSum(random.other(TABLES, null), SumSign.TIMES, 1 + random.nextInt(9))
        }

    private fun plus(
        random: Random,
        most: Int,
    ): PrizeSum = PrizeSum(1 + random.nextInt(most), SumSign.PLUS, 1 + random.nextInt(most))

    private fun minus(random: Random): PrizeSum {
        val left = 5 + random.nextInt(14)
        return PrizeSum(left, SumSign.MINUS, 1 + random.nextInt(minOf(left, 9)))
    }
}
