package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.GeometricShape
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.text.Phrase
import pt.mataventuras.domain.text.TextId

/** Pairs to turn over. Each theme pairs different things. */
internal object MemoryGames {
    private fun size(deal: Deal): Int = if (deal.young) 2 + deal.level else 4 + (deal.level + 1) / 2

    private fun board(
        skill: LearningModule,
        game: GameType,
        ask: TextId,
        deal: Deal,
        pairs: List<Pair<Face, Face>>,
    ): Exercise {
        val cards = deal.mix(pairs.flatMapIndexed { key, (one, two) -> listOf(one to key, two to key) })
        return Exercise(
            skill = skill,
            game = game,
            key = "${pairs.map { "${it.first}" }.sorted()}",
            prompt = Phrase(ask),
            play = Play.Pairs(cards.map { it.first }, cards.map { it.second }),
        )
    }

    fun same(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val pictures = deal.some(COUNTABLE, size(deal)).map { Face.Picture(it) }
        return board(skill, GameType.PAIRS_SAME, TextId.PAIRS_SAME, deal, pictures.map { it to it })
    }

    fun quantity(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val counts = deal.some(1..if (deal.young) 6 else 12, size(deal))
        return board(
            skill,
            GameType.PAIRS_QUANTITY,
            TextId.PAIRS_QUANTITY,
            deal,
            counts.map { Face.Number(it) to Face.Dots(it) },
        )
    }

    fun shadow(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val shapes = deal.some(GeometricShape.entries, size(deal))
        val pairs = shapes.map { Face.Shape(it, deal.pick(Paint.entries)) to Face.Shape(it, shadow = true) }
        return board(skill, GameType.PAIRS_SHADOW, TextId.PAIRS_SHADOW, deal, pairs)
    }

    fun belong(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val pairs = deal.some(MATES, size(deal)).map { (one, two) -> Face.Picture(one) to Face.Picture(two) }
        return board(skill, GameType.PAIRS_BELONG, TextId.PAIRS_BELONG, deal, pairs)
    }

    fun letter(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val letters = deal.some(deal.language.alphabet.toList(), size(deal)).map { "$it" }
        val pairs = letters.map { Face.Text(deal.language.capital(it)) to Face.Text(it) }
        return board(skill, GameType.PAIRS_LETTER, TextId.PAIRS_LETTER, deal, pairs)
    }

    /** Every sum has its own total, so no card fits two others. */
    fun sum(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val pairs =
            deal.some(4..20, size(deal)).map { total ->
                val part = deal.roll(1 until total)
                Face.Text("$part + ${total - part}") to Face.Number(total)
            }
        return board(skill, GameType.PAIRS_SUM, TextId.PAIRS_SUM, deal, pairs)
    }

    fun word(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val pairs = deal.some(deal.language.words, size(deal)).map { Face.Picture(it.picture) to Face.Text(it.text) }
        return board(skill, GameType.PAIRS_WORD, TextId.PAIRS_WORD, deal, pairs)
    }
}
