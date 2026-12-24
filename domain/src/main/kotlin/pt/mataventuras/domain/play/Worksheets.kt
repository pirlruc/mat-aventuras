package pt.mataventuras.domain.play

import kotlin.random.Random
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.modulesFor

/** Questions to print and answer with a pencil. */
object Worksheets {
    /** Questions of [age], a few for each skill that works on paper. The same [seed] repeats the sheet. */
    fun build(
        age: AgeBand,
        seed: Long,
        language: PlayLanguage,
    ): List<Exercise> {
        val deal = Deal(Random(seed), age, LEVEL, language)
        return modulesFor(age).flatMap { skill ->
            deal
                .mix(GameCatalog.gamesFor(skill, age))
                .map { GameMaker.make(it, skill, deal) }
                .filter { it.printable }
                .take(EACH)
        }
    }

    /** True when the question needs no colours, drawings, or moving parts. */
    private val Exercise.printable: Boolean
        get() {
            val options = (play as? Play.Choice)?.options.orEmpty()
            val drawn =
                when (scene) {
                    is Scene.None -> emptyList()
                    is Scene.Big -> listOf(scene.face)
                    is Scene.Grid -> scene.cells.filterNotNull()
                    else -> return false
                }
            return options.isNotEmpty() &&
                (options + drawn).all { it is Face.Number || it is Face.Text || it is Face.Label }
        }

    private const val LEVEL = 1
    private const val EACH = 2
}
