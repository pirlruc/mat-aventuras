package pt.mataventuras.app.ui

import androidx.test.core.app.ApplicationProvider
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.app.speech.Speaker
import pt.mataventuras.app.ui.lesson.LessonLedger
import pt.mataventuras.app.ui.lesson.LessonState
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.domain.play.GameType
import pt.mataventuras.domain.play.PlayCategory
import pt.mataventuras.domain.play.PlayLanguage
import pt.mataventuras.domain.play.SessionDirector

/** Keeps what the screens say. */
class SpokenLines : Speaker {
    val lines = mutableListOf<String>()
    var stops = 0

    override fun say(text: String) {
        lines += text
    }

    override fun queue(text: String) {
        lines += text
    }

    override fun stop() {
        stops += 1
    }
}

/** The parts of the app, after its start-up work. That work reads the PIN once and would take a planted failure. */
internal fun container(): AppContainer {
    val app = ApplicationProvider.getApplicationContext<MatAventurasApp>()
    runBlocking { app.startUp.children.forEach { it.join() } }
    return app.container
}

/** A stored child. */
internal fun child(
    name: String = "Ana",
    age: AgeBand = AgeBand.THREE_TO_FIVE,
    mascot: Mascot = Mascot.HERO_PUP,
    container: AppContainer = container(),
): ChildProfile =
    runBlocking {
        requireNotNull(container.repository.getProfile(container.repository.createProfile(name, age, mascot)))
    }

/** A lesson whose questions only depend on [seed]. */
internal fun lesson(
    child: ChildProfile,
    category: PlayCategory = PlayCategory.forAge(child.ageGroup).first(),
    seed: Int = 1,
    language: PlayLanguage = PlayLanguage.PT_PT,
    scope: CoroutineScope = CoroutineScope(Dispatchers.Unconfined),
): LessonState =
    LessonState(
        SessionDirector(category, language, random = Random(seed)),
        LessonLedger(container(), child),
        child.pace,
        scope,
    )

/** A lesson that starts with a question of type [game]. */
internal fun lessonWith(
    child: ChildProfile,
    game: GameType,
): LessonState =
    PlayCategory.forAge(child.ageGroup).firstNotNullOf { category ->
        (1..200).firstNotNullOfOrNull { seed -> lesson(child, category, seed).takeIf { it.exercise.game == game } }
    }
