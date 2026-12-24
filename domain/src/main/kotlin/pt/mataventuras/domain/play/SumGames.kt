package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.text.Phrase
import pt.mataventuras.domain.text.TextId

/** Adding, taking away, and stories. */
internal object SumGames {
    /** Two parts. Ages 3 to 5 stay within ten. */
    private fun parts(deal: Deal): Pair<Int, Int> {
        if (deal.young) {
            val total = deal.roll(2..listOf(5, 7, 10, 10)[deal.level])
            val first = deal.roll(1 until total)
            return first to total - first
        }
        val top = listOf(10, 20, 40, 50)[deal.level]
        return deal.roll(2..top) to deal.roll(2..top)
    }

    private fun dots(vararg counts: Int): Scene = Scene.Groups(counts.map { Scene.Group(Face.Dots(1), it) })

    fun sum(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val (a, b) = parts(deal)
        return Exercise(
            skill = skill,
            game = GameType.SUM,
            key = "$a+$b",
            prompt = Phrase(TextId.PLAIN, "$a + $b = ?"),
            spoken = Phrase(TextId.SUM_SAY, a, b),
            play = deal.numbers(a + b, 0..a + b + 10),
            scene = if (deal.young) dots(a, b) else Scene.None,
        )
    }

    fun sumPicture(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val (a, b) = parts(deal)
        val (one, two) = deal.some(COUNTABLE, 2)
        return Exercise(
            skill = skill,
            game = GameType.SUM_PICTURE,
            key = "$one$a$two$b",
            prompt = Phrase(TextId.SUM_PICTURE),
            play = deal.numbers(a + b, 1..10),
            scene = Scene.Groups(listOf(Scene.Group(Face.Picture(one), a), Scene.Group(Face.Picture(two), b))),
        )
    }

    fun missingPart(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val (a, b) = parts(deal)
        return Exercise(
            skill = skill,
            game = GameType.MISSING_PART,
            key = "$a+?=${a + b}",
            prompt = Phrase(TextId.PLAIN, "$a + ? = ${a + b}"),
            spoken = Phrase(TextId.PART_SAY, a, a + b),
            play = deal.numbers(b, 0..b + 10),
        )
    }

    fun check(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val (a, b) = parts(deal)
        val right = deal.coin()
        val minus = skill == LearningModule.SUBTRACTION
        val answer = if (minus) a else a + b
        val shown = if (right) answer else deal.near(answer, 0..answer + 10, 1).single()
        val line = if (minus) "${a + b} − $b = $shown" else "$a + $b = $shown"
        return Exercise(
            skill = skill,
            game = GameType.CHECK_SUM,
            key = line,
            prompt = Phrase(TextId.TRUE_ASK),
            play = deal.yesNo(right),
            scene = Scene.Big(Face.Text(line)),
        )
    }

    fun difference(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val (left, taken) = parts(deal)
        val start = left + taken
        return Exercise(
            skill = skill,
            game = GameType.DIFFERENCE,
            key = "$start-$taken",
            prompt = Phrase(TextId.PLAIN, "$start − $taken = ?"),
            spoken = Phrase(TextId.MINUS_SAY, start, taken),
            play = deal.numbers(left, 0..start),
        )
    }

    fun takeAway(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val total = deal.roll(6 + deal.level..10 + 2 * deal.level)
        val taken = deal.roll(2..total - 2)
        val picture = deal.pick(COUNTABLE)
        return Exercise(
            skill = skill,
            game = GameType.TAKE_AWAY,
            key = "$picture$total-$taken",
            prompt = Phrase(TextId.TAKE_AWAY),
            play = deal.numbers(total - taken, 0..total),
            scene = Scene.Groups(listOf(Scene.Group(Face.Picture(picture), total, taken))),
        )
    }

    /** A story for the skill. Word problems mix all four. */
    fun story(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val kind = if (skill in STORIES) skill else deal.pick(STORIES.keys.toList())
        val id = deal.pick(STORIES.getValue(kind))
        val (first, second, answer) =
            when (kind) {
                LearningModule.ADDITION -> parts(deal).let { (a, b) -> Triple(a, b, a + b) }
                LearningModule.SUBTRACTION -> parts(deal).let { (a, b) -> Triple(a + b, b, a) }
                LearningModule.MULTIPLICATION -> factors(deal).let { (a, b) -> Triple(a, b, a * b) }
                else -> factors(deal).let { (a, b) -> Triple(a * b, a, b) }
            }
        return Exercise(
            skill = skill,
            game = GameType.STORY,
            key = "$id$first,$second",
            prompt = Phrase(id, first, second),
            play = deal.numbers(answer, 0..answer + 10),
        )
    }

    /** Two factors that grow with the level. */
    fun factors(deal: Deal): Pair<Int, Int> {
        val top = listOf(5, 6, 9, 10)[deal.level]
        return deal.roll(2..top) to deal.roll(2..top)
    }

    private val STORIES: Map<LearningModule, List<TextId>> =
        mapOf(
            LearningModule.ADDITION to
                listOf(
                    TextId.STORY_ADD_APPLES,
                    TextId.STORY_ADD_BIRDS,
                    TextId.STORY_ADD_CARS,
                    TextId.STORY_ADD_PAGES,
                ),
            LearningModule.SUBTRACTION to
                listOf(
                    TextId.STORY_SUB_COINS,
                    TextId.STORY_SUB_CAKES,
                    TextId.STORY_SUB_CARDS,
                    TextId.STORY_SUB_BUS,
                ),
            LearningModule.MULTIPLICATION to
                listOf(TextId.STORY_MUL_BAGS, TextId.STORY_MUL_FROG, TextId.STORY_MUL_TABLES),
            LearningModule.DIVISION to
                listOf(TextId.STORY_DIV_COOKIES, TextId.STORY_DIV_TEAMS, TextId.STORY_DIV_FROG),
        )
}
