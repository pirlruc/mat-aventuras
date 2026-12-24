package pt.mataventuras.app.engine

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pt.mataventuras.app.DEBUG_WIN_TAG
import pt.mataventuras.app.R
import pt.mataventuras.app.debugInstantWin
import pt.mataventuras.app.ui.theme.DarkColours

@RunWith(RobolectricTestRunner::class)
class PrizeIntroTest {
    @Test
    fun jogarRemovesTheCard() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        PrizeIntro.attach(activity, "KART", embed = false)
        assertNull(activity.window.decorView.findViewWithTag<View>("prize-intro"))
        PrizeIntro.attach(activity, "KART", embed = true)
        assertTrue(PrizeIntro.isHolding(activity))
        PrizeIntro.attach(activity, "KART", embed = true)
        val card = activity.window.decorView.findViewWithTag<ViewGroup>("prize-intro")
        assertNotNull(card)
        val button =
            (0 until card!!.childCount)
                .map { card.getChildAt(it) }
                .filterIsInstance<Button>()
                .single()
        assertEquals(activity.getString(R.string.godot_play), button.text.toString())
        (card.parent as ViewGroup).removeView(card)
        button.performClick()
        PrizeIntro.attach(activity, "RUNNER", embed = true)
        val again = activity.window.decorView.findViewWithTag<ViewGroup>("prize-intro")
        val live =
            (0 until again!!.childCount)
                .map { again.getChildAt(it) }
                .filterIsInstance<Button>()
                .single()
        live.performClick()
        assertNull(activity.window.decorView.findViewWithTag<View>("prize-intro"))
        assertFalse(PrizeIntro.isHolding(activity))
        PrizeIntro.release(activity)
        assertFalse(PrizeIntro.isHolding(activity))
    }

    @Test
    fun debugWinAppearsAfterJogarOnlyOnDebugBuilds() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        var wins = 0
        debugInstantWin = false
        PrizeIntro.attach(activity, "KART", embed = true, onDebugWin = { wins += 1 })
        clickPlay(activity)
        assertNull(activity.window.decorView.findViewWithTag<Button>(DEBUG_WIN_TAG))
        assertEquals(0, wins)
        debugInstantWin = true
        PrizeIntro.attach(activity, "RUNNER", embed = true, onDebugWin = { wins += 1 })
        clickPlay(activity)
        val win = activity.window.decorView.findViewWithTag<Button>(DEBUG_WIN_TAG)
        assertNotNull(win)
        assertEquals(DEBUG_WIN_TAG, win!!.text.toString())
        win.performClick()
        assertEquals(1, wins)
        PrizeIntro.showDebugWin(activity) { wins += 1 }
        assertEquals(1, wins)
        debugInstantWin = true
    }

    private fun clickPlay(activity: Activity) {
        val card = activity.window.decorView.findViewWithTag<ViewGroup>("prize-intro")
        val play =
            (0 until card!!.childCount)
                .map { card.getChildAt(it) }
                .filterIsInstance<Button>()
                .single { it.text.toString() == activity.getString(R.string.godot_play) }
        play.performClick()
    }

    @Test
    fun theTimeLimitStartsWhenTheChildPlays() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        var plays = 0
        PrizeIntro.attach(activity, "KART", embed = true, onPlay = { plays += 1 })
        assertEquals(0, plays)
        clickPlay(activity)
        assertEquals(1, plays)
        PrizeIntro.attach(activity, "KART", embed = false, onPlay = { plays += 1 })
        assertEquals("a host without a card starts at once", 2, plays)
    }

    @Test
    @Config(qualifiers = "night")
    fun theCardIsDarkAtNight() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        assertEquals(DarkColours, HostViews.colours(activity))
    }
}
