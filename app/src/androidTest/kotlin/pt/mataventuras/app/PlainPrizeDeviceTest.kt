package pt.mataventuras.app

import android.content.Intent
import android.graphics.Bitmap
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import java.io.File
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import pt.mataventuras.app.prize.ComposePrizeActivity
import pt.mataventuras.app.prize.PrizeViewModel
import pt.mataventuras.app.prize.isRunning
import pt.mataventuras.domain.prize.ComposePrize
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
            val intent = ComposePrizeActivity.intent(tools.targetContext, prize, seed = 3L)
            tools.targetContext.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            waitFor(prize)
            save(folder, "$prize-card")
            onScreen { session(it).onEvent(PrizeUiEvent.Start) }
            Thread.sleep(PLAY_MS)
            onScreen { assertTrue("$prize", isRunning(session(it).state.value.phase)) }
            save(folder, "$prize-play")
            onScreen { it.finish() }
        }
    }

    private fun session(screen: ComposePrizeActivity): PrizeSession =
        ViewModelProvider(screen)[PrizeViewModel::class.java].session

    /** A game draws all the time, so the test must not wait until the app is idle. */
    private fun onScreen(work: (ComposePrizeActivity) -> Unit) = tools.runOnMainSync { work(requireNotNull(shown())) }

    private fun shown(): ComposePrizeActivity? =
        ActivityLifecycleMonitorRegistry
            .getInstance()
            .getActivitiesInStage(Stage.RESUMED)
            .filterIsInstance<ComposePrizeActivity>()
            .singleOrNull()

    private fun waitFor(prize: ComposePrize) {
        val end = System.currentTimeMillis() + OPEN_MS
        var open = false
        while (!open && System.currentTimeMillis() < end) {
            Thread.sleep(100)
            tools.runOnMainSync { open = shown()?.let(::session)?.prize == prize }
        }
        assertTrue("$prize did not open", open)
    }

    private fun save(
        folder: File,
        name: String,
    ) {
        Thread.sleep(SETTLE_MS)
        val picture = tools.uiAutomation.takeScreenshot()
        assertNotNull(name, picture)
        File(folder, "$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val OPEN_MS = 10_000L
        const val PLAY_MS = 4_500L
        const val SETTLE_MS = 600L
    }
}
