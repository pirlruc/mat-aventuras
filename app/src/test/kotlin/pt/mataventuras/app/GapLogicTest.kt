package pt.mataventuras.app

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Button
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import pt.mataventuras.app.di.roomAllowsMainThread
import pt.mataventuras.app.engine.FrameClock
import pt.mataventuras.app.engine.GodotRewardBinder
import pt.mataventuras.app.engine.GodotRuntime
import pt.mataventuras.app.engine.NativeKartHost
import pt.mataventuras.app.engine.NativeRunnerHost
import pt.mataventuras.app.engine.OffroadRacerLoop
import pt.mataventuras.app.engine.OffroadScene
import pt.mataventuras.app.engine.OffroadSpan
import pt.mataventuras.app.engine.Platformer2dLoop
import pt.mataventuras.app.engine.PlatformerRect
import pt.mataventuras.app.engine.PlatformerScene
import pt.mataventuras.app.engine.paintKartCourse
import pt.mataventuras.app.engine.paintRunnerCourse
import pt.mataventuras.domain.engine.OffroadCircuit
import pt.mataventuras.domain.engine.PlatformerEnemy
import pt.mataventuras.domain.engine.PlatformerPowerup
import pt.mataventuras.domain.engine.PlatformerWorld
import pt.mataventuras.domain.engine.RewardGame
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.plugin.KartPluginActivity
import pt.mataventuras.plugin.RunnerPluginActivity

@RunWith(RobolectricTestRunner::class)
@Config(application = MatAventurasApp::class, sdk = [34])
class GapLogicTest {
    @Test
    fun drawHelpersAndEdgeBranches() {
        val bitmap = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888)
        val canvas =
            androidx.compose.ui.graphics
                .Canvas(android.graphics.Canvas(bitmap))
        val circuit = OffroadCircuit(7)
        val kart = OffroadRacerLoop(circuit)
        val level =
            PlatformerWorld.DEFAULT.copy(
                powerups = listOf(PlatformerPowerup(1f, grow = false), PlatformerPowerup(2f, grow = true)),
                enemies = listOf(PlatformerEnemy(0f, 4f, 1f)),
            )
        val runner = Platformer2dLoop(level = level, ringsTarget = 1)
        runner.state = runner.state.copy(form = 2)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(80f, 80f)) {
            paintKartCourse(ArrayList<OffroadSpan>(16), kart.state, circuit, Mascot.SPEEDY_HEDGEHOG)
            paintRunnerCourse(ArrayList<PlatformerRect>(32), runner.state, Mascot.BRAVE_PLUMBER, level)
        }
        val tiles = ArrayList<PlatformerRect>(32)
        PlatformerScene.fillTiles(tiles, runner.state, Mascot.SPEEDY_HEDGEHOG, 400f, 800f, level)
        assertTrue(tiles.isNotEmpty())
        assertTrue(OffroadScene.skyArgb(circuit) != 0L)

        val settled = Platformer2dLoop()
        settled.state = settled.state.copy(finished = true)
        settled.tick()
        settled.state = settled.state.copy(finished = false, alive = false)
        settled.tick()

        var now = 1L
        val clock = FrameClock({ now })
        assertEquals(0f, clock.delta())
        now = 1_000_000_000L
        assertTrue(clock.delta() > 0f)

        assertFalse(GodotRuntime.isSurfaceReady(0, 100))
        assertFalse(GodotRuntime.isSurfaceReady(100, 10))
        assertTrue(GodotRuntime.isSurfaceReady(33, 33))
        assertFalse(GodotRuntime.isRobolectricFingerprint("google/sdk"))
        assertTrue(GodotRuntime.isRobolectricFingerprint("Robolectric"))
        assertFalse(
            GodotRuntime.shouldRestartHost(
                alreadyRestarted = true,
                finishing = false,
                destroyed = false,
                fromRelaunch = false,
            ),
        )
        assertTrue(GodotRuntime.shouldRestartHost(false, false, false, false))

        assertFalse(roomAllowsMainThread("google/sdk"))
        assertTrue(roomAllowsMainThread("robolectric"))
    }

    @Test
    fun emptyExtrasAndMinifiedAttach() {
        val kart =
            Robolectric.buildActivity(KartPluginActivity::class.java, Intent()).setup().get()
        assertEquals("", kart.sceneCode())
        assertEquals("", kart.ageCode())
        assertEquals("", kart.childName())
        kart.godotRestarted = true
        assertTrue(kart.godotRestarted)
        NativeKartHost.attach(kart, showUi = true, frameLimit = 1)
        ShadowLooper.idleMainLooper()
        kart.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()

        val runner =
            Robolectric.buildActivity(RunnerPluginActivity::class.java, Intent()).setup().get()
        runner.acceptRelaunch(Intent())
        NativeRunnerHost.attach(runner, showUi = true, frameLimit = 1)
        ShadowLooper.idleMainLooper()
        runner.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun bootBackOpensTheCanvasFallback() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val kart =
            Robolectric
                .buildActivity(
                    KartPluginActivity::class.java,
                    pt.mataventuras.app.engine.EngineLauncher.intentFor(
                        context,
                        AgeBand.SIX_TO_EIGHT,
                        Mascot.BRAVE_PLUMBER,
                        "Rui",
                        pt.mataventuras.domain.model.EngineKind.THREE_D,
                    ),
                ).setup()
                .get()
        GodotRewardBinder.bindKart(kart, embed = true) { _, _ -> }
        clickLabeled(kart, "prize-boot-retry")
        clickLabeled(kart, "prize-boot-back")
        assertNotNull(kart.nativeSession)

        val runner =
            Robolectric
                .buildActivity(
                    RunnerPluginActivity::class.java,
                    pt.mataventuras.app.engine.EngineLauncher.intentFor(
                        context,
                        AgeBand.THREE_TO_FIVE,
                        Mascot.SPEEDY_HEDGEHOG,
                        "Ana",
                        game = RewardGame.RUNNER,
                    ),
                ).setup()
                .get()
        GodotRewardBinder.bindRunner(runner, embed = true) { _, _ -> }
        clickLabeled(runner, "prize-boot-back")
        assertNotNull(runner.loop)
    }

    private fun clickLabeled(
        activity: Activity,
        tag: String,
    ) = activity.window.decorView
        .findViewWithTag<Button>(tag)
        .performClick()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26])
class Sdk26ProcessNameTest {
    @Test
    fun hostProcessNameUsesProcOnOlderApis() {
        val name = hostProcessName()
        assertNotNull(name)
    }
}
