package pt.mataventuras.app

import android.app.Activity
import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import pt.mataventuras.app.engine.EngineLauncher
import pt.mataventuras.app.ui.child
import pt.mataventuras.app.ui.container
import pt.mataventuras.app.ui.lesson.RewardRecorder
import pt.mataventuras.domain.engine.EnginePluginContract
import pt.mataventuras.domain.progress.AvatarCode

@RunWith(RobolectricTestRunner::class)
@Config(application = MatAventurasApp::class, sdk = [34], qualifiers = "pt-rPT")
class MainActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val finished = Intent().putExtra(EngineLauncher.RESULT_FINISHED, true)

    @After
    fun clear() = container().database.clearAllTables()

    @Test
    fun aRestartOpensThePrizeAgainAndAnUnknownOneDoesNot() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val restart = EngineLauncher.restartResultIntent(EnginePluginContract.PLUGIN_RUNNER_CLASS, "hero_pup", "Ana")
        activity.onEngineResult(Activity.RESULT_OK, restart)
        assertEquals(
            EnginePluginContract.PLUGIN_RUNNER_CLASS,
            shadowOf(activity).nextStartedActivity.component?.className,
        )
        activity.onEngineResult(
            Activity.RESULT_OK,
            Intent()
                .putExtra(EngineLauncher.RESULT_RESTART, true)
                .putExtra(EngineLauncher.EXTRA_ENGINE_CLASS, "pt.mataventuras.app.MainActivity"),
        )
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().stop().destroy()
    }

    @Test
    fun aResultAfterTheScreenIsGoneChangesNothing() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.onEngineResult(Activity.RESULT_CANCELED, null)
        activity.onEngineResult(Activity.RESULT_CANCELED, Intent())
        activity.finish()
        activity.onEngineResult(Activity.RESULT_OK, finished)
        controller.pause().stop().destroy()
        activity.onEngineResult(Activity.RESULT_OK, finished)
    }

    @Test
    fun aScreenThatNeverStartedCanStop() {
        Robolectric.buildActivity(MainActivity::class.java).destroy()
    }

    @Test
    fun onlyAFinishedPrizeGivesPoints() =
        runBlocking {
            val child = child()
            val repository = container().repository
            container().lastProfile.clear()
            RewardRecorder.apply(container(), finished = true)
            assertEquals(0, repository.getProfile(child.id)?.points)
            container().lastProfile.save(child.id)
            repository.addPoints(child.id, 40)
            RewardRecorder.apply(container(), finished = false)
            assertEquals(40, repository.getProfile(child.id)?.points)
            RewardRecorder.apply(container(), finished = true)
            assertEquals(55, repository.getProfile(child.id)?.points)
            assertTrue(AvatarCode.RUNNER.name in repository.awards.avatarIds(child.id))
            repository.deleteProfile(child.id)
            RewardRecorder.apply(container(), finished = true)
            assertNull(repository.getProfile(child.id))
        }

    @Test
    fun aFinishedPrizeShowsTheWinCard() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        controller.get().onEngineResult(Activity.RESULT_OK, finished)
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("win-card").fetchSemanticsNodes().isNotEmpty() }
        controller.pause().stop().destroy()
    }
}
