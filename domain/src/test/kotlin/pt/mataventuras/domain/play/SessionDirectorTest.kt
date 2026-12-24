package pt.mataventuras.domain.play

import io.kotest.property.Arb
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionDirectorTest {
    /** Sixty questions of a category at one level, in any pack. */
    private fun deals(check: (PlayCategory, List<Exercise>) -> Unit) =
        runBlocking<Unit> {
            checkAll(300, Arb.enum<PlayCategory>(), Arb.enum<PlayLanguage>(), Arb.int(0..3), Arb.long()) {
                category,
                language,
                level,
                seed,
                ->
                val director = SessionDirector(category, language, random = Random(seed))
                check(category, List(60) { director.next(level) })
            }
        }

    @Test
    fun `the same game type never comes twice in a row`() =
        deals { _, questions ->
            assertFalse(questions.zipWithNext().any { (one, two) -> one.game == two.game })
        }

    @Test
    fun `any five questions use at least four game types`() =
        deals { _, questions ->
            assertTrue(questions.windowed(5).all { five -> five.distinctBy { it.game }.size >= 4 })
        }

    @Test
    fun `every game type is played once before any comes back`() =
        deals { category, questions ->
            val games = GameCatalog.gamesFor(category).keys
            questions.chunked(games.size).filter { it.size == games.size }.forEach { bag ->
                assertEquals(games, bag.map { it.game }.toSet())
            }
        }

    @Test
    fun `no question comes back within twenty others`() =
        deals { category, questions ->
            questions.windowed(RecentQuestions.LIMIT + 1).forEach { some ->
                val repeated = some.groupBy { it.fingerprint }.filterValues { it.size > 1 }.keys
                assertEquals("$category", emptySet<String>(), repeated)
            }
        }

    @Test
    fun `every skill of the category is practised`() =
        deals { category, questions ->
            assertEquals(category.skills.toSet(), questions.map { it.skill }.toSet())
        }

    /** This lesson once crashed: no letter fitted the last hole of a word soup. */
    @Test
    fun `a soup always finds a letter for its last hole`() {
        val director = SessionDirector(PlayCategory.OLDER_WORDS, PlayLanguage.EN, random = Random(-6100989582230227185))
        assertEquals(60, List(60) { director.next(3) }.size)
    }

    @Test
    fun `recent questions are shared between lessons`() {
        val recent = RecentQuestions(limit = 2)
        recent.add("a")
        recent.add("b")
        recent.add("c")
        assertFalse("a" in recent)
        assertTrue("b" in recent && "c" in recent)
    }

    @Test
    fun `a level out of range still deals a question`() {
        val director = SessionDirector(PlayCategory.OLDER_LIFE, PlayLanguage.EN)
        assertTrue(director.next(-1).key.isNotEmpty())
        assertTrue(director.next(9).key.isNotEmpty())
    }

    @Test
    fun `the level rises with solved questions and falls with help`() {
        assertEquals(0, SessionDirector.levelFor(solved = 2, helped = 0))
        assertEquals(1, SessionDirector.levelFor(solved = 3, helped = 0))
        assertEquals(0, SessionDirector.levelFor(solved = 4, helped = 1))
        assertEquals(0, SessionDirector.levelFor(solved = 1, helped = 1))
        assertEquals(3, SessionDirector.levelFor(solved = 40, helped = 2))
    }
}
