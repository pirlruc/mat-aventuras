package pt.mataventuras.app.ui.art

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import kotlin.random.Random

/** System animator scale. Zero means reduced motion. */
internal fun animatorDurationScale(resolver: ContentResolver): Float =
    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

/** True when the person asked the device for less motion. */
@Composable
internal fun isMotionReduced(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) { animatorDurationScale(resolver) == 0f }
}

/** One piece of paper. Places and speeds are shares of the screen. */
private class Scrap(
    random: Random,
) {
    val x = random.nextFloat()
    val start = random.nextFloat() * -0.6f
    val fall = 1.1f + random.nextFloat() * 0.7f
    val drift = (random.nextFloat() - 0.5f) * 0.25f
    val spin = random.nextFloat() * 720f
    val colour = PAINT_COLOURS.values.random(random)
}

/** Paper falling once over the screen. A device with reduced motion shows none. */
@Composable
internal fun Confetti(modifier: Modifier = Modifier) {
    if (isMotionReduced()) return
    val scraps = remember { Random(SEED).let { random -> List(SCRAPS) { Scrap(random) } } }
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(FALL_MS, easing = LinearEasing)) }
    Canvas(modifier.fillMaxSize()) {
        val side = size.minDimension * 0.03f
        scraps.forEach { scrap ->
            val at =
                Offset(
                    (scrap.x + scrap.drift * time.value) * size.width,
                    (scrap.start + scrap.fall * time.value) * size.height,
                )
            rotate(scrap.spin * time.value, at) {
                drawRect(scrap.colour, at - Offset(side / 2, side / 3), Size(side, side * 0.66f))
            }
        }
    }
}

private const val SEED = 7
private const val SCRAPS = 60
private const val FALL_MS = 2_600
