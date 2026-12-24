package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.text.Phrase
import pt.mataventuras.domain.text.TextId

/** Letters, words, and claps. Every word comes from the pack of the chosen language. */
internal object WordGames {
    private fun capital(
        deal: Deal,
        text: String,
    ): Face = Face.Text(deal.language.capital(text))

    fun findLetter(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val letters = deal.some(deal.language.alphabet.toList(), 4).map { it.toString() }
        return Exercise(
            skill = skill,
            game = GameType.FIND_LETTER,
            key = letters.first(),
            prompt = Phrase(TextId.LETTER_FIND, deal.language.capital(letters.first())),
            play = deal.choice(capital(deal, letters.first()), letters.drop(1).map { capital(deal, it) }),
        )
    }

    fun smallLetter(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val letters = deal.some(deal.language.alphabet.toList(), 4).map { it.toString() }
        return Exercise(
            skill = skill,
            game = GameType.SMALL_LETTER,
            key = letters.first(),
            prompt = Phrase(TextId.LETTER_SMALL),
            play = deal.choice(Face.Text(letters.first()), letters.drop(1).map { Face.Text(it) }),
            scene = Scene.Big(capital(deal, letters.first())),
        )
    }

    fun firstLetter(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val word = deal.pick(deal.language.words.filter { it.text.first() in deal.language.alphabet })
        val letter = word.text.first()
        val wrong = deal.some(deal.language.alphabet.toList() - letter, 3)
        return Exercise(
            skill = skill,
            game = GameType.FIRST_LETTER,
            key = word.text,
            prompt = Phrase(TextId.LETTER_FIRST),
            spoken = Phrase(TextId.LETTER_FIRST_SAY, word.text),
            play = deal.choice(capital(deal, "$letter"), wrong.map { capital(deal, "$it") }),
            scene = Scene.Big(Face.Picture(word.picture)),
        )
    }

    fun nextLetter(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val alphabet = deal.language.alphabet
        val at = deal.roll(0..alphabet.length - 2)
        val near = (maxOf(0, at - 3)..minOf(alphabet.lastIndex, at + 4)).filter { it != at + 1 && it != at }
        return Exercise(
            skill = skill,
            game = GameType.NEXT_LETTER,
            key = "${alphabet[at]}",
            prompt = Phrase(TextId.LETTER_AFTER, deal.language.capital("${alphabet[at]}")),
            play =
                deal.choice(
                    capital(deal, "${alphabet[at + 1]}"),
                    deal.some(near, 3).map { capital(deal, "${alphabet[it]}") },
                ),
        )
    }

    fun letterGap(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val word = deal.pick(deal.language.words.filter { it.text.length in 3..5 + deal.level })
        val hole = deal.roll(word.text.indices)
        val letters = word.text.map { deal.language.capital("$it") }
        val wrong = deal.some(deal.language.alphabet.map { deal.language.capital("$it") } - letters.toSet(), 3)
        return Exercise(
            skill = skill,
            game = GameType.LETTER_GAP,
            key = "${word.text}$hole",
            prompt = Phrase(TextId.LETTER_HOLE),
            spoken = Phrase(TextId.LETTER_HOLE_SAY, word.text),
            play = deal.choice(Face.Text(letters[hole]), wrong.map { Face.Text(it) }),
            scene = Scene.Word(word.picture, letters.mapIndexed { i, letter -> letter.takeIf { i != hole } }),
        )
    }

    fun namePicture(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val words = deal.some(deal.language.words, 4)
        return Exercise(
            skill = skill,
            game = GameType.NAME_PICTURE,
            key = words.first().text,
            prompt = Phrase(TextId.WORD_NAME),
            play = deal.choice(Face.Text(words.first().text), words.drop(1).map { Face.Text(it.text) }),
            scene = Scene.Big(Face.Picture(words.first().picture)),
        )
    }

    /** The word is read, not heard, so the voice only says what to do. */
    fun findPicture(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val words = deal.some(deal.language.words, 4)
        return Exercise(
            skill = skill,
            game = GameType.FIND_PICTURE,
            key = words.first().text,
            prompt = Phrase(TextId.WORD_WHERE),
            play = deal.choice(Face.Picture(words.first().picture), words.drop(1).map { Face.Picture(it.picture) }),
            scene = Scene.Big(Face.Text(words.first().text)),
        )
    }

    fun buildWord(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val word = deal.pick(deal.language.words.filter { it.text.length in 3..4 + deal.level })
        val order = word.text.map { capital(deal, "$it") }
        return Exercise(
            skill = skill,
            game = GameType.BUILD_WORD,
            key = word.text,
            prompt = Phrase(TextId.WORD_BUILD),
            play = Play.Order(deal.mix(order), order),
            scene = Scene.Big(Face.Picture(word.picture)),
        )
    }

    fun firstSyllable(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val split = deal.language.words.filter { it.syllables.size > 1 }
        val word = deal.pick(split)
        val answer = word.syllables.first()
        val wrong = deal.some(split.map { it.syllables.first() }.distinct() - answer, 3)
        return Exercise(
            skill = skill,
            game = GameType.FIRST_SYLLABLE,
            key = word.text,
            prompt = Phrase(TextId.SYLLABLE_FIRST),
            play = deal.choice(capital(deal, answer), wrong.map { capital(deal, it) }),
            scene = Scene.Big(Face.Picture(word.picture)),
        )
    }

    fun buildSyllables(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val word = deal.pick(deal.language.words.filter { it.syllables.size > 1 })
        val order = word.syllables.map { capital(deal, it) }
        return Exercise(
            skill = skill,
            game = GameType.BUILD_SYLLABLES,
            key = word.text,
            prompt = Phrase(TextId.SYLLABLE_BUILD),
            play = Play.Order(deal.mix(order), order),
            scene = Scene.Big(Face.Picture(word.picture)),
        )
    }

    fun claps(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val word = deal.pick(deal.language.words)
        return Exercise(
            skill = skill,
            game = GameType.CLAPS,
            key = word.text,
            prompt = Phrase(TextId.CLAP_COUNT, word.text),
            play = deal.numbers(word.syllables.size, 1..5),
            scene = Scene.Big(Face.Picture(word.picture)),
        )
    }

    fun compareClaps(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val long = deal.pick(deal.language.words.filter { it.syllables.size > 2 })
        val short = deal.some(deal.language.words.filter { it.syllables.size < long.syllables.size }, 2)
        val (one, two) = short
        return Exercise(
            skill = skill,
            game = GameType.COMPARE_CLAPS,
            key = "${long.text}${short.map { it.text }.sorted()}",
            prompt = Phrase(TextId.CLAP_MORE),
            play =
                deal.choice(
                    Face.Picture(long.picture),
                    listOf(Face.Picture(one.picture), Face.Picture(two.picture)),
                ),
        )
    }

    /** Pictures stand for letters. All letters of the word differ, so the code is clear. */
    fun wordCipher(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val words =
            deal.language.words.filter { it.text.length in 3..5 && it.text.toSet().size == it.text.length }
        val word = deal.pick(words)
        val wrong = deal.some(words - word, 3)
        val pictures = deal.some(COUNTABLE, word.text.length)
        val code = word.text.map { capital(deal, "$it") }.zip(pictures.map { Face.Picture(it) })
        return Exercise(
            skill = skill,
            game = GameType.WORD_CIPHER,
            key = word.text,
            prompt = Phrase(TextId.CIPHER_WORD),
            play = deal.choice(capital(deal, word.text), wrong.map { capital(deal, it.text) }),
            scene = Scene.Cipher(deal.mix(code.map { (letter, picture) -> picture to letter }), code.map { it.second }),
        )
    }
}
