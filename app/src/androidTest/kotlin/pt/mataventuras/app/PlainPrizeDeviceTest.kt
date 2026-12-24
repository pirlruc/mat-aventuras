package pt.mataventuras.app

import android.content.Intent
import android.graphics.Bitmap
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import pt.mataventuras.app.prize.ComposePrizeActivity
import pt.mataventuras.app.prize.PrizeViewModel
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PrizePhase
import pt.mataventuras.domain.prize.PrizeSession
import pt.mataventuras.domain.prize.PrizeUiEvent

/** Opens and starts each prize drawn with Compose. The pictures stay in the cache folder of the app. */
@RunWith(AndroidJUnit4::class)
class PlainPrizeDeviceTest {
    private val tools = InstrumentationRegistry.getInstrumentation()

    @Test
    fun everyPlainPrizePlays() {
        val folder = File(tools.targetContext.cacheDir, "prizes").apply { mkdirs() }
        ComposePrize.entries.forEach { prize ->
            val screen = open(prize)
            val session = session(screen)
            tools.runOnMainSync { session.onEvent(PrizeUiEvent.Start) }
            runBlocking { withTimeout(LIMIT_MS) { session.state.first { it.phase == PrizePhase.PLAYING } } }
            save(folder, "$prize")
            tools.runOnMainSync { screen.finish() }
        }
    }

    private fun open(prize: ComposePrize): ComposePrizeActivity {
        val monitor = tools.addMonitor(ComposePrizeActivity::class.java.name, null, false)
        val intent = ComposePrizeActivity.intent(tools.targetContext, prize, seed = 3L)
        tools.targetContext.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val screen = monitor.waitForActivityWithTimeout(LIMIT_MS) as ComposePrizeActivity?
        tools.removeMonitor(monitor)
        return requireNotNull(screen) { "$prize did not open" }
    }

    /** A game draws all the time, so the test must not wait until the app is idle. */
    private fun session(screen: ComposePrizeActivity): PrizeSession {
        lateinit var session: PrizeSession
        tools.runOnMainSync { session = ViewModelProvider(screen)[PrizeViewModel::class.java].session }
        return session
    }

    private fun save(
        folder: File,
        name: String,
    ) {
        var picture: Bitmap? = null
        val drawn =
            within(LIMIT_MS) {
                picture = tools.uiAutomation.takeScreenshot()
                (picture?.colours() ?: 0) >= MIN_COLOURS
            }
        assertTrue("$name is not drawn", drawn)
        File(folder, "$name.png").outputStream().use { picture?.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val LIMIT_MS = 10_000L
        const val MIN_COLOURS = 12
    }
}
