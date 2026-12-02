package pt.mataventuras.app.ui

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import pt.mataventuras.app.R
import pt.mataventuras.app.ui.home.columnsForWidth
import pt.mataventuras.app.ui.home.homeColumnCount
import pt.mataventuras.app.ui.home.widthDpFor
import pt.mataventuras.domain.voice.VoiceScripts

@RunWith(RobolectricTestRunner::class)
class PackAndLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun portuguesePackMatchesTheResource() {
        val context = context()
        assertEquals(context.getString(R.string.voice_lets_play), context.packLine(VoiceScripts.LETS_PLAY))
        assertEquals(
            context.getString(R.string.voice_snake_prompt) + " 4",
            context.packLine(VoiceScripts.SNAKE_PROMPT + " 4"),
        )
        assertEquals(context.getString(R.string.voice_money, 2, 5), context.packLine(VoiceScripts.moneyPrompt(2, 5)))
        assertEquals(
            context.getString(R.string.voice_missing_letter, "c_sa"),
            context.packLine(VoiceScripts.missingLetter("c_sa")),
        )
        assertEquals(context.getString(R.string.voice_balloon, "3"), context.packLine(VoiceScripts.popBalloon("3")))
        assertEquals(context.getString(R.string.voice_fish, "5"), context.packLine(VoiceScripts.catchFish("5")))
        assertEquals(
            context.getString(R.string.voice_continue_as, "Ana"),
            context.packLine(VoiceScripts.continueAs("Ana")),
        )
        assertEquals(
            context.getString(R.string.voice_greeting_young, "Luna"),
            context.packLine("id:voice.greet.young|Luna"),
        )
        assertEquals(
            context.getString(R.string.voice_greeting_older, "Luna"),
            context.packLine("id:voice.greet.older|Luna"),
        )
        assertEquals(context.getString(R.string.voice_mascot_me, "Luna"), context.packLine("id:voice.mascot|Luna"))
        assertEquals("plain", context.packLine("plain"))
        assertEquals(context.getString(R.string.adult_prompt, 6, 7), context.packLine("id:adult|6|7"))
        assertEquals("id:voice.money", context.packLine("id:voice.money"))
        assertEquals("id:voice.money|no|1", context.packLine("id:voice.money|no|1"))
        assertEquals("id:voice.money|1", context.packLine("id:voice.money|1"))
        assertEquals("id:voice.money|1|no", context.packLine("id:voice.money|1|no"))
        assertEquals("id:other|1|2", context.packLine("id:other|1|2"))
        assertEquals("id:", context.packLine("id:"))
        assertEquals(context.getString(R.string.voice_missing_letter, ""), context.packLine("id:voice.letter"))
    }

    @Test
    fun englishPackDoesNotReturnThePortugueseSentence() {
        val base = context()
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.ENGLISH)
        val english = base.createConfigurationContext(config)
        val line = english.packLine(VoiceScripts.LETS_PLAY)
        assertEquals(english.getString(R.string.voice_lets_play), line)
        assertNotEquals(VoiceScripts.LETS_PLAY, line)
    }

    @Test
    fun prizeCopyReadsThePack() {
        val context = context()
        assertEquals(context.getString(R.string.prize_goal_kart), context.prizeGoal("kart"))
        assertEquals(context.getString(R.string.prize_controls_kart), context.prizeControls("KART"))
        assertEquals(context.getString(R.string.prize_goal_fallback), context.prizeGoal("missing"))
        val intro = context.prizeIntro("KART")
        assertEquals(
            context.getString(R.string.voice_lets_play) + " " +
                context.prizeGoal("KART") + " " + context.prizeControls("KART"),
            intro,
        )
    }

    @Test
    fun columnsFollowTheWindowWidth() {
        assertEquals(1, columnsForWidth(599))
        assertEquals(2, columnsForWidth(600))
        assertEquals(3, columnsForWidth(840))
        assertEquals(0, widthDpFor(WindowWidthSizeClass.Compact))
        assertEquals(600, widthDpFor(WindowWidthSizeClass.Medium))
        assertEquals(840, widthDpFor(WindowWidthSizeClass.Expanded))
    }

    @Test
    fun homeColumnCountUsesTheActivityAndTheConfiguration() {
        val activity: Activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        var fromActivity = 0
        var fromConfiguration = 0
        compose.setContent {
            CompositionLocalProvider(LocalActivity provides activity) {
                fromActivity = homeColumnCount()
            }
            CompositionLocalProvider(LocalActivity provides null) {
                fromConfiguration = homeColumnCount()
            }
        }
        assertTrue(fromActivity >= 1)
        assertTrue(fromConfiguration >= 1)
    }

    @Test
    fun animatorScaleChangesTheDuration() {
        val resolver = context().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertEquals(0f, animatorDurationScale(resolver))
        assertEquals(0, scaledDurationMillis(300, animatorDurationScale(resolver)))
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0.5f)
        assertEquals(150, scaledDurationMillis(300, animatorDurationScale(resolver)))
        assertEquals(0, scaledDurationMillis(0, 1f))
    }

    private fun context(): Context = ApplicationProvider.getApplicationContext()
}
