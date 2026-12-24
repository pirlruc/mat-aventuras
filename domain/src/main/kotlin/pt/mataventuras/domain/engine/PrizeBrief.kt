package pt.mataventuras.domain.engine

/** Names the introduction of a prize. */
object PrizeBrief {
    /**
     * Compose runner is the number gate. Godot runner keeps the key `RUNNER`.
     */
    fun composeKey(name: String): String = if (name == "RUNNER") "RUNNER_GATE" else name
}
