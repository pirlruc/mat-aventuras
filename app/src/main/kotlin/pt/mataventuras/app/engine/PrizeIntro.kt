package pt.mataventuras.app.engine

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import pt.mataventuras.app.DEBUG_WIN_TAG
import pt.mataventuras.app.R
import pt.mataventuras.app.debugInstantWin
import pt.mataventuras.app.speech.SpeechEngine
import pt.mataventuras.app.ui.prizeControls
import pt.mataventuras.app.ui.prizeGoal
import pt.mataventuras.app.ui.prizeIntro

/**
 * Spoken goal and controls. The play button removes the card. The game keeps loading underneath.
 */
internal object PrizeIntro {
    private const val ROOT: String = "prize-intro"
    private val sessions = HashMap<Activity, SpeechEngine>()

    /**
     * True while the Jogar card is covering this activity.
     */
    fun isHolding(activity: Activity): Boolean = sessions.containsKey(activity)

    /**
     * Stops the intro voice. Safe when [attach] never ran.
     */
    fun release(activity: Activity) {
        sessions.remove(activity)?.release()
    }

    /**
     * Shows the card on the window decor when this is a real device. [onPlay]
     * runs when the child starts. Robolectric skips the card and starts at once,
     * so unit tests can reach the canvas.
     */
    fun attach(
        activity: Activity,
        scene: String,
        embed: Boolean = GodotRuntime.shouldEmbed(),
        onPlay: () -> Unit = {},
        onDebugWin: (() -> Unit)? = null,
    ) {
        if (!embed) return onPlay()
        val decor = activity.window.decorView as ViewGroup
        if (decor.findViewWithTag<View>(ROOT) != null) return
        val speech = SpeechEngine(activity)
        sessions[activity] = speech
        val card =
            card(activity, scene) {
                onPlay()
                if (onDebugWin != null) showDebugWin(activity, onDebugWin)
            }
        card.addOnAttachStateChangeListener(releaseWhenDetached(activity))
        decor.addView(card)
        speech.say(activity.prizeIntro(scene))
    }

    private fun releaseWhenDetached(activity: Activity): View.OnAttachStateChangeListener =
        object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                view.tag = ROOT
            }

            override fun onViewDetachedFromWindow(view: View) {
                release(activity)
            }
        }

    private fun card(
        activity: Activity,
        scene: String,
        onPlay: () -> Unit,
    ): LinearLayout {
        val colours = HostViews.colours(activity)
        val space = HostViews.dp(activity, 24)
        val root =
            LinearLayout(activity).apply {
                tag = ROOT
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                background = HostViews.round(activity, colours.surface, 32)
                elevation = space.toFloat()
                setPadding(space, space, space, space)
                layoutParams =
                    FrameLayout
                        .LayoutParams(
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            Gravity.CENTER,
                        ).apply { setMargins(space, space, space, space) }
            }
        val goal = HostViews.line(activity, 26f, colours.onSurface, bold = true)
        val controls = HostViews.line(activity, 20f, colours.onSurfaceVariant)
        val play = HostViews.button(activity, colours.primary, colours.onPrimary)
        goal.text = activity.prizeGoal(scene)
        controls.text = activity.prizeControls(scene)
        controls.setPadding(0, space / 2, 0, space)
        play.text = activity.getString(R.string.godot_play)
        play.setOnClickListener {
            (root.parent as? ViewGroup)?.removeView(root)
            onPlay()
        }
        listOf(goal, controls, play).forEach { root.addView(it, wrapped()) }
        return root
    }

    private fun wrapped() =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )

    internal fun showDebugWin(
        activity: Activity,
        onWin: () -> Unit,
    ) {
        if (!debugInstantWin) return
        val decor = activity.window.decorView as ViewGroup
        if (decor.findViewWithTag<View>(DEBUG_WIN_TAG) != null) return
        val button =
            Button(activity).apply {
                text = DEBUG_WIN_TAG
                tag = DEBUG_WIN_TAG
                contentDescription = DEBUG_WIN_TAG
                accessibilityDelegate =
                    object : View.AccessibilityDelegate() {
                        override fun onInitializeAccessibilityNodeInfo(
                            host: View,
                            info: AccessibilityNodeInfo,
                        ) {
                            super.onInitializeAccessibilityNodeInfo(host, info)
                            info.viewIdResourceName = DEBUG_WIN_TAG
                        }
                    }
                setOnClickListener { onWin() }
            }
        decor.addView(
            button,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
            ),
        )
    }
}
