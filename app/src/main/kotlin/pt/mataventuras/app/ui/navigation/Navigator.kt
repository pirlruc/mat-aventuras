package pt.mataventuras.app.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.app.ui.profile.NewChild
import pt.mataventuras.domain.model.ChildName
import pt.mataventuras.domain.model.ChildProfile

/** The open child and screen, and the ways from one to another. */
internal class Navigator(
    private val container: AppContainer,
    private val memory: RouteMemory,
    private val scope: CoroutineScope,
) {
    var at by mutableStateOf(memory.destination())
        private set
    var child by mutableStateOf<ChildProfile?>(null)
        private set

    fun go(destination: Destination) {
        // Nobody is playing on the list of children, so the parents' area leads back to it.
        if (destination == Destination.Profiles) child = null
        at = destination
        memory.remember(destination, child?.id ?: 0L)
    }

    /** Loads the stored child again. Without one there is nothing to show but the list of children. */
    suspend fun reload() {
        child = container.repository.getProfile(memory.profileId())
        if (child == null && at != Destination.NewProfile && at != Destination.Parents) go(Destination.Profiles)
    }

    fun open(profile: ChildProfile) {
        child = profile
        go(Destination.Home)
        scope.launch { container.lastProfile.save(profile.id) }
    }

    fun create(
        new: NewChild,
        fallback: String,
    ) {
        scope.launch {
            val id = container.repository.createProfile(ChildName.sanitize(new.name, fallback), new.age, new.mascot)
            container.repository.getProfile(id)?.let(::open)
        }
    }

    fun home() {
        scope.launch {
            memory.endLesson()
            reload()
            go(if (child == null) Destination.Profiles else Destination.Home)
        }
    }
}
