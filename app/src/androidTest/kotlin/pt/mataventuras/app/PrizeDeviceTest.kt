package pt.mataventuras.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Process
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.FileInputStream
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.plugin.KartPluginActivity
import pt.mataventuras.plugin.RunnerPluginActivity

/**
 * Launches every prize on a device. Ready means the Godot scene called
 * [pt.mataventuras.app.engine.GodotBridge.prizeReady]. Then the test touches
 * Play on the card and checks that the game is drawn.
 */
@RunWith(AndroidJUnit4::class)
class PrizeDeviceTest {
    @Test
    fun everyPrizeBecomesReady() {
        val prizes =
            listOf(
                Prize("runner", RunnerPluginActivity::class.java, "RUNNER", AgeBand.THREE_TO_FIVE.name),
                Prize("climb", RunnerPluginActivity::class.java, "CLIMB", AgeBand.THREE_TO_FIVE.name),
                Prize("chomp", RunnerPluginActivity::class.java, "CHOMP", AgeBand.THREE_TO_FIVE.name),
                Prize("invaders", RunnerPluginActivity::class.java, "INVADERS", AgeBand.SIX_TO_EIGHT.name),
                Prize("kart", KartPluginActivity::class.java, "KART", AgeBand.SIX_TO_EIGHT.name),
            )
        prizes.forEach { prize ->
            stopEngines()
            shell("logcat -c")
            launch(prize)
            val log = waitForHost(prize.name)
            assertTrue(
                "${prize.name} did not become ready\n${log.takeLast(2_000)}",
                log.contains("boot-ready") && !log.contains("boot-timeout"),
            )
            assertPlays(prize.name)
        }
    }

    private fun stopEngines() {
        val pkg = InstrumentationRegistry.getInstrumentation().targetContext.packageName
        // pidof matches the 15-character comm, which truncates :engine2d.
        shell("ps -A").lineSequence().forEach { line ->
            if (!line.contains("$pkg:engine")) return@forEach
            val pid =
                line
                    .trim()
                    .split(Regex("\\s+"))
                    .getOrNull(1)
                    ?.toIntOrNull()
                    ?: return@forEach
            Log.i("MatPrize", "stop $pid")
            Process.killProcess(pid)
        }
        val deadline = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < deadline && shell("ps -A").contains("$pkg:engine")) {
            Thread.sleep(200)
        }
    }

    private fun launch(prize: Prize) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.startActivity(
            Intent(context, prize.type)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("scene", prize.scene)
                .putExtra("mascot", "speedy_hedgehog")
                .putExtra("name", "Ana")
                .putExtra("age", prize.age),
        )
    }

    private fun waitForHost(name: String): String {
        val deadline = System.currentTimeMillis() + 45_000L
        var log = ""
        while (System.currentTimeMillis() < deadline) {
            log = shell("logcat -d -s MatPrize:I godot:I AndroidRuntime:E")
            if (log.contains("boot-ready") || log.contains("boot-timeout")) return log
            Thread.sleep(400)
        }
        org.junit.Assert.fail("$name never logged the boot overlay\n${log.takeLast(1_200)}")
        return log
    }

    private fun capture(name: String): Bitmap? {
        shell("screencap -p /data/local/tmp/mat-006-$name.png")
        val descriptor =
            InstrumentationRegistry
                .getInstrumentation()
                .uiAutomation
                .executeShellCommand("cat /data/local/tmp/mat-006-$name.png")
        return FileInputStream(descriptor.fileDescriptor).use { BitmapFactory.decodeStream(it) }
    }

    /** Touches Play on the card until the game runs, and waits for its picture. */
    private fun assertPlays(name: String) {
        val card = requireNotNull(capture("$name-card")) { "$name has no picture" }
        val play = "input tap ${card.width / 2} ${card.height * START_PERCENT / 100}"
        val started =
            within(START_MS) {
                shell(play)
                hasWinButton()
            }
        assertTrue("$name did not start", started)
        var colours = 0
        val drawn =
            within(DRAW_MS) {
                colours = capture(name)?.colours() ?: 0
                colours >= MIN_COLOURS
            }
        assertTrue("$name shows $colours colours", drawn)
    }

    /** The debug win button comes with the game, after the card. */
    private fun hasWinButton(): Boolean {
        val screen = InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow ?: return false
        return screen.findAccessibilityNodeInfosByText(DEBUG_WIN_TAG).isNotEmpty()
    }

    private fun shell(command: String): String {
        val descriptor =
            InstrumentationRegistry
                .getInstrumentation()
                .uiAutomation
                .executeShellCommand(command)
        return FileInputStream(descriptor.fileDescriptor).bufferedReader().use { it.readText() }
    }

    private data class Prize(
        val name: String,
        val type: Class<*>,
        val scene: String,
        val age: String,
    )

    private companion object {
        const val START_MS: Long = 15_000
        const val DRAW_MS: Long = 10_000
        const val START_PERCENT: Int = 62
        const val MIN_COLOURS: Int = 40
    }
}
