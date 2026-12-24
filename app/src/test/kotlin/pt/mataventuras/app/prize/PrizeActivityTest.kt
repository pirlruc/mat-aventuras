package pt.mataventuras.app.prize

import android.app.Activity
import android.content.res.Configuration
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import pt.mataventuras.app.R
import pt.mataventuras.app.debugInstantWin
import pt.mataventuras.app.engine.EngineLauncher
import pt.mataventuras.app.ui.prizeGoal
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PrizePhase
import pt.mataventuras.domain.prize.PrizeSession
import pt.mataventuras.domain.prize.PrizeUiEvent

/** The host of the prizes: the limit, the result, and a turn of the screen. */
@RunWith(RobolectricTestRunner::class)
class PrizeActivityTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private var debugBefore = false

    /** It owns the frames, so the test sends the time to the game. */
    @get:Rule
    val compose = createEmptyComposeRule()

    @Before
    fun prepare() {
        debugBefore = debugInstantWin
        debugInstantWin = false
    }

    @After
    fun restore() {
        debugInstantWin = debugBefore
    }

    private fun open(limitSeconds: Int): ActivityController<ComposePrizeActivity> {
        val intent = ComposePrizeActivity.intent(context, ComposePrize.TOWER, seed = 4L, limitSeconds = limitSeconds)
        return Robolectric.buildActivity(ComposePrizeActivity::class.java, intent).setup()
    }

    private fun session(host: Activity): PrizeSession =
        ViewModelProvider(host as ComposePrizeActivity)[PrizeViewModel::class.java].session

    private fun letPass(ms: Long) {
        compose.waitForIdle()
        shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS)
    }

    private fun play(host: ComposePrizeActivity) {
        startPlay(host)
        compose.waitForIdle()
    }

    @Test
    fun theLimitWaitsOnTheCardAndStartsWithThePlay() {
        val host = open(limitSeconds = 2).get()
        letPass(3_000)
        assertFalse(host.isFinishing)
        assertFalse(host.intent.hasExtra(PrizeLimit.EXTRA_DEADLINE))
        play(host)
        assertTrue(host.intent.getLongExtra(PrizeLimit.EXTRA_DEADLINE, 0L) > 0L)
        assertFalse(host.isFinishing)
        letPass(2_500)
        assertTrue(host.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(host).resultCode)
    }

    @Test
    fun theWinStopsTheLimitAndGivesTheResult() {
        val host = open(limitSeconds = 2).get()
        play(host)
        session(host).onEvent(PrizeUiEvent.Win)
        letPass(100)
        assertEquals(PrizePhase.WON, session(host).state.value.phase)
        letPass(3_000)
        assertFalse(host.isFinishing)
        assertEquals(Activity.RESULT_OK, shadowOf(host).resultCode)
        assertTrue(shadowOf(host).resultIntent.getBooleanExtra(EngineLauncher.RESULT_FINISHED, false))
    }

    @Test
    fun aTurnOfTheScreenKeepsTheGameAndItsLimit() {
        val control = open(limitSeconds = 4)
        val before = control.get()
        play(before)
        val game = session(before)
        val deadline = before.intent.getLongExtra(PrizeLimit.EXTRA_DEADLINE, 0L)
        val side = Configuration(before.resources.configuration)
        side.orientation = Configuration.ORIENTATION_LANDSCAPE
        control.configurationChange(side)
        control.recreate()
        val after = control.get()
        assertNotSame(before, after)
        assertSame(game, session(after))
        assertEquals(deadline, after.intent.getLongExtra(PrizeLimit.EXTRA_DEADLINE, 0L))
        game.onEvent(PrizeUiEvent.Win)
        letPass(100)
        control.recreate()
        letPass(5_000)
        assertFalse(control.get().isFinishing)
        assertEquals(Activity.RESULT_OK, shadowOf(control.get()).resultCode)
    }

    @Test
    fun leavingFromTheCardGivesNoPrize() {
        val host = open(limitSeconds = 0).get()
        compose.onNodeWithTag("prize-back").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertTrue(host.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(host).resultCode)
    }

    @Test
    fun aGameWithoutALimitNeverStops() {
        val host = open(limitSeconds = 0).get()
        play(host)
        letPass(3_000)
        assertFalse(host.isFinishing)
    }

    @Test
    fun theGameIsCalmWithoutAnimationsOrWithAScreenReader() {
        assertFalse(calmGame(context))
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertTrue(calmGame(context))
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val reader = shadowOf(context.getSystemService(AccessibilityManager::class.java))
        reader.setEnabled(true)
        reader.setTouchExplorationEnabled(true)
        assertTrue(calmGame(context))
    }

    @Test
    fun aGameThatWasPausedGoesOn() {
        val control = open(limitSeconds = 0)
        val host = control.get()
        play(host)
        control.pause()
        compose.waitForIdle()
        assertEquals(PrizePhase.PAUSED, session(host).state.value.phase)
        control.resume()
        compose.onNodeWithTag("prize-resume").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertTrue(isRunning(session(host).state.value.phase))
    }

    @Test
    fun aGameWithoutASeedAlsoStarts() {
        val intent = ComposePrizeActivity.intent(context, ComposePrize.BALLOONS)
        val host = Robolectric.buildActivity(ComposePrizeActivity::class.java, intent).setup().get()
        play(host)
        assertTrue(isRunning(session(host).state.value.phase))
    }

    @Test
    fun anUnknownGameStillHasAGoal() {
        assertEquals(context.getString(R.string.prize_goal_fallback), context.prizeGoal("chess"))
        assertEquals(context.getString(R.string.prize_goal_snake), context.prizeGoal("snake"))
    }

    @Test
    fun aTurnWithoutALimitAddsNone() {
        val control = open(limitSeconds = 0)
        control.recreate()
        assertFalse(control.get().intent.hasExtra(PrizeLimit.EXTRA_DEADLINE))
    }
}
