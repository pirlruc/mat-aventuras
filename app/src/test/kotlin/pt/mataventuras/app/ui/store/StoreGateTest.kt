package pt.mataventuras.app.ui.store

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.data.local.MatAventurasDatabase
import pt.mataventuras.data.store.RecordStore
import pt.mataventuras.data.store.StoreFailure
import pt.mataventuras.data.store.StoreState
import pt.mataventuras.domain.parent.AdultChallenge

@RunWith(RobolectricTestRunner::class)
@Config(application = MatAventurasApp::class, sdk = [34])
class StoreGateTest {
    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf<StoreState>(StoreState.Opening)
    private var retries = 0
    private var erases = 0

    private fun show() {
        compose.enableAccessibilityChecks()
        compose.setContent {
            StoreGate(
                state = state,
                onRetry = { retries += 1 },
                onErase = { erases += 1 },
                challenge = AdultChallenge(12, 3),
            ) { Text("child records") }
        }
    }

    private fun absent(tag: String) = assertEquals(tag, 0, compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size)

    private fun records() = compose.onNodeWithText("child records")

    @Test
    fun recordsAppearOnlyWhenReadyAndWaitingDoesNotFlash() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(100)
        absent("store-waiting")
        records().assertDoesNotExist()
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithTag("store-waiting").assertIsDisplayed()
        records().assertDoesNotExist()
        state = StoreState.Ready
        compose.mainClock.autoAdvance = true
        records().assertIsDisplayed()
    }

    @Test
    fun aRetryableFailureOffersNoErase() {
        state = StoreState.Failed(StoreFailure.RETRY)
        show()
        records().assertDoesNotExist()
        absent("store-parent")
        compose.onNodeWithTag("store-retry").performClick()
        assertEquals(1, retries)
        assertEquals(0, erases)
    }

    private fun passTheHold(answer: () -> String = { "36" }) {
        compose.onNodeWithTag("store-parent").performScrollTo().performClick()
        compose.onNodeWithTag("adult-hold").assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("adult-hold").performTouchInput { down(center) }
        repeat(40) {
            ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(64))
            compose.mainClock.advanceTimeBy(64)
        }
        compose.onNodeWithTag("adult-hold").assertDoesNotExist()
        compose.onRoot().performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.onNodeWithTag("pin-reset-answer").performTextInput(answer())
        compose.onNodeWithTag("adult-continue").performScrollTo().performClick()
    }

    @Test
    fun eraseNeedsTheAdultHoldAndASecondButton() {
        state = StoreState.Failed(StoreFailure.KEY_LOST)
        show()
        absent("store-erase")
        passTheHold()
        assertEquals(0, erases)
        compose.onNodeWithText("A chave que protege", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("store-back").performScrollTo().performClick()
        absent("store-erase")
        assertEquals(0, erases)
        passTheHold()
        compose.onNodeWithTag("store-erase").performScrollTo().performClick()
        assertEquals(1, erases)
        records().assertDoesNotExist()
    }

    @Test
    fun anUnreadableStoreSaysWhyAndANewStateStartsAtTheChildScreen() {
        state = StoreState.Failed(StoreFailure.UNREADABLE)
        show()
        passTheHold()
        compose.onNodeWithText("O ficheiro dos registos", substring = true).performScrollTo().assertIsDisplayed()
        state = StoreState.Failed(StoreFailure.RETRY)
        compose.onNodeWithTag("store-retry").assertIsDisplayed()
        absent("store-erase")
    }

    @Test
    fun theAppGateShowsContentForItsOpenStore() {
        val app = ApplicationProvider.getApplicationContext<MatAventurasApp>()
        compose.setContent { StoreGate(app.container.store, app.container.database) { SqlCipherNotice() } }
        compose.onNodeWithTag("sqlcipher-notice").assertIsDisplayed()
        compose.onNodeWithText("ZETETIC LLC", substring = true).assertExists()
    }

    /** The answer to the sum the app drew. */
    private fun drawnProduct(): String {
        val prompt =
            compose
                .onNodeWithTag("adult-challenge")
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .joinToString()
        val (left, right) = Regex("\\d+").findAll(prompt).map { it.value.toInt() }.toList()
        return (left * right).toString()
    }

    // Robolectric has no Keystore, so an encrypted store really fails here.
    @Test
    fun theAppGateRetriesAndErasesItsStore() {
        val app = ApplicationProvider.getApplicationContext<MatAventurasApp>()
        val marker = app.getDatabasePath("mat_aventuras_enc.ready")
        checkNotNull(marker.parentFile).mkdirs()
        marker.writeText("")
        val store = RecordStore.create(app, encrypted = true) {}
        val database =
            store
                .attach(Room.databaseBuilder(app, MatAventurasDatabase::class.java, store.databaseName))
                .build()
        runBlocking { store.open(database) }
        assertEquals(StoreState.Failed(StoreFailure.UNREADABLE), store.state.value)
        compose.setContent { StoreGate(store, database) {} }
        passTheHold(::drawnProduct)
        compose.onNodeWithTag("store-erase").performScrollTo().performClick()
        compose.waitUntil(8_000) { store.state.value == StoreState.Failed(StoreFailure.RETRY) }
        compose.onNodeWithTag("store-retry").performClick()
        compose.waitUntil(8_000) {
            compose.onAllNodesWithTag("store-retry").fetchSemanticsNodes().isNotEmpty()
        }
        database.close()
        marker.delete()
    }

    // A parent that redraws must neither restart the gate nor lose the parent's place in it.
    @Test
    fun redrawingTheHostKeepsTheGateWhereItWas() {
        val app = ApplicationProvider.getApplicationContext<MatAventurasApp>()
        var tick by mutableStateOf(0)
        var modifier by mutableStateOf<Modifier>(Modifier)
        state = StoreState.Failed(StoreFailure.KEY_LOST)
        compose.setContent {
            Column {
                Text("tick $tick")
                SqlCipherNotice(modifier)
                StoreGate(app.container.store, app.container.database) { Text("open") }
                StoreGate(state, { retries += 1 }, {}, AdultChallenge(12, 3)) {}
            }
        }
        compose.onNodeWithText("tick 0").assertExists()
        tick = 1
        compose.onNodeWithText("tick 1").assertExists()
        modifier = Modifier.padding(1.dp)
        compose.onNodeWithTag("sqlcipher-notice").assertExists()
        compose.onNodeWithText("open").assertExists()
    }

    @Test
    fun redrawingTheHostKeepsTheAdultHold() {
        var tick by mutableStateOf(0)
        state = StoreState.Failed(StoreFailure.UNREADABLE)
        val retry = { retries += 1 }
        compose.setContent {
            Text("tick $tick")
            StoreGate(state, retry, {}, AdultChallenge(12, 3)) {}
        }
        compose.onNodeWithTag("store-parent").performClick()
        compose.onNodeWithTag("adult-hold").assertIsDisplayed()
        tick = 1
        compose.onNodeWithText("tick 1").assertExists()
        compose.onNodeWithTag("adult-hold").assertExists()
        state = StoreState.Opening
        compose.waitUntil(8_000) { compose.onAllNodesWithTag("store-waiting").fetchSemanticsNodes().isNotEmpty() }
    }
}
