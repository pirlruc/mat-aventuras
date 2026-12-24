package pt.mataventuras.app.ui.navigation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.app.ui.lesson.LessonLedger
import pt.mataventuras.app.ui.lesson.LessonState
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.play.PlayCategory
import pt.mataventuras.domain.play.PlayLanguage
import pt.mataventuras.domain.play.RecentQuestions
import pt.mataventuras.domain.play.SessionDirector

/** A screen of the app. */
internal sealed interface Destination {
    /** Who is playing. */
    data object Profiles : Destination

    /** A child who is not on the device yet. */
    data object NewProfile : Destination

    /** The five categories. */
    data object Home : Destination

    /** Questions of one category. */
    data class Lesson(
        val category: PlayCategory,
    ) : Destination

    /** Badges and avatars. */
    data object Rewards : Destination

    /** The parents' area. */
    data object Parents : Destination
}

/**
 * Where the child is. The route and the profile survive the end of the process;
 * the lesson survives a rotation.
 */
internal class RouteMemory(
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val recent = mutableMapOf<Long, RecentQuestions>()
    private var lesson: Pair<Pair<Long, PlayCategory>, LessonState>? = null

    /** The screen to open. */
    fun destination(): Destination = destinationOf(saved[ROUTE] ?: "", saved[CATEGORY] ?: "")

    /** The open profile, or zero. */
    fun profileId(): Long = saved[PROFILE] ?: 0L

    /** Stores where the child is. */
    fun remember(
        destination: Destination,
        profileId: Long,
    ) {
        saved[ROUTE] = routeOf(destination)
        saved[PROFILE] = profileId
        saved[CATEGORY] = (destination as? Destination.Lesson)?.category?.name ?: ""
    }

    /** The running lesson of [category], or a new one. */
    fun lesson(
        container: AppContainer,
        profile: ChildProfile,
        category: PlayCategory,
        language: PlayLanguage,
    ): LessonState {
        val key = profile.id to category
        lesson?.takeIf { it.first == key }?.let { return it.second }
        val questions = recent.getOrPut(profile.id) { RecentQuestions() }
        val director = SessionDirector(category, language, questions)
        val started = LessonState(director, LessonLedger(container, profile), profile.pace, viewModelScope)
        lesson = key to started
        return started
    }

    /** The prize over the running lesson has closed. */
    fun prizeBack() {
        lesson?.second?.prizeBack()
    }

    /** Ends the running lesson and stores what it earned. */
    suspend fun endLesson() {
        val ended = lesson?.second ?: return
        lesson = null
        viewModelScope.launch { ended.close() }.join()
    }

    /** Names in the handle. */
    internal companion object {
        const val ROUTE: String = "route"
        const val PROFILE: String = "profileId"
        const val CATEGORY: String = "category"

        /** Screen for a stored [route]. An unknown category opens home. */
        fun destinationOf(
            route: String,
            category: String,
        ): Destination =
            when (route) {
                "home" -> Destination.Home
                "lesson" ->
                    PlayCategory.entries.firstOrNull { it.name == category }?.let { Destination.Lesson(it) }
                        ?: Destination.Home
                "rewards" -> Destination.Rewards
                "parents" -> Destination.Parents
                "new" -> Destination.NewProfile
                else -> Destination.Profiles
            }

        /** Name stored for [destination]. */
        fun routeOf(destination: Destination): String =
            when (destination) {
                Destination.Profiles -> "profiles"
                Destination.NewProfile -> "new"
                Destination.Home -> "home"
                is Destination.Lesson -> "lesson"
                Destination.Rewards -> "rewards"
                Destination.Parents -> "parents"
            }
    }
}
