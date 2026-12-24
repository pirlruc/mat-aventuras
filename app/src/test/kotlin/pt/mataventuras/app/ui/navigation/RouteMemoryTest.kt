package pt.mataventuras.app.ui.navigation

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.app.ui.child
import pt.mataventuras.app.ui.container
import pt.mataventuras.app.ui.lesson.LessonState
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.play.PlayCategory
import pt.mataventuras.domain.play.PlayLanguage

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = MatAventurasApp::class, sdk = [34])
class RouteMemoryTest {
    @Before
    fun runMainAtOnce() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun clear() {
        Dispatchers.resetMain()
        container().database.clearAllTables()
    }

    private fun RouteMemory.lesson(
        child: ChildProfile,
        category: PlayCategory,
    ): LessonState = lesson(container(), child, category, PlayLanguage.PT_PT)

    @Test
    fun everyScreenComesBackAfterTheProcessEnds() {
        val screens =
            listOf(Destination.Profiles, Destination.NewProfile, Destination.Home, Destination.Rewards) +
                Destination.Parents + PlayCategory.entries.map { Destination.Lesson(it) }
        screens.forEach { screen ->
            val saved = SavedStateHandle()
            RouteMemory(saved).remember(screen, 7)
            assertEquals(screen, RouteMemory(saved).destination())
            assertEquals(7L, RouteMemory(saved).profileId())
        }
    }

    @Test
    fun aFirstStartAndAnUnknownScreenOpenTheChildren() {
        assertEquals(Destination.Profiles, RouteMemory(SavedStateHandle()).destination())
        assertEquals(0L, RouteMemory(SavedStateHandle()).profileId())
        assertEquals(Destination.Profiles, RouteMemory.destinationOf("module", ""))
        assertEquals(
            "a lesson from an older version opens home",
            Destination.Home,
            RouteMemory.destinationOf("lesson", "ADD"),
        )
    }

    @Test
    fun aRotationKeepsTheLessonAndLeavingEndsIt() {
        val child = child()
        val memory = RouteMemory(SavedStateHandle())
        val (first, second) = PlayCategory.forAge(child.ageGroup)
        val lesson = memory.lesson(child, first)
        assertSame(lesson, memory.lesson(child, first))
        assertNotSame(lesson, memory.lesson(child, second))
        val running = memory.lesson(child, second)
        runBlocking { memory.endLesson() }
        assertNotSame(running, memory.lesson(child, second))
        runBlocking {
            memory.endLesson()
            memory.endLesson()
        }
        memory.prizeBack()
    }

    @Test
    fun aNewLessonDoesNotBeginWithTheLastQuestion() {
        val child = child()
        val memory = RouteMemory(SavedStateHandle())
        val category = PlayCategory.forAge(child.ageGroup).first()
        val questions =
            List(10) {
                memory
                    .lesson(child, category)
                    .exercise.fingerprint
                    .also { runBlocking { memory.endLesson() } }
            }
        assertEquals(questions.size, questions.toSet().size)
    }
}
