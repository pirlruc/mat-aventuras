package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.text.Phrase
import pt.mataventuras.domain.text.TextId

/** Patterns, odd ones out, picture puzzles, and ciphers. */
internal object LogicGames {
    private val RULES = listOf(listOf(0, 1), listOf(0, 0, 1), listOf(0, 1, 1), listOf(0, 1, 2), listOf(0, 1, 2, 1))

    fun pattern(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val row = row(deal, PATTERN)
        return Exercise(
            skill = skill,
            game = GameType.PATTERN,
            key = "$row",
            prompt = Phrase(TextId.SEQUENCE_NEXT),
            play = pictures(deal, row.last(), row),
            scene = Scene.Grid(row.dropLast(1).map { Face.Picture(it) } + null, PATTERN),
        )
    }

    fun patternGap(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val row = row(deal, PATTERN + 1)
        val hole = deal.roll(2..PATTERN - 1)
        return Exercise(
            skill = skill,
            game = GameType.PATTERN_GAP,
            key = "$row$hole",
            prompt = Phrase(TextId.PATTERN_GAP),
            play = pictures(deal, row[hole], row),
            scene = Scene.Grid(row.mapIndexed { i, p -> if (i == hole) null else Face.Picture(p) }, PATTERN + 1),
        )
    }

    private fun row(
        deal: Deal,
        length: Int,
    ): List<String> {
        val rule = RULES[deal.roll(0..deal.level + 1)]
        val pictures = deal.some(COUNTABLE, 3)
        return List(length) { pictures[rule[it % rule.size]] }
    }

    /** The pictures of the row and one that is not in it. */
    private fun pictures(
        deal: Deal,
        answer: String,
        row: List<String>,
    ): Play.Choice {
        val other = deal.pick(COUNTABLE - row.toSet())
        return deal.choice(Face.Picture(answer), (row.toSet() - answer + other).map { Face.Picture(it) })
    }

    fun oddLook(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val (same, odd) = deal.shapes(2)
        val options = deal.mix(List(ODD_OF - 1) { same } + odd)
        return Exercise(
            skill = skill,
            game = GameType.ODD_LOOK,
            key = "$same$odd",
            prompt = Phrase(TextId.ODD_LOOK),
            play = Play.Choice(options, options.indexOf(odd)),
        )
    }

    fun oddKind(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val (kind, other) = deal.some(KINDS, 2)
        val odd = deal.pick(other)
        val same = deal.some(kind, ODD_OF - 1)
        return Exercise(
            skill = skill,
            game = GameType.ODD_KIND,
            key = "$odd${same.sorted()}",
            prompt = Phrase(TextId.ODD_KIND),
            play = deal.choice(Face.Picture(odd), same.map { Face.Picture(it) }),
        )
    }

    fun belong(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val pairs = deal.some(MATES, 4)
        val (shown, answer) = pairs.first()
        return Exercise(
            skill = skill,
            game = GameType.BELONG,
            key = shown,
            prompt = Phrase(TextId.BELONG_ASK),
            play = deal.choice(Face.Picture(answer), pairs.drop(1).map { Face.Picture(it.second) }),
            scene = Scene.Big(Face.Picture(shown)),
        )
    }

    /** What is the picture worth? Younger children add equal pictures, older ones solve two lines. */
    fun puzzle(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val (one, two) = deal.some(COUNTABLE, 2)
        val a = deal.roll(if (deal.young) 1..3 + deal.level / 2 else 2..5 + deal.level * 2)
        val b = deal.roll(if (deal.young) 1..3 else 2..9)
        val times = skill == LearningModule.MULTIPLICATION
        val first = if (times) "$one × 2 = ${a * 2}" else "$one + $one = ${a + a}"
        val second = if (times) "$one × $two = ${a * b}" else "$one + $two = ${a + b}"
        val lines = if (deal.young) listOf(first) else listOf(first, second)
        val asked = if (deal.young) one else two
        val answer = if (deal.young) a else b
        return Exercise(
            skill = skill,
            game = GameType.PUZZLE,
            key = "$lines",
            prompt = Phrase(TextId.PUZZLE_ASK),
            play = deal.numbers(answer, 1..answer + 5),
            scene = Scene.Grid(lines.map { Face.Text(it) } + Face.Text("$asked = ?"), 1),
        )
    }

    /** Pictures stand for numbers. Older children add or multiply them. */
    fun cipher(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val pictures = deal.some(COUNTABLE, 4)
        val values = deal.some(1..9, 4)
        val legend = pictures.zip(values)
        val code = deal.some(legend, if (deal.young) 1 else 2)
        val times = skill == LearningModule.MULTIPLICATION
        val answer = if (times) code[0].second * code[1].second else code.sumOf { it.second }
        val sign = Face.Text(if (times) "×" else "+")
        val shown =
            code.flatMapIndexed {
                i,
                (picture, _),
                ->
                listOfNotNull(sign.takeIf { i > 0 }, Face.Picture(picture))
            }
        return Exercise(
            skill = skill,
            game = GameType.CIPHER,
            key = "$code",
            prompt = Phrase(TextId.CIPHER_NUMBER),
            play = deal.numbers(answer, 1..maxOf(9, answer + 5)),
            scene = Scene.Cipher(legend.map { (p, v) -> Face.Picture(p) to Face.Number(v) }, shown),
        )
    }

    private const val PATTERN = 6
    private const val ODD_OF = 4

    /** Families that a small child can name. */
    private val KINDS: List<List<String>> =
        listOf(
            listOf("🐶", "🐱", "🐰", "🐻", "🦁", "🐮"),
            listOf("🍎", "🍌", "🍇", "🍓", "🍐", "🍊"),
            listOf("🚗", "🚌", "🚲", "🚂", "✈️", "🚜"),
            listOf("👕", "👖", "🧦", "👗", "🧥", "🧢"),
            listOf("🎹", "🥁", "🎸", "🎺", "🎻"),
            listOf("⚽", "🏀", "🎾", "🏐", "🏈"),
        )
}

/** Things that go together. No picture is used twice. */
internal val MATES: List<Pair<String, String>> =
    listOf(
        "🐶" to "🦴",
        "🐝" to "🍯",
        "🐰" to "🥕",
        "🐵" to "🍌",
        "🐟" to "🌊",
        "🐦" to "🪺",
        "🔑" to "🔒",
        "🌧️" to "☂️",
        "🦷" to "🪥",
        "👣" to "👟",
        "✏️" to "📓",
        "🚀" to "🌙",
        "🐄" to "🥛",
        "🐔" to "🥚",
        "🐭" to "🧀",
        "🕷️" to "🕸️",
        "⛄" to "🧣",
        "🚒" to "🔥",
        "🎂" to "🕯️",
        "🚂" to "🛤️",
    )
