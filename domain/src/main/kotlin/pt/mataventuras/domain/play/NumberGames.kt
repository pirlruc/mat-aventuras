package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.GeometricShape
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.text.Phrase
import pt.mataventuras.domain.text.TextId

/** Counting, reading, comparing, and ordering numbers. */
internal object NumberGames {
    /** Largest number for the band. It grows with the level. */
    private fun top(deal: Deal): Int =
        if (deal.young) listOf(5, 7, 10, 10)[deal.level] else listOf(20, 50, 100, 100)[deal.level]

    fun countPictures(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val count = deal.roll(1..top(deal))
        val picture = deal.pick(COUNTABLE)
        return Exercise(
            skill = skill,
            game = GameType.COUNT_PICTURES,
            key = "$picture$count",
            prompt = Phrase(TextId.COUNT_ASK),
            play = deal.numbers(count, 1..10),
            scene = Scene.Groups(listOf(Scene.Group(Face.Picture(picture), count))),
        )
    }

    fun countMatch(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val count = deal.roll(1..top(deal))
        val wrong = deal.near(count, 1..10, 3).map { Face.Dots(it) }
        return Exercise(
            skill = skill,
            game = GameType.COUNT_MATCH,
            key = "$count",
            prompt = if (count == 1) Phrase(TextId.COUNT_MATCH_ONE) else Phrase(TextId.COUNT_MATCH, count),
            play = deal.choice(Face.Dots(count), wrong),
        )
    }

    fun countCompare(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val counts = deal.some(1..top(deal), 3)
        val more = deal.coin()
        val answer = if (more) counts.max() else counts.min()
        return Exercise(
            skill = skill,
            game = GameType.COUNT_COMPARE,
            key = "$more${counts.sorted()}",
            prompt = Phrase(if (more) TextId.COUNT_MORE else TextId.COUNT_FEWER),
            play = deal.choice(Face.Dots(answer), (counts - answer).map { Face.Dots(it) }),
        )
    }

    fun findNumber(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val value = deal.roll(0..top(deal))
        return Exercise(
            skill = skill,
            game = GameType.FIND_NUMBER,
            key = "$value",
            prompt = Phrase(TextId.NUMBER_FIND, value),
            play = deal.numbers(value, 0..10),
        )
    }

    fun neighbour(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val after = deal.coin()
        val shown = deal.roll(1 until top(deal))
        val answer = if (after) shown + 1 else shown - 1
        return Exercise(
            skill = skill,
            game = GameType.NEIGHBOUR,
            key = "$after$shown",
            prompt = Phrase(if (after) TextId.NUMBER_AFTER else TextId.NUMBER_BEFORE, shown),
            play = deal.numbers(answer, 0..top(deal)),
            scene = Scene.Big(Face.Number(shown)),
        )
    }

    fun compare(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val values = deal.some(0..top(deal), if (deal.young) 3 else 4)
        val biggest = deal.coin()
        val answer = if (biggest) values.max() else values.min()
        return Exercise(
            skill = skill,
            game = GameType.COMPARE_NUMBERS,
            key = "$biggest${values.sorted()}",
            prompt = Phrase(if (biggest) TextId.NUMBER_BIGGEST else TextId.NUMBER_SMALLEST),
            play = deal.choice(Face.Number(answer), (values - answer).map { Face.Number(it) }),
        )
    }

    /** Ages 3 to 5 join dots that follow each other. Ages 6 to 8 order mixed numbers. */
    fun order(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val size = 4 + deal.level / 2
        val up = deal.young || deal.coin()
        val sorted =
            if (deal.young) {
                val start = deal.roll(1..(11 - size))
                (start until start + size).toList()
            } else {
                deal.some(0..top(deal), size).sorted()
            }
        val order = (if (up) sorted else sorted.reversed()).map { Face.Number(it) }
        val prompt =
            when {
                deal.young -> TextId.ORDER_DOTS
                up -> TextId.ORDER_UP
                else -> TextId.ORDER_DOWN
            }
        return Exercise(
            skill = skill,
            game = GameType.ORDER_NUMBERS,
            key = "$up$sorted",
            prompt = Phrase(prompt),
            play = Play.Order(deal.mix(order), order),
        )
    }

    /** The next number of a line that grows or shrinks by the same step. */
    fun line(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val line = steps(deal)
        return Exercise(
            skill = skill,
            game = GameType.NUMBER_LINE,
            key = "$line",
            prompt = Phrase(TextId.SEQUENCE_NEXT),
            play = deal.numbers(line.last(), 0..line.max() + 5),
            scene = Scene.Grid(line.dropLast(1).map { Face.Number(it) } + null, line.size),
        )
    }

    /** The same line with a hole inside it. */
    fun gap(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val line = steps(deal)
        val hole = deal.roll(1..line.size - 2)
        return Exercise(
            skill = skill,
            game = GameType.NUMBER_GAP,
            key = "$line$hole",
            prompt = Phrase(TextId.SEQUENCE_GAP),
            play = deal.numbers(line[hole], 0..line.max() + 5),
            scene = Scene.Grid(line.mapIndexed { i, n -> if (i == hole) null else Face.Number(n) }, line.size),
        )
    }

    private fun steps(deal: Deal): List<Int> {
        val step = deal.pick(if (deal.young) listOf(1, 1, 2) else listOf(2, 3, 4, 5, 10))
        val start = deal.roll(if (deal.young) 0..4 else 0..top(deal) / 2)
        val line = List(LINE) { start + it * step }
        return if (deal.level > 0 && deal.coin()) line.reversed() else line
    }

    /** Every copy of one number or one shape in a grid. */
    fun hunt(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val columns = if (deal.young) 3 + deal.level / 2 else 4 + deal.level / 2
        val cells = columns * columns
        val homes = deal.some(0 until cells, deal.roll(2..columns)).sorted()
        val paths = homes.map { listOf(it) }
        if (skill == LearningModule.SHAPES) {
            val target = deal.pick(GeometricShape.entries)
            val others = GeometricShape.entries - target
            val grid =
                List(cells) {
                    Face.Shape(if (it in homes) target else deal.pick(others), deal.pick(Paint.entries))
                }
            return Exercise(
                skill = skill,
                game = GameType.HUNT,
                key = "$target$homes",
                prompt = Phrase(TextId.SOUP_SHAPES),
                play = Play.Soup(grid, columns, paths),
                scene = Scene.Big(Face.Shape(target, shadow = true)),
            )
        }
        val top = if (deal.young) 9 else 99
        val target = deal.roll(1..top)
        val others = deal.near(target, 1..top, 8)
        return Exercise(
            skill = skill,
            game = GameType.HUNT,
            key = "$target$homes",
            prompt = Phrase(TextId.NUMBER_FIND_ALL, target),
            play =
                Play.Soup(
                    List(cells) {
                        Face.Number(
                            if (it in
                                homes
                            ) {
                                target
                            } else {
                                deal.pick(others)
                            },
                        )
                    },
                    columns,
                    paths,
                ),
        )
    }

    fun sortEven(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val values = deal.some(1..top(deal), 5)
        return Exercise(
            skill = skill,
            game = GameType.SORT_EVEN,
            key = "${values.sorted()}",
            prompt = Phrase(TextId.SORT_EVEN),
            play =
                Play.Sort(
                    baskets = listOf(Face.Label(TextId.EVEN), Face.Label(TextId.ODD)),
                    items = values.map { Face.Number(it) },
                    home = values.map { it % 2 },
                ),
        )
    }

    private const val LINE = 5
}
