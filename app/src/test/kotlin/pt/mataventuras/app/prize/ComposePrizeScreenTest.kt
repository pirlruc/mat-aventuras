package pt.mataventuras.app.prize

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.core.app.ApplicationProvider
import kotlin.random.Random
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.mataventuras.app.ComposeHostActivity
import pt.mataventuras.app.DEBUG_WIN_TAG
import pt.mataventuras.app.R
import pt.mataventuras.app.debugInstantWin
import pt.mataventuras.app.ui.home.ModuleTitles
import pt.mataventuras.app.ui.lesson.ShapeGlyph
import pt.mataventuras.app.ui.lesson.StarGrid
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.GeometricShape
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.domain.prize.BreakoutBoard
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PrizeDirection
import pt.mataventuras.domain.prize.PrizeOffer
import pt.mataventuras.domain.prize.PrizePhase
import pt.mataventuras.domain.prize.PrizeSession
import pt.mataventuras.domain.prize.PrizeUiEvent
import pt.mataventuras.domain.prize.SnakeBoard

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "pt-rPT-w320dp-h568dp")
class ComposePrizeScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeHostActivity>()

    private val said = ArrayList<String>()
    private val told = ArrayList<String>()
    private var debugBefore = false

    @Before
    fun prepare() {
        debugBefore = debugInstantWin
        debugInstantWin = false
        compose.enableAccessibilityChecks()
    }

    @After
    fun restore() {
        debugInstantWin = debugBefore
    }

    private fun open(
        prize: ComposePrize,
        calm: Boolean = false,
    ): PrizeSession {
        val session = PrizeSession(prize, Random(11), calm)
        val calls =
            PrizeCallbacks(
                speak = { said += it },
                onPlay = { told += "play" },
                onWon = { told += "won" },
                onExit = { told += "exit" },
                onFinished = { told += "finished" },
            )
        compose.setContent { MatAventurasTheme(ageFor(prize)) { PrizeScreen(session, calls) } }
        return session
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun begin(session: PrizeSession) {
        tap("prize-play")
        compose.onNodeWithTag("prize-countdown").assertExists()
        PrizeRobot.pass(session, PrizeSession.COUNT_STEP_MS * PrizeSession.COUNT_FROM)
        compose.waitForIdle()
        assertEquals(PrizePhase.PLAYING, session.state.value.phase)
    }

    /** Plays by test tag and semantic click only, as a screen reader does. */
    private fun playToTheEnd(
        prize: ComposePrize,
        calm: Boolean = false,
    ) {
        val session = open(prize, calm)
        assertTrue(told.isEmpty())
        begin(session)
        assertEquals(listOf("play"), told)
        missOnce(session)
        var guard = 0
        while (session.state.value.phase != PrizePhase.WON && guard < 8_000) {
            val now = session.state.value
            val tag = if (now.phase == PrizePhase.PLAYING) PrizeRobot.rightTag(now.board) else null
            if (tag != null) tap(tag)
            PrizeRobot.pass(session, if (tag == null) 100 else 50)
            guard += 1
        }
        assertEquals(PrizePhase.WON, session.state.value.phase)
        compose.waitForIdle()
        assertEquals("won", told.last())
        tap("prize-continue")
        assertEquals("finished", told.last())
        assertTrue("$said", said.size >= 5)
    }

    private fun missOnce(session: PrizeSession) {
        val wrong = PrizeRobot.wrongTag(session.state.value.board) ?: return
        tap(wrong)
        while (session.state.value.misses == 0) PrizeRobot.pass(session, 50)
        compose.waitForIdle()
        assertEquals(PrizePhase.PLAYING, session.state.value.phase)
        assertEquals(1, session.state.value.misses)
        assertEquals(0, session.state.value.stars)
        compose.onNodeWithTag("prize-cue").assertExists()
        PrizeRobot.pass(session, 1_000)
    }

    @Test
    fun balloonsArePlayedToTheEnd() = playToTheEnd(ComposePrize.BALLOONS)

    @Test
    fun fishingIsPlayedToTheEnd() = playToTheEnd(ComposePrize.FISHING)

    @Test
    fun colouringIsPlayedToTheEnd() = playToTheEnd(ComposePrize.COLOURING)

    @Test
    fun bubblesArePlayedToTheEnd() = playToTheEnd(ComposePrize.BUBBLES)

    @Test
    fun theSnakeIsPlayedToTheEnd() = playToTheEnd(ComposePrize.SNAKE)

    @Test
    fun breakoutIsPlayedToTheEnd() = playToTheEnd(ComposePrize.BREAKOUT)

    @Test
    fun theTowerIsPlayedToTheEnd() = playToTheEnd(ComposePrize.TOWER)

    @Test
    fun theRunnerIsPlayedToTheEnd() = playToTheEnd(ComposePrize.RUNNER)

    @Test
    fun calmBalloonsArePlayedToTheEnd() = playToTheEnd(ComposePrize.BALLOONS, calm = true)

    @Test
    fun calmFishingIsPlayedToTheEnd() = playToTheEnd(ComposePrize.FISHING, calm = true)

    @Test
    fun calmColouringIsPlayedToTheEnd() = playToTheEnd(ComposePrize.COLOURING, calm = true)

    @Test
    fun calmBubblesArePlayedToTheEnd() = playToTheEnd(ComposePrize.BUBBLES, calm = true)

    @Test
    fun theCalmSnakeIsPlayedToTheEnd() = playToTheEnd(ComposePrize.SNAKE, calm = true)

    @Test
    fun calmBreakoutIsPlayedToTheEnd() = playToTheEnd(ComposePrize.BREAKOUT, calm = true)

    @Test
    fun theCalmTowerIsPlayedToTheEnd() = playToTheEnd(ComposePrize.TOWER, calm = true)

    @Test
    fun theCalmRunnerIsPlayedToTheEnd() = playToTheEnd(ComposePrize.RUNNER, calm = true)

    @Test
    fun youngControlsAreBigAndHaveNames() = checkControls(ComposePrize.entries.take(4), YOUNG_TARGET.value)

    @Test
    fun olderControlsAreBigAndHaveNames() = checkControls(ComposePrize.entries.drop(4), 56f)

    private fun checkControls(
        prizes: List<ComposePrize>,
        least: Float,
    ) {
        val sessions = prizes.map { PrizeSession(it, Random(3)) }
        val shown = androidx.compose.runtime.mutableIntStateOf(0)
        compose.setContent {
            MatAventurasTheme(ageFor(prizes.first())) { PrizeScreen(sessions[shown.intValue], PrizeCallbacks()) }
        }
        sessions.forEachIndexed { index, session ->
            shown.intValue = index
            checkNow("${session.prize} card", least)
            PrizeRobot.begin(session)
            checkNow("${session.prize} play", least)
            session.onEvent(PrizeUiEvent.Pause)
            checkNow("${session.prize} pause", least)
            session.onEvent(PrizeUiEvent.Win)
            checkNow("${session.prize} win", least)
        }
    }

    private fun checkNow(
        name: String,
        least: Float,
    ) {
        compose.waitForIdle()
        compose.onRoot().tryPerformAccessibilityChecks()
        val controls = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertTrue(name, controls.isNotEmpty())
        controls.forEach { node ->
            val tag = node.config.getOrNull(SemanticsProperties.TestTag)
            val density = compose.density.density
            assertNotNull(name, tag)
            assertTrue("$name $tag ${node.size}", node.size.width / density >= least - 0.5f)
            assertTrue("$name $tag ${node.size}", node.size.height / density >= least - 0.5f)
            val names = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            val texts =
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .map { it.text }
            assertTrue("$name $tag", (names + texts).any { it.isNotBlank() })
        }
    }

    @Test
    fun theCardSpeaksAndVoltarLeavesBeforeAnyPlay() {
        open(ComposePrize.BALLOONS)
        compose.waitForIdle()
        assertEquals(listOf(compose.activity.prizeCard(ComposePrize.BALLOONS)), said)
        tap("prize-back")
        assertEquals(listOf("exit"), told)
    }

    @Test
    fun aTapOnTheQuestionSaysItAgain() {
        val session = open(ComposePrize.TOWER)
        begin(session)
        val line = compose.activity.prizeAsk(session.state.value.board.ask)
        assertEquals(line, said.last())
        val before = said.size
        compose.onNodeWithTag("prize-ask").performClick()
        compose.waitForIdle()
        assertEquals(before + 1, said.size)
        assertEquals(line, said.last())
    }

    @Test
    fun backPausesAndThePauseCardGoesOnOrLeaves() {
        val session = open(ComposePrize.BUBBLES)
        begin(session)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(PrizePhase.PAUSED, session.state.value.phase)
        tap("prize-resume")
        assertEquals(PrizePhase.COUNTDOWN, session.state.value.phase)
        PrizeRobot.begin(session)
        compose.waitForIdle()
        tap("prize-pause")
        tap("prize-exit")
        assertEquals("exit", told.last())
    }

    @Test
    fun aRealTapPopsABalloon() {
        val session = open(ComposePrize.BALLOONS, calm = true)
        begin(session)
        compose.onNodeWithTag(PrizeRobot.rightTag(session.state.value.board)!!).performClick()
        assertEquals(1, session.state.value.stars)
    }

    @Test
    fun aSwipeSteersTheSnake() {
        val session = open(ComposePrize.SNAKE)
        begin(session)
        compose.onNodeWithTag("prize-garden").performTouchInput { swipeUp() }
        compose.waitForIdle()
        assertEquals(PrizeDirection.UP, (session.state.value.board as SnakeBoard).heading)
        compose.onNodeWithTag("prize-garden").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        PrizeRobot.pass(session, 700)
        compose.onNodeWithTag("prize-garden").performTouchInput { swipeDown() }
        assertEquals(PrizeDirection.UP, (session.state.value.board as SnakeBoard).heading)
    }

    @Test
    fun aDragOrASliderMovesTheBar() {
        val session = open(ComposePrize.BREAKOUT)
        begin(session)
        compose.onNodeWithTag("prize-wall").performSemanticsAction(SemanticsActions.SetProgress) { it(0.3f) }
        assertEquals(0.3f, (session.state.value.board as BreakoutBoard).paddle, 0.001f)
        compose.onNodeWithTag("prize-wall").performTouchInput { swipeLeft(startX = right * 0.9f, endX = right * 0.6f) }
        assertEquals(0.6f, (session.state.value.board as BreakoutBoard).paddle, 0.05f)
    }

    @Test
    fun theDebugButtonGoesToTheWinCardAndIsAbsentWhenDisabled() {
        val session = open(ComposePrize.BALLOONS)
        begin(session)
        compose.onNodeWithTag(DEBUG_WIN_TAG).assertDoesNotExist()
        tap("prize-pause")
        debugInstantWin = true
        tap("prize-resume")
        tap(DEBUG_WIN_TAG)
        assertEquals("won", told.last())
        assertNull(PrizeRobot.wrongTag(PrizeSession(ComposePrize.SNAKE, Random(1)).state.value.board))
        tap("prize-continue")
        assertEquals("finished", told.last())
    }

    @Test
    fun titlesNameTheNewLessons() {
        assertEquals(R.string.module_odd_one, ModuleTitles.nounId(LearningModule.ODD_ONE))
        assertEquals(R.string.module_size, ModuleTitles.nounId(LearningModule.SIZE))
        assertEquals(R.string.module_patterns, ModuleTitles.nounId(LearningModule.PATTERNS))
        assertEquals(R.string.module_clock, ModuleTitles.nounId(LearningModule.CLOCK))
        assertEquals(R.string.module_money, ModuleTitles.nounId(LearningModule.MONEY))
        assertEquals(R.string.module_fraction, ModuleTitles.nounId(LearningModule.FRACTION))
        assertEquals(R.string.module_order, ModuleTitles.nounId(LearningModule.ORDER))
        assertEquals(R.string.module_word_problem, ModuleTitles.nounId(LearningModule.WORD_PROBLEM))
        assertEquals(R.string.module_tangram, ModuleTitles.nounId(LearningModule.TANGRAM))
        assertEquals(R.string.module_spell, ModuleTitles.nounId(LearningModule.SPELL))
    }

    @Test
    fun emptyAndSingleStarGridsDraw() {
        compose.setContent {
            StarGrid(0)
            StarGrid(1)
            GeometricShape.entries.forEach { ShapeGlyph(it) }
        }
    }

    @Test
    fun launchIntentsMatchTheOffer() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val balloons =
            PrizeLaunch.intent(
                context,
                AgeBand.THREE_TO_FIVE,
                Mascot.HERO_PUP,
                "Ana",
                PrizeOffer.Compose(ComposePrize.BALLOONS),
            )
        assertEquals(ComposePrizeActivity::class.java.name, balloons.component?.className)
        assertEquals(ComposePrize.BALLOONS, prizeFrom(balloons.getStringExtra(ComposePrizeActivity.EXTRA)))
        assertEquals(AgeBand.SIX_TO_EIGHT, ageFor(ComposePrize.SNAKE))
        assertEquals(AgeBand.SIX_TO_EIGHT, ageFor(ComposePrize.BREAKOUT))
        assertEquals(AgeBand.SIX_TO_EIGHT, ageFor(ComposePrize.TOWER))
        assertEquals(AgeBand.SIX_TO_EIGHT, ageFor(ComposePrize.RUNNER))
        assertEquals(AgeBand.THREE_TO_FIVE, ageFor(ComposePrize.BALLOONS))
        assertEquals(AgeBand.THREE_TO_FIVE, ageFor(ComposePrize.FISHING))
        assertEquals(AgeBand.THREE_TO_FIVE, ageFor(ComposePrize.COLOURING))
        assertEquals(AgeBand.THREE_TO_FIVE, ageFor(ComposePrize.BUBBLES))
        assertEquals(ComposePrize.BALLOONS, prizeFrom("missing"))
        val godot =
            PrizeLaunch.intent(
                context,
                AgeBand.SIX_TO_EIGHT,
                Mascot.BRAVE_PLUMBER,
                "Rui",
                PrizeOffer.Godot(pt.mataventuras.domain.engine.RewardGame.INVADERS),
            )
        val scene = godot.getStringExtra("scene")
        org.junit.Assert.assertTrue(scene == "INVADERS" || scene == "RUNNER")
        org.junit.Assert.assertTrue(godot.component?.className != ComposePrizeActivity::class.java.name)
    }
}
