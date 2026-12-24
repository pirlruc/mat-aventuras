package pt.mataventuras.app.ui.parent

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.app.ui.child
import pt.mataventuras.app.ui.container
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.entitlement.Entitlements
import pt.mataventuras.domain.entitlement.PremiumFeature
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.model.LearningSession
import pt.mataventuras.domain.parent.AdultChallenge
import pt.mataventuras.domain.parent.PinGate

@RunWith(RobolectricTestRunner::class)
@Config(application = MatAventurasApp::class, sdk = [34], qualifiers = "pt-rPT-w411dp-h891dp-xhdpi")
class ParentScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val container = container()
    private val sum = AdultChallenge(6, 7)
    private var shown by mutableStateOf(true)
    private var backs = 0

    @After
    fun clear() {
        runBlocking { container.pinRepository.clear() }
        container.database.clearAllTables()
        container.family.saveLanguage("pt-PT")
        container.entitlements = Entitlements { true }
    }

    private fun open(child: ChildProfile?) =
        compose.setContent {
            MatAventurasTheme(AgeBand.SIX_TO_EIGHT) {
                if (shown) ParentScreen(container, child, { backs += 1 }, challenge = sum)
            }
        }

    /** Opens the page with a PIN that is already stored. */
    private fun unlock(child: ChildProfile?) {
        runBlocking {
            ParentGateState(container.pinRepository, PinGate(container.pinPolicy)).run {
                load()
                submit("1234", "1234")
            }
        }
        open(child)
        await("parent-pin")
        compose.onNodeWithTag("parent-pin").performTextInput("1234")
        compose.onNodeWithTag("parent-pin-save").performClick()
        await("parent-page")
    }

    private fun await(tag: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    private fun press(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()

    private fun stored(id: Long) = runBlocking { container.repository.getProfile(id) }

    @Test
    fun anAdultHoldsSolvesASumAndChoosesAPin() {
        open(child())
        await("adult-hold")
        compose.onNodeWithTag("adult-hold").performTouchInput { down(center) }
        compose.onNodeWithTag("adult-hold").performTouchInput { up() }
        compose.onNodeWithTag("adult-challenge").assertDoesNotExist()
        compose.onNodeWithTag("adult-hold").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("adult-answer").performTextInput("41")
        press("adult-continue")
        compose.onNodeWithTag("adult-challenge").assertExists()
        compose.onNodeWithTag("adult-answer").performTextInput("42")
        press("adult-continue")
        compose.onNodeWithTag("parent-pin").performTextInput("12a34")
        compose.onNodeWithTag("parent-pin-confirm").performTextInput("1234")
        press("parent-pin-save")
        await("parent-page")
    }

    @Test
    fun aLongHoldShowsTheSum() {
        compose.setContent {
            MatAventurasTheme(AgeBand.SIX_TO_EIGHT) {
                val gate = ParentGateState(container.pinRepository, PinGate(container.pinPolicy))
                runBlocking { gate.load() }
                ParentGate(gate, sum, {}, holdMs = 1)
            }
        }
        compose.onNodeWithTag("adult-hold").performTouchInput { down(center) }
        await("adult-challenge")
    }

    @Test
    fun namesStayOutOfScreenshots() {
        open(child())
        val flags = { compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE }
        compose.waitForIdle()
        assertTrue(flags() != 0)
        shown = false
        compose.waitForIdle()
        assertEquals(0, flags())
    }

    @Test
    fun choicesAreStoredWithoutTouchingThePoints() {
        val child = child()
        unlock(child)
        runBlocking { container.repository.addPoints(child.id, 30, finishedActivity = true) }
        press("prize-limit-180")
        press("prize-every-5")
        compose.waitUntil(10_000) { stored(child.id)?.pace?.every == 5 && stored(child.id)?.pace?.limitSeconds == 180 }
        assertEquals(30, stored(child.id)?.points)
        compose.waitUntil(10_000) {
            runCatching { compose.onNodeWithTag("prize-every-5").assertIsSelected() }.isSuccess
        }
        press("world-sea")
        compose.onNodeWithTag("world-sea").assertIsSelected()
        press("lang-en")
        assertEquals("en", container.family.language())
    }

    @Test
    fun theReportHasEveryBandAndTheOtherChildIsOneTouchAway() {
        val child = child("Ana", AgeBand.SIX_TO_EIGHT)
        child("Rui")
        val hitsBySkill = mapOf(LearningModule.ADDITION to 9, LearningModule.DIVISION to 6, LearningModule.CLOCK to 2)
        hitsBySkill.forEach { (skill, hits) ->
            runBlocking {
                container.repository.saveSession(LearningSession(0, child.id, skill, hits, 10 - hits, 65_000, 1))
            }
        }
        unlock(child)
        compose.waitUntil(10_000) { hasText("17 / 13") }
        assertTrue(hasText("3 min"))
        compose.onAllNodesWithTag("parent-child")[1].performClick()
        compose.waitUntil(10_000) { !hasText("17 / 13") }
    }

    private fun hasText(text: String): Boolean =
        compose
            .onAllNodesWithTag("parent-page", useUnmergedTree = true)
            .fetchSemanticsNodes()
            .any { page -> page.textsBelow().any { text in it } }

    private fun androidx.compose.ui.semantics.SemanticsNode.textsBelow(): List<String> =
        config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }.map { it.text } +
            children.flatMap { it.textsBelow() }

    @Test
    fun aChildIsDeletedOnlyAfterAYes() {
        val child = child()
        unlock(child)
        press("child-delete")
        compose.onNodeWithTag("ask-no").performClick()
        assertTrue(stored(child.id) != null)
        press("child-delete")
        compose.onNodeWithTag("ask-yes").performClick()
        compose.waitUntil(10_000) { stored(child.id) == null }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("child-delete").fetchSemanticsNodes().isEmpty() }
        assertTrue(runBlocking { container.repository.observeProfiles().first() }.isEmpty())
    }

    @Test
    fun lockedFeaturesAreNotOnThePage() {
        container.entitlements = Entitlements { it == PremiumFeature.SEASONAL_PRIZES }
        unlock(child())
        listOf("world-sea", "lang-en", "class-csv").forEach { compose.onNodeWithTag(it).assertDoesNotExist() }
        assertFalse(backs > 0)
    }

    @Test
    fun aLockedSeasonIsNotNamed() {
        container.entitlements = Entitlements { it == PremiumFeature.THEMED_WORLDS }
        unlock(child())
        compose.onNodeWithTag("world-sea").assertExists()
        assertFalse(hasText("Prémio da época"))
    }

    @Test
    fun withoutChildrenThePageStillHasTheFamilyChoices() {
        unlock(null)
        compose.onNodeWithTag("child-delete").assertDoesNotExist()
        compose.onNodeWithTag("lang-en").assertExists()
    }
}
