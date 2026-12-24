package pt.mataventuras.domain.model

/**
 * Lesson friend. Codes are stable English ids; the app names and draws each one.
 */
enum class Mascot(
    val code: String,
    val primaryArgb: Long,
) {
    SPEEDY_HEDGEHOG("speedy_hedgehog", 0xFF1E88E5),
    HERO_PUP("hero_pup", 0xFFFFB300),
    PINK_PIGLET("pink_piglet", 0xFFEC407A),
    BRAVE_PLUMBER("brave_plumber", 0xFF43A047),
    MISCHIEVOUS_ALIEN("mischievous_alien", 0xFF7E57C2),
    ;

    companion object {
        /**
         * Resolves a persisted code. Unknown values fall back to [SPEEDY_HEDGEHOG].
         */
        fun fromCode(code: String): Mascot = entries.firstOrNull { it.code == code } ?: SPEEDY_HEDGEHOG
    }
}
