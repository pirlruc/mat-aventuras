package pt.mataventuras.app.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.app.ui.SpokenLines
import pt.mataventuras.app.ui.child
import pt.mataventuras.app.ui.container
import pt.mataventuras.app.ui.lesson.board.debugAnswerTags
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.play.PlayCategory

@RunWith(RobolectricTestRunner::class)
@Config(application = MatAventurasApp::class, sdk = [34], qualifiers = "pt-rPT-w411dp-h891dp-xhdpi")
class NavGraphTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val spoken = SpokenLines()
    private val prizes = PrizeResults()
    private val memory = RouteMemory(SavedStateHandle())
    private val opened = mutableListOf<ChildProfile>()

    @Before
    fun tags() {
        debugAnswerTags = true
    }

    @After
    fun clear() = container().database.clearAllTables()

    private fun open() = compose.setContent { NavGraph(container(), spoken, { opened += it }, prizes, memory) }

    private fun await(tag: String) =
        compose.waitUntil(WAIT) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    private fun press(tag: String) {
        await(tag)
        compose.onAllNodesWithTag(tag).onFirst().performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun tile(age: AgeBand) = "category-${PlayCategory.forAge(age).first().name.lowercase()}"

    @Test
    fun aFirstChildIsCreatedAndPlays() {
        open()
        await("age-older")
        compose.onNodeWithTag("child-name").assertDoesNotExist()
        compose.onNodeWithTag("age-older").performClick()
        compose.onNodeWithTag("child-name").performTextInput("Rita")
        compose.onNodeWithTag("profile-start").performScrollTo().performClick()
        press(tile(AgeBand.SIX_TO_EIGHT))
        await("lesson-exit")
        val child =
            runBlocking {
                container()
                    .repository
                    .observeProfiles()
                    .first()
                    .single()
            }
        assertEquals("Rita" to AgeBand.SIX_TO_EIGHT, child.name to child.ageGroup)
        assertTrue(memory.destination() is Destination.Lesson)
        assertEquals(child.id, memory.profileId())
    }

    @Test
    fun aChildWithoutANameGetsTheNameOfTheFriend() {
        open()
        press("age-young")
        press("profile-start")
        await(tile(AgeBand.THREE_TO_FIVE))
        assertTrue(
            runBlocking {
                container()
                    .repository
                    .observeProfiles()
                    .first()
                    .single()
                    .name
            }.isNotBlank(),
        )
    }

    @Test
    fun childrenAreListedAndAnotherCanBeAdded() {
        child("Ana")
        child("Rui")
        open()
        await("profile-card")
        assertEquals(2, compose.onAllNodesWithTag("profile-card").fetchSemanticsNodes().size)
        press("profile-new")
        await("age-young")
        back()
        press("profile-card")
        await("switch-profile")
        back()
        await("profile-card")
        press("parent-open")
        await("adult-hold")
        back()
        await("profile-card")
    }

    @Test
    fun everyScreenLeadsBackHome() {
        child()
        open()
        press("profile-card")
        press("rewards-open")
        await("trophy-locked")
        back()
        press("parent-open")
        await("adult-hold")
        back()
        press(tile(AgeBand.THREE_TO_FIVE))
        press("lesson-exit")
        press("lesson-leave")
        await("rewards-open")
        press("switch-profile")
        await("profile-card")
    }

    @Test
    fun aWonPrizeShowsTheCardAndTheLessonGoesOn() {
        val child = child()
        runBlocking { container().repository.setPrizeEvery(child.id, 5) }
        open()
        press("profile-card")
        press(tile(AgeBand.THREE_TO_FIVE))
        await("lesson-exit")
        compose.runOnUiThread { prizes.close(finished = true) }
        await("win-card")
        press("win-continue")
        compose.waitUntil(WAIT) { compose.onAllNodesWithTag("win-card").fetchSemanticsNodes().isEmpty() }
        compose.runOnUiThread { prizes.close(finished = false) }
        compose.waitForIdle()
        compose.onNodeWithTag("win-card").assertDoesNotExist()
        compose.onNodeWithTag("lesson-exit").assertExists()
    }

    @Test
    fun aDeletedChildLeavesTheScreen() {
        val child = child()
        child("Rui")
        open()
        press("profile-card")
        await("switch-profile")
        runBlocking { container().repository.deleteProfile(child.id) }
        runBlocking { container().repository.deleteProfile(memory.profileId()) }
        container().publishProfile(child.id)
        compose.waitUntil(WAIT) { memory.destination() == Destination.Profiles }
    }

    private companion object {
        const val WAIT = 10_000L
    }
}
