package pt.mataventuras.app

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.mataventuras.app.speech.Speaker
import pt.mataventuras.app.ui.profile.ProfilesScreen
import pt.mataventuras.data.local.MatAventurasDatabase
import pt.mataventuras.data.repository.LocalRepository
import pt.mataventuras.data.store.RecordStore
import pt.mataventuras.data.store.StoreState

/** The database of release 0.10.0 still lists every child on the first screen. */
@RunWith(AndroidJUnit4::class)
class UpgradedRecordsTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<MatAventurasApp>()

    /** Keeps this run's databases apart from the ones the running app holds open. */
    private class Sandbox(
        base: Context,
        private val root: File,
    ) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this

        override fun getDatabasePath(name: String): File = File(root, File(name).name)
    }

    @Test
    fun theReleasedChildrenReachTheFirstScreen() {
        val root = app.cacheDir.resolve("upgrade")
        root.deleteRecursively()
        root.mkdirs()
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        for (name in listOf("mat_aventuras.db", "mat_aventuras.db-wal")) {
            assets.open("v4/$name").use { input -> File(root, name).outputStream().use(input::copyTo) }
        }
        val sandbox = Sandbox(app, root)
        val store = RecordStore.create(sandbox, encrypted = true) {}
        val database =
            store
                .attach(Room.databaseBuilder(sandbox, MatAventurasDatabase::class.java, store.databaseName))
                .build()
        val children =
            runBlocking {
                store.open(database)
                LocalRepository(database).observeProfiles().first()
            }
        assertEquals(StoreState.Ready, store.state.value)
        assertFalse(File(root, "mat_aventuras.db").exists())
        compose.setContent {
            ProfilesScreen(children, Silent, onPick = {}, onNew = {}, onParents = {})
        }
        for (name in listOf("Marisol Teste", "Tobias Teste")) {
            compose.onNodeWithText(name).performScrollTo().assertExists()
        }
        database.close()
        root.deleteRecursively()
    }

    private object Silent : Speaker {
        override fun say(text: String) = Unit

        override fun queue(text: String) = Unit

        override fun stop() = Unit
    }
}
