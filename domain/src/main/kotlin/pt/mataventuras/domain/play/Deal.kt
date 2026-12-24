package pt.mataventuras.domain.play

import kotlin.random.Random
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.GeometricShape

/** Everything a maker may use to draw one question. */
class Deal(
    private val random: Random,
    val age: AgeBand,
    val level: Int,
    val language: PlayLanguage,
) {
    /** True for ages 3 to 5. */
    val young: Boolean get() = age == AgeBand.THREE_TO_FIVE

    /** A whole number in [range]. */
    fun roll(range: IntRange): Int = random.nextInt(range.first, range.last + 1)

    /** Heads or tails. */
    fun coin(): Boolean = random.nextBoolean()

    /** One item of [list]. */
    fun <T> pick(list: List<T>): T = list[random.nextInt(list.size)]

    /** [count] different items of [list]. */
    fun <T> some(
        list: Iterable<T>,
        count: Int,
    ): List<T> = list.shuffled(random).take(count)

    /** [list] in another order. */
    fun <T> mix(list: Iterable<T>): List<T> = list.shuffled(random)

    /** A choice with [answer] hidden among [wrong]. */
    fun choice(
        answer: Face,
        wrong: List<Face>,
    ): Play.Choice {
        val options = mix(wrong + answer)
        return Play.Choice(options, options.indexOf(answer))
    }

    /** A choice between [answer] and three numbers close to it, so a guess needs thought. */
    fun numbers(
        answer: Int,
        range: IntRange,
        wrongs: Int = 3,
    ): Play.Choice = choice(Face.Number(answer), near(answer, range, wrongs).map { Face.Number(it) })

    /** [count] different numbers close to [answer]. Goes above [range] only when it is too small. */
    fun near(
        answer: Int,
        range: IntRange,
        count: Int,
    ): List<Int> {
        val inside = range.filter { it != answer }.sortedBy { kotlin.math.abs(it - answer) }.take(count * 2)
        val above = generateSequence(maxOf(range.last, answer) + 1) { it + 1 }
        return some(inside, count) + above.take(count - minOf(count, inside.size))
    }

    /** [count] different shapes with a colour each. */
    fun shapes(count: Int): List<Face.Shape> =
        some(GeometricShape.entries, count).zip(some(Paint.entries, count)) { shape, paint -> Face.Shape(shape, paint) }

    /** A choice for a yes-or-no question. The order never changes, so it can be learnt. */
    fun yesNo(yes: Boolean): Play.Choice =
        Play.Choice(
            listOf(
                Face.Label(pt.mataventuras.domain.text.TextId.YES),
                Face.Label(pt.mataventuras.domain.text.TextId.NO),
            ),
            if (yes) 0 else 1,
        )
}

/** Pictures that are easy to count. */
internal val COUNTABLE: List<String> =
    listOf("🍎", "🐟", "🌸", "⭐", "🚗", "🐥", "🍓", "⚽", "🎈", "🍪", "🐞", "🧸")
