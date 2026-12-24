package pt.mataventuras.domain.play

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.mataventuras.domain.model.AgeBand

class PlayLanguageTest {
    @Test
    fun `every pack has its own words and no picture twice`() {
        PlayLanguage.entries.forEach { language ->
            assertTrue("$language", language.words.size >= 40)
            assertEquals("$language", language.words.size, language.words.distinctBy { it.picture }.size)
            assertEquals("$language", language.words.size, language.words.distinctBy { it.text }.size)
            assertTrue("$language", language.words.all { word -> word.syllables.all { it.isNotBlank() } })
        }
        assertNotEquals(PlayLanguage.PT_PT.words, PlayLanguage.PT_BR.words)
    }

    @Test
    fun `an unknown tag falls back to Portuguese from Portugal`() {
        assertEquals(PlayLanguage.PT_BR, PlayLanguage.of("PT-br"))
        assertEquals(PlayLanguage.PT_PT, PlayLanguage.of("de"))
    }

    @Test
    fun `prices follow the country`() {
        assertEquals("€1.05", PlayLanguage.EN.price(105))
        assertEquals("R$ 1,05", PlayLanguage.PT_BR.price(105))
        assertEquals("1,05 €", PlayLanguage.PT_PT.price(105))
        assertTrue(200 !in PlayLanguage.PT_BR.coins)
    }

    @Test
    fun `times run from one to twelve`() {
        assertEquals("12:00", PlayLanguage.EN.time(0))
        assertEquals("1:15", PlayLanguage.ES.time(75))
        assertEquals("11 h 30", PlayLanguage.FR.time(690))
    }

    @Test
    fun `capitals keep their accents`() {
        assertEquals("ÁRVORE", PlayLanguage.PT_PT.capital("árvore"))
        assertTrue('ñ' in PlayLanguage.ES.alphabet)
        assertTrue('ñ' !in PlayLanguage.FR.alphabet)
    }

    @Test
    fun `a worksheet repeats with its seed and prints on paper`() {
        PlayLanguage.entries.forEach { language ->
            AgeBand.entries.forEach { age ->
                (0L..20L).forEach { seed ->
                    val sheet = Worksheets.build(age, seed, language)
                    assertEquals(sheet, Worksheets.build(age, seed, language))
                    assertTrue("$age $sheet", sheet.size >= 5)
                    assertTrue(sheet.all { it.play is Play.Choice })
                }
            }
        }
    }

    @Test
    fun `coins follow the country`() {
        assertEquals("50 c", PlayLanguage.PT_PT.coin(50))
        assertEquals("2 €", PlayLanguage.FR.coin(200))
        assertEquals("R$ 1", PlayLanguage.PT_BR.coin(100))
    }
}
