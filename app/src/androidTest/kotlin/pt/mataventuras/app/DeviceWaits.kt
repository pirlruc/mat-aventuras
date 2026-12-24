package pt.mataventuras.app

import android.graphics.Bitmap
import android.os.SystemClock

private const val GRID = 48

/**
 * Asks [check] again until it holds or [limitMs] is over, and says if it did.
 * Use it for a check that takes its own time, such as a picture of the screen.
 */
internal fun within(
    limitMs: Long,
    check: () -> Boolean,
): Boolean {
    val end = SystemClock.elapsedRealtime() + limitMs
    do {
        if (check()) return true
    } while (SystemClock.elapsedRealtime() < end)
    return false
}

/** Colours in a grid over the picture. A boot page or a plain sky has only a few. */
internal fun Bitmap.colours(): Int =
    buildSet {
        for (row in 0 until GRID) {
            for (column in 0 until GRID) {
                add(getPixel(column * width / GRID, row * height / GRID))
            }
        }
    }.size
