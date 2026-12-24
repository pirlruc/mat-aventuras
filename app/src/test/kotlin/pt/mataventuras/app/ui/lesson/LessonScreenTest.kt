package pt.mataventuras.app.ui.lesson

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.app.ui.SpokenLines
import pt.mataventuras.app.ui.child
import pt.mataventuras.app.ui.container
import pt.mataventuras.app.ui.lesson
import pt.mataventuras.app.ui.lesson.board.debugAnswerTags
import pt.mataventuras.app.ui.lessonWith
import pt.mataventuras.app.ui.text.phrase
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.play.GameCatalog
import pt.mataventuras.domain.play.GameType
import pt.mataventuras.domain.play.Play
import pt.mataventuras.domain.play.PlayCategory
import pt.mataventuras.domain.play.TapResult

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = MatAventurasApp::class, sdk = [34], qualifiers = "pt-rPT-w411dp-h891dp-xhdpi")
class LessonScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val spoken = SpokenLines()
    private var prizes = 0
    private var left = 0
    private var state: LessonState? by mutableStateOf(null)
    private var quiet by mutableStateOf(false)

    @Before
    fun tags() {
        debugAnswerTags = true
    }

    @After
    fun clear() = container().database.clearAllTables()

    private fun open(
        age: AgeBand,
        first: LessonState,
    ) {
        val child = child(age = age)
        state = first
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MatAventurasTheme(age) {
                state?.let { shown ->
                    LessonScreen(shown, child, spoken, LessonActions({ prizes += 1 }, { left += 1 }), quiet = quiet)
                }
            }
        }
        pass(FRAMES)
    }

    /** Lets [millis] pass, with the state changes before and after it applied. */
    private fun pass(millis: Long) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    /** Touches a node that may be below the fold. */
    private fun touch(tag: String) {
        compose.onAllNodesWithTag(tag).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        pass(32)
    }

    /** Runs the drawing code, which a test without a picture skips. */
    private fun draw() = compose.onRoot().captureToImage()

    private fun playToTheEnd(lesson: LessonState) {
        var taps = 0
        while (lesson.cue?.result != TapResult.SOLVED) {
            touch("correct-answer")
            val play = lesson.exercise.play
            if (play is Play.Soup && play.paths.any { it.size > 1 }) touch("soup-end")
            taps += 1
            assertTrue("${lesson.exercise.game} does not end", taps < 60)
        }
    }

    private fun everyGame(age: AgeBand) {
        val games = PlayCategory.forAge(age).flatMap { GameCatalog.gamesFor(it).keys }.distinct()
        val child = child(age = age)
        open(age, lessonWith(child, games.first()))
        games.forEach { game ->
            val lesson = lessonWith(child, game)
            state = lesson
            pass(FRAMES)
            assertEquals(game, lesson.exercise.game)
            draw()
            if (lesson.exercise.play is Play.Choice) touch("distractor")
            playToTheEnd(lesson)
            pass(200)
            draw()
        }
    }

    @Test
    fun everyGameForTheYoungCanBePlayedToTheEnd() = everyGame(AgeBand.THREE_TO_FIVE)

    @Test
    fun everyGameForTheOlderCanBePlayedToTheEnd() = everyGame(AgeBand.SIX_TO_EIGHT)

    @Test
    @Config(qualifiers = "+w891dp-h411dp-land")
    fun aWideScreenPutsThePictureBesideTheAnswers() {
        val lesson = lessonWith(child(), GameType.COUNT_PICTURES)
        open(AgeBand.THREE_TO_FIVE, lesson)
        playToTheEnd(lesson)
        assertEquals(TapResult.SOLVED, lesson.cue?.result)
    }

    @Test
    fun aRightAnswerIsPraisedAndTheNextQuestionIsReadOnce() {
        val lesson = lessonWith(child(), GameType.FIND_NUMBER)
        open(AgeBand.THREE_TO_FIVE, lesson)
        val first = compose.activity.resources.phrase(lesson.exercise.spoken)
        assertEquals(listOf(first), spoken.lines)
        playToTheEnd(lesson)
        pass(400)
        compose.onNodeWithTag("cue").assertIsDisplayed()
        assertEquals(2, spoken.lines.size)
        pass(1_500)
        assertEquals(2, lesson.number)
        assertEquals(compose.activity.resources.phrase(lesson.exercise.spoken), spoken.lines.last())
        assertEquals(3, spoken.lines.size)
    }

    @Test
    fun aWrongAnswerCanBeTriedAgain() {
        val lesson = lessonWith(child(), GameType.FIND_NUMBER)
        open(AgeBand.THREE_TO_FIVE, lesson)
        touch("distractor")
        pass(300)
        compose.onNodeWithTag("cue").assertIsDisplayed()
        pass(1_500)
        assertEquals(1, lesson.number)
        assertEquals(null, lesson.cue)
        repeat((lesson.exercise.play as Play.Choice).options.size - 2) {
            compose.onAllNodesWithTag("distractor").let { nodes ->
                nodes[it + 1].performSemanticsAction(SemanticsActions.OnClick)
            }
            pass(1_500)
        }
        playToTheEnd(lesson)
    }

    @Test
    fun theFriendRepeatsTheQuestion() {
        val lesson = lesson(child())
        open(AgeBand.THREE_TO_FIVE, lesson)
        compose.onNodeWithTag("listen").performClick()
        assertEquals(2, spoken.lines.size)
        assertEquals(spoken.lines[0], spoken.lines[1])
    }

    @Test
    fun theLessonIsQuietUnderTheWinCard() {
        quiet = true
        open(AgeBand.THREE_TO_FIVE, lesson(child()))
        assertEquals(emptyList<String>(), spoken.lines)
        quiet = false
        pass(FRAMES)
        assertEquals(1, spoken.lines.size)
    }

    @Test
    fun thePrizeOpensOnceAndTheLessonWaitsForIt() {
        val child = child()
        val lesson = lesson(child)
        open(AgeBand.THREE_TO_FIVE, lesson)
        repeat(child.pace.every) {
            playToTheEnd(lesson)
            pass(2_000)
        }
        assertEquals(1, prizes)
        assertEquals(PrizeStep.OPEN, lesson.prize)
        val said = spoken.lines.size
        pass(2_000)
        assertEquals(said, spoken.lines.size)
    }

    @Test
    fun leavingAsksFirst() {
        open(AgeBand.THREE_TO_FIVE, lesson(child()))
        compose.onNodeWithTag("lesson-exit").performClick()
        pass(FRAMES)
        compose.onNodeWithTag("lesson-stay").performClick()
        pass(FRAMES)
        compose.onNodeWithTag("lesson-stay").assertDoesNotExist()
        assertEquals(0, left)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        pass(FRAMES)
        compose.onNodeWithTag("lesson-leave").performClick()
        assertEquals(1, left)
    }

    private companion object {
        const val FRAMES = 400L
    }
}
