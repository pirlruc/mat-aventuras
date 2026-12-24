package pt.mataventuras.app.prize

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import pt.mataventuras.app.debugAnswersFor
import pt.mataventuras.app.engine.EngineLauncher
import pt.mataventuras.app.fingerprintOrEmpty
import pt.mataventuras.domain.engine.EnginePluginContract
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.plugin.RunnerPluginActivity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrizeLimitTest {
    private fun host(seconds: String?): Activity =
        Robolectric
            .buildActivity(Activity::class.java, Intent().putExtra(EnginePluginContract.EXTRA_PRIZE_LIMIT, seconds))
            .setup()
            .get()

    private fun pass(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS)

    @Test
    fun theHostStopsWhenTheTimeIsUpAndASecondStartKeepsTheDeadline() {
        val host = host("2")
        PrizeLimit.arm(host)
        val deadline = host.intent.getLongExtra(PrizeLimit.EXTRA_DEADLINE, 0L)
        pass(1_000)
        PrizeLimit.arm(host)
        assertEquals(deadline, host.intent.getLongExtra(PrizeLimit.EXTRA_DEADLINE, 0L))
        assertFalse(host.isFinishing)
        pass(1_100)
        assertTrue(host.isFinishing)
    }

    @Test
    fun aCancelledLimitAndAMissingOneNeverStopTheHost() {
        listOf(null, "0", "many").forEach { seconds ->
            val host = host(seconds)
            PrizeLimit.arm(host)
            pass(5_000)
            assertFalse(host.isFinishing)
        }
        val host = host("1")
        PrizeLimit.arm(host)
        PrizeLimit.cancel(host)
        pass(5_000)
        assertFalse(host.isFinishing)
    }

    @Test
    fun aHostThatIsGoneOrNotDueIsLeftAlone() {
        val now = SystemClock.elapsedRealtime()
        PrizeLimit.stopIfDue(null, now, 1)
        val host = host("1")
        PrizeLimit.stopIfDue(host, now + 60_000, 30)
        assertFalse(host.isFinishing)
        host.finish()
        PrizeLimit.stopIfDue(host, now, 1)
        val gone = Robolectric.buildActivity(Activity::class.java).setup()
        gone.destroy()
        PrizeLimit.stopIfDue(gone.get(), now, 1)
    }

    @Test
    fun anEngineHostGivesItsOwnResult() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val intent = EngineLauncher.intentFor(context, AgeBand.SIX_TO_EIGHT, Mascot.HERO_PUP, "Ana", limitSeconds = 1)
        val runner = Robolectric.buildActivity(RunnerPluginActivity::class.java, intent).setup().get()
        pass(1_200)
        assertTrue(runner.isFinishing)
        assertTrue(runner.isRewardSettled())
    }

    @Test
    fun answersAreMarkedOnlyInTestsAndDebugBuilds() {
        assertEquals("", fingerprintOrEmpty(null))
        assertTrue(debugAnswersFor("robolectric", 0))
        assertTrue(debugAnswersFor("other", ApplicationInfo.FLAG_DEBUGGABLE))
        assertFalse(debugAnswersFor("other", 0))
    }
}
