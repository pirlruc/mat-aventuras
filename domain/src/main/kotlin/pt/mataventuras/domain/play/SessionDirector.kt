package pt.mataventuras.domain.play

import kotlin.random.Random
import pt.mataventuras.domain.model.LearningModule

/** The last questions a child saw, oldest first. Shared by every category. */
class RecentQuestions(
    private val limit: Int = LIMIT,
) {
    private val seen = ArrayDeque<String>()

    /** True when [fingerprint] was asked within the last [limit] questions. */
    operator fun contains(fingerprint: String): Boolean = fingerprint in seen

    /** Remembers [fingerprint] as the newest question. */
    fun add(fingerprint: String) {
        seen.addLast(fingerprint)
        if (seen.size > limit) seen.removeFirst()
    }

    /** Default memory. */
    companion object {
        /** No question comes back within this many others. */
        const val LIMIT: Int = 20
    }
}

/**
 * Deals the questions of one lesson. Every game type of the category goes in a
 * bag once, so each is played before any comes back, and a type rests for
 * [REST] questions across the edge between two bags.
 */
class SessionDirector(
    category: PlayCategory,
    private val language: PlayLanguage,
    private val recent: RecentQuestions = RecentQuestions(),
    private val random: Random = Random.Default,
) {
    private val age = category.age
    private val games: Map<GameType, List<LearningModule>> = GameCatalog.gamesFor(category)
    private val bag = ArrayDeque<GameType>()
    private val resting = ArrayDeque<GameType>()
    private val dealt = mutableMapOf<LearningModule, Int>()

    /** The next question. [level] from 0 to 3 grows with the child's right answers. */
    fun next(level: Int = 0): Exercise {
        val game = nextGame()
        val skill = nextSkill(games.getValue(game))
        val deal = Deal(random, age, level.coerceIn(0, MAX_LEVEL), language)
        var exercise = GameMaker.make(game, skill, deal)
        var tries = 0
        while (exercise.fingerprint in recent && tries < TRIES) {
            exercise = GameMaker.make(game, skill, deal)
            tries += 1
        }
        recent.add(exercise.fingerprint)
        return exercise
    }

    private fun nextGame(): GameType {
        if (bag.isEmpty()) bag += games.keys.shuffled(random)
        val game = bag.first { it !in resting }
        bag.remove(game)
        resting.addLast(game)
        if (resting.size > REST) resting.removeFirst()
        return game
    }

    /** The skill dealt least so far, so that no skill of the category is left out. */
    private fun nextSkill(skills: List<LearningModule>): LearningModule {
        val skill = skills.shuffled(random).minBy { dealt[it] ?: 0 }
        dealt[skill] = (dealt[skill] ?: 0) + 1
        return skill
    }

    /** Level rules. */
    companion object {
        /** Level after [solved] questions, of which [helped] needed more than one try. */
        fun levelFor(
            solved: Int,
            helped: Int,
        ): Int = ((solved - 2 * helped) / STEP).coerceIn(0, MAX_LEVEL)

        private const val STEP: Int = 3
        private const val REST: Int = 3
        private const val MAX_LEVEL: Int = 3
        private const val TRIES: Int = 80
    }
}
