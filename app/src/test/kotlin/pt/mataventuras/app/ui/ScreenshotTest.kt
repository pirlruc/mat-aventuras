package pt.mataventuras.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.app.ui.home.HomeActions
import pt.mataventuras.app.ui.home.HomeScreen
import pt.mataventuras.app.ui.lesson.LessonActions
import pt.mataventuras.app.ui.lesson.LessonScreen
import pt.mataventuras.app.ui.parent.ParentGate
import pt.mataventuras.app.ui.parent.ParentGateState
import pt.mataventuras.app.ui.parent.ProgressReport
import pt.mataventuras.app.ui.profile.NewProfileScreen
import pt.mataventuras.app.ui.profile.ProfilesScreen
import pt.mataventuras.app.ui.rewards.RewardsScreen
import pt.mataventuras.app.ui.store.StoreGate
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.data.store.StoreFailure
import pt.mataventuras.data.store.StoreState
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.model.LearningSession
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.domain.parent.AdultChallenge
import pt.mataventuras.domain.parent.PinGate
import pt.mataventuras.domain.play.GameType
import pt.mataventuras.domain.progress.AvatarCode
import pt.mataventuras.domain.progress.BadgeCode

/** Pictures of every screen in the states that are easy to break. `recordRoborazziDebug` makes them again. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = MatAventurasApp::class, sdk = [34], qualifiers = "pt-rPT-w411dp-h891dp-xhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val young = AgeBand.THREE_TO_FIVE
    private val older = AgeBand.SIX_TO_EIGHT
    private val spoken = SpokenLines()

    @After
    fun clear() = container().database.clearAllTables()

    private fun show(
        age: AgeBand,
        content: @Composable () -> Unit,
    ) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MatAventurasTheme(age) { Surface(color = MaterialTheme.colorScheme.background, content = content) }
        }
        settle()
    }

    private fun settle() =
        repeat(3) {
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(300)
        }

    private fun shot(name: String) {
        compose.onRoot().captureToImage()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun home(
        name: String,
        age: AgeBand,
    ) {
        val child = child(age = age)
        show(age) { HomeScreen(child, spoken, HomeActions({}, {}, {}, {})) }
        shot(name)
    }

    private fun game(
        name: String,
        game: GameType,
        age: AgeBand,
    ) {
        val child = child(age = age)
        show(age) { LessonScreen(lessonWith(child, game), child, spoken, LessonActions({}, {})) }
        shot(name)
    }

    @Test
    fun homeForTheYoung() = home("home-young", young)

    @Test
    @Config(qualifiers = "+night")
    fun homeForTheOlderAtNight() = home("home-older-night", older)

    @Test
    @Config(fontScale = 1.8f)
    fun homeWithLargeLetters() = home("home-large-letters", older)

    @Test
    @Config(qualifiers = "+w891dp-h411dp-land")
    fun homeOnItsSide() = home("home-side", young)

    @Test
    fun countingPictures() = game("lesson-count", GameType.COUNT_PICTURES, young)

    @Test
    fun sortingColours() = game("lesson-sort", GameType.SORT_COLOURS, young)

    @Test
    @Config(qualifiers = "+night")
    fun readingAClockAtNight() = game("lesson-clock-night", GameType.READ_CLOCK, older)

    @Test
    @Config(fontScale = 1.8f)
    fun aSudokuWithLargeLetters() = game("lesson-sudoku-large-letters", GameType.SUDOKU, older)

    @Test
    fun theWordSoup() = game("lesson-soup", GameType.WORD_SOUP, older)

    @Test
    @Config(qualifiers = "+w891dp-h411dp-land")
    fun aStoryOnItsSide() = game("lesson-story-side", GameType.STORY, older)

    @Test
    fun theChildren() {
        val children = listOf(child("Ana"), child("Rui", older, Mascot.MISCHIEVOUS_ALIEN))
        show(young) { ProfilesScreen(children, spoken, {}, {}, {}) }
        shot("profiles")
    }

    @Test
    fun aNewChild() {
        show(young) { NewProfileScreen(spoken, {}) }
        shot("new-child")
        // Not performClick: Android runs the ripple of a touch on its own clock, so each run would draw another picture.
        compose.onNodeWithTag("age-older").performSemanticsAction(SemanticsActions.OnClick)
        settle()
        shot("new-child-older")
    }

    @Test
    fun theRewards() {
        val child = child()
        runBlocking {
            container().repository.awards.unlockAvatar(child.id, AvatarCode.RUNNER.name)
            container().repository.awards.unlockBadge(child.id, BadgeCode.FIRST_STEPS.name)
        }
        compose.setContent {
            MatAventurasTheme(young) {
                Surface(color = MaterialTheme.colorScheme.background) { RewardsScreen(container(), child, spoken, {}) }
            }
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("trophy-owned").fetchSemanticsNodes().size == 3 }
        shot("rewards")
    }

    @Test
    fun theLockedDoor() {
        val gate = ParentGateState(container().pinRepository, PinGate(container().pinPolicy))
        show(older) { ParentGate(gate, AdultChallenge(12, 7), {}) }
        shot("parents-loading")
        runBlocking { gate.load() }
        settle()
        shot("parents-hold")
        gate.adultPassed()
        settle()
        shot("parents-new-pin")
    }

    @Test
    fun theProgressReport() {
        val sessions =
            mapOf(LearningModule.ADDITION to 9, LearningModule.DIVISION to 6, LearningModule.CLOCK to 2)
                .map { (skill, hits) -> LearningSession(0, 1, skill, hits, 10 - hits, 65_000, 1) }
        show(older) { Box { ProgressReport(container().analytics.summarise(1, sessions)) } }
        shot("parents-report")
    }

    @Test
    @Config(qualifiers = "+night")
    fun recordsThatDoNotOpen() {
        show(young) { StoreGate(StoreState.Failed(StoreFailure.KEY_LOST), {}, {}, AdultChallenge(12, 7)) {} }
        shot("records-failed-night")
    }

    @Test
    fun aWonPrize() {
        show(young) { WinCard(Mascot.HERO_PUP, {}) }
        shot("prize-won")
    }
}
