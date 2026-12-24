package pt.mataventuras.app.ui

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.app.R
import pt.mataventuras.app.engine.HoldControl
import pt.mataventuras.app.engine.HoldRow
import pt.mataventuras.app.prize.SteerButton
import pt.mataventuras.app.ui.home.HomeActions
import pt.mataventuras.app.ui.home.HomeScreen
import pt.mataventuras.app.ui.lesson.Cue
import pt.mataventuras.app.ui.lesson.CueBanner
import pt.mataventuras.app.ui.lesson.LessonActions
import pt.mataventuras.app.ui.lesson.LessonScreen
import pt.mataventuras.app.ui.lesson.board.AnswerCard
import pt.mataventuras.app.ui.lesson.board.BoardView
import pt.mataventuras.app.ui.lesson.board.ChoiceBoard
import pt.mataventuras.app.ui.lesson.board.OrderBoard
import pt.mataventuras.app.ui.lesson.board.PairsBoard
import pt.mataventuras.app.ui.lesson.board.SceneView
import pt.mataventuras.app.ui.lesson.board.SortBoard
import pt.mataventuras.app.ui.lesson.board.SoupBoard
import pt.mataventuras.app.ui.lesson.board.SudokuBoard
import pt.mataventuras.app.ui.parent.ParentGate
import pt.mataventuras.app.ui.parent.ParentGateState
import pt.mataventuras.app.ui.parent.ParentScreen
import pt.mataventuras.app.ui.parent.ProgressReport
import pt.mataventuras.app.ui.parts.RoundButton
import pt.mataventuras.app.ui.parts.WideButton
import pt.mataventuras.app.ui.profile.NewProfileScreen
import pt.mataventuras.app.ui.profile.ProfilesScreen
import pt.mataventuras.app.ui.rewards.RewardsScreen
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.model.LearningSession
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.domain.parent.AdultChallenge
import pt.mataventuras.domain.parent.PinGate
import pt.mataventuras.domain.play.Board
import pt.mataventuras.domain.play.Face
import pt.mataventuras.domain.play.GameCatalog
import pt.mataventuras.domain.play.GameType
import pt.mataventuras.domain.play.Play
import pt.mataventuras.domain.play.PlayCategory
import pt.mataventuras.domain.play.PlayLanguage
import pt.mataventuras.domain.play.Scene
import pt.mataventuras.domain.play.TapResult
import pt.mataventuras.domain.prize.PrizeDirection

/**
 * A screen is drawn again whenever something near it changes. That must not say a line twice,
 * forget what the child typed, or keep showing another child.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = MatAventurasApp::class, sdk = [34], qualifiers = "pt-rPT-w411dp-h891dp-xhdpi")
class RedrawTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val spoken = SpokenLines()
    private val area = DpSize(360.dp, 480.dp)
    private val nothing: () -> Unit = {}
    private var beat by mutableIntStateOf(0)
    private var outside: Modifier by mutableStateOf(Modifier)
    private var dark by mutableStateOf(false)

    @After
    fun clear() = container().database.clearAllTables()

    /** Shows [content] with a modifier and a number that both change from outside. */
    private fun show(content: @Composable (Modifier, Int) -> Unit) {
        compose.mainClock.autoAdvance = false
        val day = compose.activity.resources.configuration
        val night = Configuration(day).apply { uiMode = Configuration.UI_MODE_NIGHT_YES }
        compose.setContent {
            CompositionLocalProvider(LocalConfiguration provides if (dark) night else day) {
                MatAventurasTheme(AgeBand.THREE_TO_FIVE) { content(outside, beat) }
            }
        }
        settle()
    }

    private fun settle() =
        repeat(3) {
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(300)
        }

    /** The same again, then with another place on the screen, then in the dark. */
    private fun drawAgain() {
        beat += 1
        settle()
        outside = Modifier.testTag("moved-$beat")
        settle()
        beat += 1
        dark = !dark
        settle()
        compose.onRoot().captureToImage()
    }

    private fun touch(tag: String) =
        compose.onAllNodesWithTag(tag).onFirst().performSemanticsAction(SemanticsActions.OnClick)

    private fun count(text: String): Int = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    @Test
    fun homeGreetsOnceAndFollowsTheChild() {
        val ana = child("Ana")
        val rui = child("Rui", AgeBand.SIX_TO_EIGHT, Mascot.SPEEDY_HEDGEHOG)
        var who by mutableStateOf(ana)
        val actions = HomeActions({}, nothing, nothing, nothing)
        show { place, _ -> HomeScreen(who, spoken, actions, place) }
        drawAgain()
        assertEquals(1, spoken.lines.size)
        who = rui
        settle()
        assertTrue(spoken.lines.last().contains("Rui"))
        assertEquals(2, spoken.lines.size)
    }

    @Test
    fun theListOfChildrenIsReadOnceAndGrows() {
        var children by mutableStateOf(listOf(child("Ana")))
        show { place, _ -> ProfilesScreen(children, spoken, {}, nothing, nothing, place) }
        drawAgain()
        children = children + child("Rui")
        settle()
        assertEquals(1, count("Rui"))
        assertEquals(1, spoken.lines.size)
    }

    @Test
    fun aTypedNameStays() {
        var back: (() -> Unit)? by mutableStateOf(null)
        show { place, _ -> NewProfileScreen(spoken, {}, place, back) }
        touch("age-older")
        settle()
        compose.onNodeWithTag("child-name").performTextInput("Rita")
        drawAgain()
        back = nothing
        settle()
        assertEquals(1, count("Rita"))
    }

    @Test
    fun theRewardsFollowTheChild() {
        val ana = child("Ana")
        var who by mutableStateOf(ana)
        show { place, _ -> RewardsScreen(container(), who, spoken, nothing, place) }
        drawAgain()
        who = child("Rui")
        settle()
        compose.onAllNodesWithTag("trophy-locked").onFirst().assertExists()
        assertEquals(listOf("Prémios", "Prémios"), spoken.lines)
    }

    @Test
    fun aQuestionIsReadOnceAndAnotherLessonReplacesIt() {
        val child = child(age = AgeBand.SIX_TO_EIGHT)
        val other = child("Rui")
        var who by mutableStateOf(child)
        var state by mutableStateOf(lessonWith(child, GameType.STORY))
        val actions = LessonActions(nothing, nothing)
        show { place, _ -> LessonScreen(state, who, spoken, actions, place) }
        drawAgain()
        assertEquals(1, spoken.lines.size)
        touch("listen")
        settle()
        state = lessonWith(child, GameType.SUDOKU)
        settle()
        touch("listen")
        who = other
        settle()
        compose.onAllNodesWithTag("sudoku-cell").onFirst().assertExists()
    }

    private fun redrawEveryGame(age: AgeBand) {
        val child = child(age = age)
        val games = PlayCategory.forAge(age).flatMap { GameCatalog.gamesFor(it).keys }.distinct()
        var state by mutableStateOf(lessonWith(child, games.first()))
        val actions = LessonActions(nothing, nothing)
        show { place, _ -> LessonScreen(state, child, spoken, actions, place, quiet = true) }
        for (game in games) {
            state = lessonWith(child, game)
            settle()
            drawAgain()
        }
        assertTrue(spoken.lines.isEmpty())
    }

    @Test
    fun aQuietLessonForTheYoungStaysQuiet() = redrawEveryGame(AgeBand.THREE_TO_FIVE)

    @Test
    fun aQuietLessonForTheOlderStaysQuiet() = redrawEveryGame(AgeBand.SIX_TO_EIGHT)

    @Test
    fun theGateKeepsItsStep() {
        val gate = ParentGateState(container().pinRepository, PinGate(container().pinPolicy))
        runBlocking { gate.load() }
        gate.adultPassed()
        show { _, _ -> ParentGate(gate, AdultChallenge(12, 7), nothing) }
        compose.onNodeWithTag("parent-pin").performTextInput("24a68")
        drawAgain()
        compose.onNodeWithTag("parent-pin-save").assertExists()
    }

    @Test
    fun theParentsAreaIsStillLockedAfterARedraw() {
        val child = child()
        show { _, _ -> ParentScreen(container(), child, nothing, AdultChallenge(12, 7)) }
        drawAgain()
        compose.onNodeWithTag("parent-page").assertDoesNotExist()
    }

    @Test
    fun aReportShowsTheNewNumbers() {
        fun summary(hits: Int) =
            container().analytics.summarise(
                1,
                listOf(LearningSession(0, 1, LearningModule.ADDITION, hits, 1, 60_000, 1)),
            )
        var data by mutableStateOf(summary(1))
        show { place, _ -> ProgressReport(data, place) }
        drawAgain()
        data = summary(9)
        settle()
        assertTrue(compose.onAllNodesWithText("90", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun aWonPrizeWaitsForTheChild() {
        show { place, _ -> WinCard(Mascot.HERO_PUP, nothing, place) }
        drawAgain()
        compose.onNodeWithTag("win-continue").assertExists()
    }

    @Test
    fun everyPieceCanBePlacedFromOutside() {
        val faces = (1..4).map { Face.Number(it) }
        val view = BoardView(Board(), next = 0, hint = true, onTap = {})
        val sudoku = Play.Sudoku(faces, listOf(0, 1, 2, 3, 2, 3, 0, 1, 1, 0, 3, 2, 3, 2, 1, 0), setOf(0, 5))
        val pieces =
            listOf<@Composable (Modifier) -> Unit>(
                { ChoiceBoard(Play.Choice(faces, 0), view, area, it) },
                { OrderBoard(Play.Order(faces, faces.reversed()), view, area, it) },
                { SortBoard(Play.Sort(faces.take(2), faces.drop(2), listOf(0, 1)), view, area, it) },
                { SudokuBoard(sudoku, BoardView(sudoku.start(), 0, false, {}), area, it) },
                { SoupBoard(Play.Soup(faces, 2, listOf(listOf(0, 1))), view, area, it) },
                { SoupBoard(Play.Soup(faces, 2, listOf(listOf(0), listOf(1))), view, area, it) },
                { PairsBoard(Play.Pairs(faces.take(2) + faces.take(2), listOf(0, 1, 0, 1)), view, area, it) },
                { AnswerCard(faces[0], nothing, it) },
                { WideButton("Jogar", nothing, it) },
                { RoundButton(R.drawable.ic_back, "Voltar", nothing, it) },
                { SceneView(Scene.Big(faces[1]), area, PlayLanguage.PT_PT, it) },
                { SceneView(Scene.Word("🐱", listOf("G", null)), area, PlayLanguage.PT_PT, it) },
                { HoldRow(listOf(HoldControl(R.string.godot_jump, nothing, nothing)), it) },
                { SteerButton(PrizeDirection.LEFT, {}, it) },
            )
        var shown by mutableIntStateOf(0)
        show { place, _ -> pieces[shown](place) }
        for (index in pieces.indices) {
            shown = index
            settle()
            drawAgain()
            compose.onNodeWithTag("moved-${beat - 1}").assertExists("piece $index ignores its place")
        }
    }

    @Test
    fun aPieceWithoutAPlaceAndAnUnknownAvatarAreStillDrawn() {
        val old = child("Ana").copy(avatarId = "from-an-old-version")
        val faces = listOf<Face>(Face.Dots(3), Face.Dots(4))
        val pieces =
            listOf<@Composable () -> Unit>(
                { HoldRow(listOf(HoldControl(R.string.godot_jump, nothing, nothing))) },
                { SteerButton(PrizeDirection.UP, {}) },
                { AnswerCard(faces[0], nothing) },
                { WideButton("Jogar", nothing) },
                { SceneView(Scene.None, area, PlayLanguage.PT_PT) },
                { CueBanner(Cue(TapResult.MISS, 1), 1) },
                { HomeScreen(old, spoken, HomeActions({}, nothing, nothing, nothing)) },
                { ProfilesScreen(listOf(old), spoken, {}, nothing, nothing) },
            )
        var shown by mutableIntStateOf(0)
        show { _, _ -> pieces[shown]() }
        for (index in pieces.indices) {
            shown = index
            settle()
            compose.onRoot().captureToImage()
        }
        compose.onNodeWithTag("profile-card").assertExists()
    }
}
