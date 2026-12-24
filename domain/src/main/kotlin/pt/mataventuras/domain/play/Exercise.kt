package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.text.Phrase

/**
 * One question. [skill] is what the parent report counts. [key] names the
 * content, so two exercises with the same game and key are the same question.
 */
data class Exercise(
    val skill: LearningModule,
    val game: GameType,
    val key: String,
    val prompt: Phrase,
    val play: Play,
    val scene: Scene = Scene.None,
    val spoken: Phrase = prompt,
) {
    /** Compared with the recent questions so that none comes back soon. */
    val fingerprint: String get() = "${game.name}/$key"
}
