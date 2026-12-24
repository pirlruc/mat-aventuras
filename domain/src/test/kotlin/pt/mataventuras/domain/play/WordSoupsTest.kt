package pt.mataventuras.domain.play

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.LearningModule

class WordSoupsTest {
    /** Checks many soups, because a clash between two words is rare. */
    @Test
    fun `no soup spells a word twice`() {
        PlayLanguage.entries.forEach { language ->
            repeat(4_000) { seed ->
                val deal = Deal(Random(seed), AgeBand.SIX_TO_EIGHT, seed % 4, language)
                val soup = GameMaker.make(GameType.WORD_SOUP, LearningModule.WORDS, deal).play as Play.Soup
                assertEquals("$language $seed", 2 + seed % 4 / 2, soup.paths.size)
            }
        }
    }
}
