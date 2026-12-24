package pt.mataventuras.app.ui.lesson

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.app.ui.child
import pt.mataventuras.app.ui.container
import pt.mataventuras.app.ui.lesson
import pt.mataventuras.app.ui.lessonWith
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.model.PrizePace
import pt.mataventuras.domain.play.GameType
import pt.mataventuras.domain.play.Play
import pt.mataventuras.domain.play.PlayCategory
import pt.mataventuras.domain.play.TapResult

@RunWith(RobolectricTestRunner::class)
@Config(application = MatAventurasApp::class, sdk = [34], qualifiers = "pt-rPT")
class LessonStateTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
    private val repository get() = container().repository

    @After
    fun clear() = container().database.clearAllTables()

    private fun settle() =
        runBlocking {
            scope.coroutineContext.job.children
                .toList()
                .joinAll()
        }

    /** Taps the right answers until the question is solved. */
    private fun LessonState.solve() {
        while (true) {
            val right = next ?: return
            val play = exercise.play
            if (play is Play.Soup) trace(play.nextPath(board)) else tap(right)
        }
    }

    private fun LessonState.miss() {
        val choice = exercise.play as Play.Choice
        tap(choice.options.indices.first { it != choice.answer && it !in board.done })
    }

    @Test
    fun aRightAnswerCountsOnceAndThenTheNextQuestionComes() {
        val child = child()
        val state = lesson(child, scope = scope)
        val first = state.exercise
        state.solve()
        assertEquals(TapResult.SOLVED, state.cue?.result)
        assertNull(state.next)
        state.tap(0)
        assertEquals("a tap after the answer does nothing", 1, state.completed)
        state.advance()
        assertNull(state.cue)
        assertEquals(2, state.number)
        assertTrue(first.fingerprint != state.exercise.fingerprint)
        settle()
        val rows = runBlocking { repository.sessionsFor(child.id) }
        assertEquals(1, rows.single().hits)
        assertEquals(first.skill, rows.single().module)
        assertEquals(1, runBlocking { repository.getProfile(child.id) }?.pace?.completed)
    }

    @Test
    fun aWrongAnswerStaysOnTheQuestion() {
        val state = lessonWith(child(), GameType.FIND_NUMBER)
        val first = state.exercise
        state.miss()
        assertEquals(TapResult.MISS, state.cue?.result)
        state.advance()
        assertEquals(first, state.exercise)
        assertEquals(1, state.number)
        state.tap(state.board.done.first())
        assertNull("a card already tried is not another mistake", state.cue)
    }

    @Test
    fun threeMistakesShowTheWayUntilTheNextQuestion() {
        val state = lessonWith(child(), GameType.SUDOKU)
        val wrong = (requireNotNull(state.next) + 1) % (state.exercise.play as Play.Sudoku).size
        repeat(3) {
            assertFalse(state.hint)
            state.tap(wrong)
            state.advance()
        }
        assertTrue(state.hint)
        state.solve()
        state.advance()
        assertFalse(state.hint)
    }

    @Test
    fun theLessonIsOneRowPerSkill() {
        val child = child()
        val state = lesson(child, scope = scope)
        val skills = mutableListOf<LearningModule>()
        repeat(12) {
            skills += state.exercise.skill
            state.solve()
            state.advance()
            state.prizeBack()
        }
        settle()
        val rows = runBlocking { repository.sessionsFor(child.id) }
        assertEquals(skills.toSet(), rows.map { it.module }.toSet())
        assertEquals(skills.toSet().size, rows.size)
        assertEquals(12, rows.sumOf { it.hits })
    }

    @Test
    fun thePrizeOpensAtTheChosenPaceAndTheLessonGoesOnAfterIt() {
        val child = child()
        val state = lesson(child, scope = scope)
        repeat(child.pace.every) {
            assertEquals(PrizeStep.NONE, state.prize)
            state.solve()
            state.advance()
        }
        assertEquals(PrizeStep.DUE, state.prize)
        val number = state.number
        state.tap(0)
        assertNull("nothing can be answered under a prize", state.cue)
        state.openPrize()
        assertEquals(PrizeStep.OPEN, state.prize)
        state.prizeBack()
        state.prizeBack()
        assertEquals(PrizeStep.NONE, state.prize)
        assertEquals(number + 1, state.number)
        settle()
        assertTrue(runBlocking { repository.awards.badgeCodes(child.id) }.isNotEmpty())
    }

    @Test
    fun everyGameCanBeTheLastOneBeforeThePrize() {
        val left = GameType.entries.toMutableSet()
        AgeBand.entries.forEach { age ->
            val child = child(age = age).copy(pace = PrizePace(completed = PrizePace().every - 1))
            PlayCategory.forAge(age).flatMap { category -> (1..60).map { lesson(child, category, it) } }.forEach {
                if (left.remove(it.exercise.game)) it.assertLeadsToAPrize()
            }
        }
        assertEquals("every game was played", emptySet<GameType>(), left)
    }

    private fun LessonState.assertLeadsToAPrize() {
        val game = exercise.game.name
        solve()
        advance()
        assertEquals(game, PrizeStep.DUE, prize)
        assertNull(game, view.next)
        openPrize()
        assertNull(game, view.next)
        prizeBack()
        assertNotNull(game, view.next)
    }

    @Test
    fun openingALessonSavesNothingAndEarnsNothing() {
        val child = child()
        val state = lesson(child, scope = scope)
        runBlocking { state.close() }
        settle()
        assertEquals(emptyList<Any>(), runBlocking { repository.sessionsFor(child.id) })
        assertEquals(emptySet<String>(), runBlocking { repository.awards.badgeCodes(child.id) }.toSet())
    }

    @Test
    fun aSudokuCellCanBeChosenUntilTheBoardIsFull() {
        val state = lessonWith(child(age = AgeBand.SIX_TO_EIGHT), GameType.SUDOKU)
        val play = state.exercise.play as Play.Sudoku
        val last = play.blanks.max()
        state.focus(last)
        assertEquals(last, state.board.focus)
        state.solve()
        val full = state.board
        state.focus(play.blanks.min())
        assertEquals(full, state.board)
    }

    @Test
    fun turningOneCardIsNotAnAnswer() {
        val state = lessonWith(child(), GameType.PAIRS_SAME)
        state.tap(requireNotNull(state.next))
        assertNull(state.cue)
        state.tap(requireNotNull(state.next))
        assertNotNull(state.cue)
    }

    @Test
    fun timeAwayFromTheDeviceIsNotLessonTime() {
        var clock = 0L
        val child = child()
        val ledger = LessonLedger(container(), child, elapsed = { clock }, now = { 1_000L })
        clock = 5_000
        assertEquals(5_000, ledger.lap())
        clock += 3_600_000
        assertEquals("an hour alone counts as two minutes at most", 120_000, ledger.lap())
        clock += 9_000
        ledger.restart()
        clock += 1_000
        assertEquals(1_000, ledger.lap())
        clock -= 5_000
        assertEquals("a clock that goes back is no time", 0, ledger.lap())
        runBlocking {
            ledger.answer(LearningModule.COUNTING, right = false, spentMs = 700)
            ledger.answer(LearningModule.COUNTING, right = true, spentMs = 300)
            val row = repository.sessionsFor(child.id).single()
            assertEquals(Triple(1, 1, 1_000L), Triple(row.hits, row.misses, row.durationMs))
        }
    }

    @Test
    fun aDeletedChildEarnsNothing() {
        val child = child()
        val ledger = LessonLedger(container(), child)
        runBlocking {
            ledger.answer(LearningModule.COUNTING, right = true, spentMs = 10)
            repository.deleteProfile(child.id)
            ledger.close()
            assertEquals(emptySet<String>(), repository.awards.badgeCodes(child.id).toSet())
        }
    }

    @Test
    fun praiseChangesAndAMistakeHasItsOwnLine() {
        val lines = (1..3).map { cueLine(Cue(TapResult.SOLVED, it), it) }
        assertEquals(3, lines.toSet().size)
        assertFalse(cueLine(Cue(TapResult.MISS, 1), 1) in lines)
    }

    @Test
    fun theBarIsFullAtThePrizeAndEmptyAfterTheNextAnswer() {
        assertEquals(listOf(0, 1, 4, 5, 1), listOf(0, 1, 4, 5, 6).map { prizeSteps(it, 5) })
    }

    @Test
    fun goingOnWithoutAnAnswerKeepsTheQuestion() {
        val lesson = lesson(child())
        val question = lesson.exercise
        lesson.advance()
        assertEquals(question, lesson.exercise)
        assertEquals(1, lesson.number)
    }
}
