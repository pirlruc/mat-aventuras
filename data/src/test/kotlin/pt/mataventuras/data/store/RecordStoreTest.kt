package pt.mataventuras.data.store

import android.content.Context
import android.database.sqlite.SQLiteDatabaseCorruptException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.IOException
import java.security.ProviderException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SQLiteNotADatabaseException
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import pt.mataventuras.data.local.MatAventurasDatabase
import pt.mataventuras.data.repository.LocalRepository
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.Mascot

/** Room through the deferred helper: states, the empty-store guard, and erase. */
@RunWith(RobolectricTestRunner::class)
class RecordStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val directory = databaseDirectory(context)
    private val files = StoreFiles(directory)
    private val keys = FakeKeys()
    private var profileClears = 0
    private val opened = ArrayList<MatAventurasDatabase>()

    private class Process(
        val store: RecordStore,
        val database: MatAventurasDatabase,
        val engine: FrameworkEngine,
    ) {
        val failure get() = (store.state.value as StoreState.Failed).failure

        fun open() = runBlocking { store.open(database) }

        fun erase() = runBlocking { store.erase(database) }

        fun names(): List<String> =
            runBlocking {
                LocalRepository(database).let { repository ->
                    listOf(1L, 2L, 3L).mapNotNull { repository.getProfile(it)?.name }
                }
            }
    }

    private fun process(fuse: Fuse = Fuse()): Process {
        val engine = FrameworkEngine(context, fuse)
        val storage = StoreFiles(directory, FusedOps(fuse))
        val encryption =
            RecordStore.Encryption(
                storage,
                FakeKeys(fuse, keys.entries).also { it.fault = keys.fault },
                engine,
            )
        val store = RecordStore(encryption, clear(fuse), Dispatchers.Unconfined)
        val database =
            store
                .attach(Room.databaseBuilder(context, MatAventurasDatabase::class.java, store.databaseName))
                .allowMainThreadQueries()
                .build()
        opened.add(database)
        return Process(store, database, engine)
    }

    private fun clear(fuse: Fuse): suspend () -> Unit =
        {
            profileClears += 1
            fuse.tick()
        }

    @Before
    fun clean() {
        directory.listFiles()?.forEach { it.delete() }
        keys.entries.clear()
        keys.fault = null
    }

    @After
    fun close() {
        opened.forEach { it.close() }
        opened.clear()
    }

    @Test
    fun buildDoesNotTouchTheFiles() {
        seedPlaintext(context)
        val app = process()
        assertEquals(StoreState.Opening, app.store.state.value)
        assertEquals(0, app.engine.factories)
        assertTrue(files.plaintext.exists())
        assertEquals(StoreFiles.ENCRYPTED_NAME, app.store.databaseName)
    }

    @Test
    fun aNewInstallOpensAndRemembersThatItExisted() {
        val app = process()
        app.open()
        assertEquals(StoreState.Ready, app.store.state.value)
        assertTrue(files.marker.exists())
        app.open()
        assertEquals(1, app.engine.factories)
        runBlocking { app.store.awaitReady() }
    }

    @Test
    fun aDaoCallAloneMigratesFirst() {
        seedPlaintext(context)
        assertEquals(listOf("Marisol Teste", "Tobias Teste"), process().names())
        assertFalse(files.plaintext.exists())
    }

    @Test
    fun aMissingStoreIsNeverRecreatedSilently() {
        files.writeMarker()
        val app = process()
        app.open()
        assertEquals(StoreFailure.UNREADABLE, app.failure)
        assertFalse(files.encrypted.exists())
    }

    @Test
    fun anEmptiedStoreIsNeverAcceptedAsNew() {
        files.writeMarker()
        keys.entries.clear()
        StoreKeyVault(files, keys).loadOrCreate()
        files.encrypted.createNewFile()
        val app = process()
        app.open()
        assertEquals(StoreFailure.UNREADABLE, app.failure)
        app.open()
        assertEquals(StoreFailure.UNREADABLE, app.failure)
    }

    @Test
    fun erasingStartsAnEmptyStoreWithANewKey() {
        seedPlaintext(context)
        process().open()
        val record = files.keyRecord.readText()
        keys.entries.clear()
        val app = process()
        app.open()
        assertEquals(StoreFailure.KEY_LOST, app.failure)
        app.erase()
        assertEquals(StoreState.Ready, app.store.state.value)
        assertEquals(emptyList<String>(), app.names())
        assertEquals(1, profileClears)
        assertFalse(record == files.keyRecord.readText())
        val next = process()
        next.open()
        assertEquals(StoreState.Ready, next.store.state.value)
    }

    @Test
    fun aRetryableFailureDeletesNothingAndOffersNoErase() {
        seedPlaintext(context)
        process().open()
        val copy = files.encrypted.readBytes()
        keys.fault = ProviderException("busy")
        val app = process()
        app.open()
        assertEquals(StoreFailure.RETRY, app.failure)
        app.erase()
        assertEquals(StoreFailure.RETRY, app.failure)
        assertEquals(0, profileClears)
        assertArrayEquals(copy, files.encrypted.readBytes())
    }

    @Test
    fun aFailedOpenIsRetriedOnTheSameRoomInstance() {
        val app = process()
        app.engine.factoryFault = UnsatisfiedLinkError("no sqlcipher")
        app.open()
        assertEquals(StoreFailure.RETRY, app.failure)
        app.engine.factoryFault = null
        app.open()
        assertEquals(StoreState.Ready, app.store.state.value)
    }

    @Test
    fun eraseDoesNothingWhileOpen() {
        seedPlaintext(context)
        val app = process()
        app.erase()
        app.open()
        app.erase()
        assertEquals(listOf("Marisol Teste", "Tobias Teste"), app.names())
        assertEquals(0, profileClears)
    }

    @Test
    fun anEraseInterruptedAnywhereCanBeRepeated() {
        var step = 0
        var interrupted = true
        while (interrupted) {
            step += 1
            clean()
            seedPlaintext(context)
            process().open()
            keys.entries.clear()
            val fuse = Fuse(step)
            val first = process(fuse)
            first.open()
            first.erase()
            interrupted = first.store.state.value != StoreState.Ready
            val again = process()
            again.open()
            if (again.store.state.value != StoreState.Ready) again.erase()
            assertEquals("step $step", StoreState.Ready, again.store.state.value)
            assertEquals("step $step", emptyList<String>(), again.names())
            close()
        }
        assertTrue("the fuse reached every step: $step", step > 6)
    }

    @Test
    fun aCancelledOpenStillFailsLoudly() {
        val app = process()
        app.engine.factoryFault = CancellationException("stop")
        assertThrows(CancellationException::class.java) { app.open() }
    }

    @Test
    fun failuresAreClassifiedByAnyCause() {
        assertEquals(StoreFailure.KEY_LOST, classify(IOException(StoreKeyLostException("gone"))))
        assertEquals(StoreFailure.UNREADABLE, classify(SQLiteDatabaseCorruptException("bad")))
        assertEquals(StoreFailure.UNREADABLE, classify(SQLiteNotADatabaseException("bad")))
        assertEquals(StoreFailure.UNREADABLE, classify(RuntimeException(StoreUnreadableException("gone"))))
        assertEquals(StoreFailure.RETRY, classify(IOException("disk full")))
        assertEquals(StoreFailure.RETRY, classify(OutOfMemoryError()))
        assertEquals(listOf(false, true, true), StoreFailure.entries.map { it.erasable })
    }

    @Test
    fun theUnencryptedStoreIsReadyFromTheStart() {
        val store = RecordStore.create(context, encrypted = false) { error("never") }
        assertEquals(StoreFiles.PLAINTEXT_NAME, store.databaseName)
        assertEquals(StoreState.Ready, store.state.value)
        val database = store.attach(Room.databaseBuilder(context, MatAventurasDatabase::class.java, "x.db")).build()
        opened.add(database)
        runBlocking {
            store.open(database)
            store.erase(database)
            store.awaitReady()
        }
    }

    @Test
    fun theDeviceStoreUsesTheNewFileName() {
        val store = RecordStore.create(context, encrypted = true) {}
        assertEquals(StoreFiles.ENCRYPTED_NAME, store.databaseName)
        assertEquals(StoreState.Opening, store.state.value)
    }

    @Test
    fun aProfileCreatedAfterMigrationDoesNotReuseAnId() {
        seedPlaintext(context)
        val app = process()
        val id =
            runBlocking {
                LocalRepository(app.database).createProfile("Nova Teste", AgeBand.THREE_TO_FIVE, Mascot.HERO_PUP)
            }
        assertEquals(3L, id)
    }
}
