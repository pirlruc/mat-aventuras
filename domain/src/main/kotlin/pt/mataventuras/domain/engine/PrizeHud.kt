package pt.mataventuras.domain.engine

/**
 * Locale-neutral prize HUD shared by the Godot plugin and the Compose prizes.
 * Ages 3–5 see hearts. Ages 6–8 see a vidas count.
 */
object PrizeHud {
    /** One remaining life on the young HUD. */
    const val HEART: String = "♥"

    /**
     * Life line. [young] uses [HEART]s. The older line is a locale-neutral count.
     */
    fun livesLine(
        young: Boolean,
        current: Int,
        maximum: Int,
    ): String {
        if (young && current <= 0) return "·"
        if (young) return HEART.repeat(current.coerceAtLeast(0))
        return "$current/$maximum"
    }
}
