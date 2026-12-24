package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.text.Phrase
import pt.mataventuras.domain.text.TextId

/** Times tables, sharing, and fractions. */
internal object PartGames {
    fun product(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val (a, b) = SumGames.factors(deal)
        return Exercise(
            skill = skill,
            game = GameType.PRODUCT,
            key = "${a}x$b",
            prompt = Phrase(TextId.PLAIN, "$a × $b = ?"),
            spoken = Phrase(TextId.TIMES_SAY, a, b),
            play = deal.choice(Face.Number(a * b), tableNeighbours(deal, a, b).map { Face.Number(it) }),
        )
    }

    /** Wrong answers from the same tables, which are the mistakes children make. */
    private fun tableNeighbours(
        deal: Deal,
        a: Int,
        b: Int,
    ): List<Int> {
        val close = setOf(a * (b + 1), a * (b - 1), (a + 1) * b, (a - 1) * b, a + b, a * b + 1) - a * b
        return deal.some(close, 3)
    }

    fun missingFactor(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val (a, b) = SumGames.factors(deal)
        return Exercise(
            skill = skill,
            game = GameType.MISSING_FACTOR,
            key = "${a}x?=${a * b}",
            prompt = Phrase(TextId.PLAIN, "$a × ? = ${a * b}"),
            spoken = Phrase(TextId.FACTOR_SAY, a, a * b),
            play = deal.numbers(b, 1..10),
        )
    }

    fun array(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val rows = deal.roll(2..3 + deal.level / 2)
        val columns = deal.roll(2..5)
        val picture = deal.pick(COUNTABLE)
        return Exercise(
            skill = skill,
            game = GameType.ARRAY,
            key = "$picture${rows}x$columns",
            prompt = Phrase(TextId.ARRAY_ASK),
            play =
                deal.choice(
                    Face.Number(rows * columns),
                    tableNeighbours(deal, rows, columns).map { Face.Number(it) },
                ),
            scene = Scene.Grid(List(rows * columns) { Face.Picture(picture) }, columns),
        )
    }

    fun quotient(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val (a, b) = SumGames.factors(deal)
        return Exercise(
            skill = skill,
            game = GameType.QUOTIENT,
            key = "${a * b}:$a",
            prompt = Phrase(TextId.PLAIN, "${a * b} ÷ $a = ?"),
            spoken = Phrase(TextId.DIVIDE_SAY, a * b, a),
            play = deal.numbers(b, 1..10),
        )
    }

    fun share(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val friends = deal.roll(2..4)
        val each = deal.roll(2..5)
        val picture = deal.pick(COUNTABLE)
        return Exercise(
            skill = skill,
            game = GameType.SHARE,
            key = "$picture${friends * each}:$friends",
            prompt = Phrase(TextId.SHARE_ASK, friends),
            play = deal.numbers(each, 1..8),
            scene = Scene.Groups(listOf(Scene.Group(Face.Picture(picture), friends * each))),
        )
    }

    fun findPart(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val targets = if (deal.level == 0) PARTS.filterKeys { it.parts <= 4 } else PARTS
        val answer = deal.pick(targets.keys.toList())
        val wrong = PARTS.keys.filter { it.share() != answer.share() }.distinctBy { it.share() }
        return Exercise(
            skill = skill,
            game = GameType.FIND_PART,
            key = "$answer",
            prompt = Phrase(PARTS.getValue(answer)),
            play = deal.choice(answer, wrong),
        )
    }

    fun partOf(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val (id, by) = deal.pick(listOf(TextId.HALF_OF to 2, TextId.THIRD_OF to 3, TextId.QUARTER_OF to 4))
        val answer = deal.roll(1..5 + deal.level * 2)
        return Exercise(
            skill = skill,
            game = GameType.PART_OF,
            key = "${answer * by}/$by",
            prompt = Phrase(id, answer * by),
            play = deal.numbers(answer, 1..12),
        )
    }

    fun compareParts(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val pies = deal.some(COMPARED, 3).sortedBy { it.share() }
        return Exercise(
            skill = skill,
            game = GameType.COMPARE_PARTS,
            key = "$pies",
            prompt = Phrase(TextId.PIE_MORE),
            play = deal.choice(pies.last(), pies.dropLast(1)),
        )
    }

    private fun Face.Pie.share(): Double = filled.toDouble() / parts

    private val PARTS: Map<Face.Pie, TextId> =
        mapOf(
            Face.Pie(2, 1) to TextId.PIE_HALF,
            Face.Pie(3, 1) to TextId.PIE_THIRD,
            Face.Pie(4, 1) to TextId.PIE_QUARTER,
            Face.Pie(4, 3) to TextId.PIE_THREE_QUARTERS,
            Face.Pie(4, 2) to TextId.PIE_HALF,
            Face.Pie(6, 3) to TextId.PIE_HALF,
            Face.Pie(6, 2) to TextId.PIE_THIRD,
            Face.Pie(8, 2) to TextId.PIE_QUARTER,
            Face.Pie(8, 6) to TextId.PIE_THREE_QUARTERS,
        )

    /** Every one covers a different share, so one is always the largest. */
    private val COMPARED: List<Face.Pie> =
        listOf(
            Face.Pie(6, 1),
            Face.Pie(4, 1),
            Face.Pie(3, 1),
            Face.Pie(5, 2),
            Face.Pie(2, 1),
            Face.Pie(3, 2),
            Face.Pie(4, 3),
            Face.Pie(6, 5),
        )
}
