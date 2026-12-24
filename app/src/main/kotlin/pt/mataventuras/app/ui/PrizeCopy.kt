package pt.mataventuras.app.ui

import android.content.Context
import pt.mataventuras.app.R

/**
 * Goal and controls of a Godot prize, from the language pack.
 * A Compose prize has its own card text in `PrizeText`.
 */
fun Context.prizeGoal(scene: String): String = getString(prizeIds(scene).first)

/** Control sentence for [scene]. */
fun Context.prizeControls(scene: String): String = getString(prizeIds(scene).second)

/** Spoken introduction: let's play, the goal, then the controls. */
fun Context.prizeIntro(scene: String): String =
    getString(R.string.voice_lets_play) + " " + prizeGoal(scene) + " " + prizeControls(scene)

private fun prizeIds(scene: String): Pair<Int, Int> =
    PRIZES[scene.uppercase()] ?: (R.string.prize_goal_fallback to R.string.prize_controls_fallback)

private val PRIZES: Map<String, Pair<Int, Int>> =
    mapOf(
        "RUNNER" to (R.string.prize_goal_runner to R.string.prize_controls_runner),
        "CLIMB" to (R.string.prize_goal_climb to R.string.prize_controls_climb),
        "CHOMP" to (R.string.prize_goal_chomp to R.string.prize_controls_chomp),
        "INVADERS" to (R.string.prize_goal_invaders to R.string.prize_controls_invaders),
        "KART" to (R.string.prize_goal_kart to R.string.prize_controls_kart),
    )
