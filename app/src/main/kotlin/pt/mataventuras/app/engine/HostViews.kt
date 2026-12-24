package pt.mataventuras.app.engine

import android.app.Activity
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.TextView
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import pt.mataventuras.app.ui.theme.DarkColours
import pt.mataventuras.app.ui.theme.LightColours

/**
 * The look of the plain views over an engine. The engine owns the window there,
 * so these views cannot be Compose, but they use the same colours.
 */
internal object HostViews {
    /** Colours for the time of day the device is set to. */
    fun colours(activity: Activity): ColorScheme {
        val night = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return if (night == Configuration.UI_MODE_NIGHT_YES) DarkColours else LightColours
    }

    /** [value] density-independent pixels, at least one. */
    fun dp(
        activity: Activity,
        value: Int,
    ): Int = (value * activity.resources.displayMetrics.density).toInt().coerceAtLeast(1)

    /** A filled shape with round corners. */
    fun round(
        activity: Activity,
        fill: Color,
        corner: Int,
    ): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill.toArgb())
            cornerRadius = dp(activity, corner).toFloat()
        }

    /** Centred text in the rounded face. */
    fun line(
        activity: Activity,
        size: Float,
        ink: Color,
        bold: Boolean = false,
    ): TextView =
        TextView(activity).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
            setTextColor(ink.toArgb())
            typeface = Typeface.create("sans-serif-rounded", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }

    /** A large round button. */
    fun button(
        activity: Activity,
        fill: Color,
        ink: Color,
    ): Button =
        Button(activity).apply {
            background =
                RippleDrawable(ColorStateList.valueOf(ink.copy(alpha = 0.3f).toArgb()), round(activity, fill, 32), null)
            minimumHeight = dp(activity, 64)
            minimumWidth = dp(activity, 200)
            isAllCaps = false
            setPadding(dp(activity, 32), 0, dp(activity, 32), 0)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setTextColor(ink.toArgb())
            typeface = Typeface.create("sans-serif-rounded", Typeface.BOLD)
        }
}
