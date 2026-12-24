package pt.mataventuras.app.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.app.ui.home.HomeActions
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

    /** The ways the screens lead to. They are made once, so a screen is not drawn again for them. */
    val toHome: () -> Unit = ::home
    val toProfiles: () -> Unit = { go(Destination.Profiles) }
    val toNewProfile: () -> Unit = { go(Destination.NewProfile) }
    val toParents: () -> Unit = { go(Destination.Parents) }
    val toChild: (ChildProfile) -> Unit = ::open
    val toFirstLesson: (NewChild) -> Unit = ::create
    val homeActions =
        HomeActions(
            onCategory = { go(Destination.Lesson(it)) },
            onRewards = { go(Destination.Rewards) },
            onParents = toParents,
            onSwitch = toProfiles,
        )

    fun go(destination: Destination) {
        // Nobody is playing on the list of children, so the parents' area leads back to it.
        if (destination == Destination.Profiles) child = null
        at = destination
        memory.remember(destination, child?.id ?: 0L)
    }

    /** Loads the stored child now and whenever a prize changes it, and goes on with the lesson after each prize. */
    suspend fun follow(prizes: PrizeResults): Unit =
        coroutineScope {
            launch { snapshotFlow { prizes.closed }.drop(1).collect { memory.prizeBack() } }
            reload()
            container.profileTouches.collect { reload() }
        }

    /** Loads the stored child again. Without one there is nothing to show but the list of children. */
    private suspend fun reload() {
        child = container.repository.getProfile(memory.profileId())
        if (child == null && at != Destination.NewProfile && at != Destination.Parents) go(Destination.Profiles)
    }

    fun open(profile: ChildProfile) {
        child = profile
        go(Destination.Home)
        scope.launch { container.lastProfile.save(profile.id) }
    }

    private fun create(new: NewChild) {
        scope.launch {
            val id = container.repository.createProfile(ChildName.sanitize(new.name, new.friend), new.age, new.mascot)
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
