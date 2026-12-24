package pt.mataventuras.app.ui

import android.provider.Settings
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.mataventuras.app.engine.GodotCopy
import pt.mataventuras.app.ui.art.Confetti
import pt.mataventuras.app.ui.lesson.board.AnswerCard
import pt.mataventuras.app.ui.lesson.board.CardLook
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.play.Face

/** A device can ask for less motion. Then nothing falls, beats, or shakes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "pt-rPT-w411dp-h891dp-xhdpi")
class MotionTest {
    @get:Rule
    val compose = createComposeRule()

    private val resolver = RuntimeEnvironment.getApplication().contentResolver

    private fun motion(scale: Float) =
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)

    @After
    fun restore() {
        motion(1f)
    }

    private fun show(paper: Boolean) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MatAventurasTheme(AgeBand.THREE_TO_FIVE) {
                if (paper) Confetti(Modifier.testTag("paper")) else Hint()
            }
        }
        compose.waitForIdle()
    }

    @androidx.compose.runtime.Composable
    private fun Hint() = AnswerCard(Face.Number(3), {}, Modifier.size(200.dp), CardLook.HINT)

    private fun pictures(): List<List<Int>> =
        listOf(250L, 250L).map { wait ->
            compose.mainClock.advanceTimeBy(wait)
            compose.waitForIdle()
            compose.onRoot().captureToImage().pixels()
        }

    private fun ImageBitmap.pixels(): List<Int> = toPixelMap().buffer.toList()

    @Test
    fun aHintBeatsUnlessTheDeviceIsCalm() {
        show(paper = false)
        val (before, after) = pictures()
        assertNotEquals(before, after)
    }

    @Test
    fun aHintIsStillOnACalmDevice() {
        motion(0f)
        show(paper = false)
        val (before, after) = pictures()
        assertEquals(before, after)
    }

    @Test
    fun noPaperFallsOnACalmDevice() {
        motion(0f)
        show(paper = true)
        compose.onNodeWithTag("paper").assertDoesNotExist()
        assertEquals("1", GodotCopy.text(RuntimeEnvironment.getApplication(), "reduced_motion"))
    }

    @Test
    fun paperFallsOnce() {
        show(paper = true)
        val (before, after) = pictures()
        assertNotEquals(before, after)
        assertEquals("", GodotCopy.text(RuntimeEnvironment.getApplication(), "reduced_motion"))
    }
}
