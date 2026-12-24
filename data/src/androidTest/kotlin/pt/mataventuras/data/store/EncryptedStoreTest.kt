package pt.mataventuras.data.store

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.KeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.mataventuras.data.cipher.SqlCipherEngine
import pt.mataventuras.data.local.MIGRATION_1_2
import pt.mataventuras.data.local.MIGRATION_2_3
import pt.mataventuras.data.local.MIGRATION_3_4
import pt.mataventuras.data.local.MatAventurasDatabase
import pt.mataventuras.data.pin.KeystoreKey
import pt.mataventuras.data.repository.LocalRepository
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.Mascot

/**
 * The real SQLCipher engine and Keystore. `v4/` holds the database and the hot
 * write-ahead log that a debug build of release 0.10.0 wrote, with invented names.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedStoreTest {
    @get:Rule
    val migrations =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            MatAventurasDatabase::class.java,
        )

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val directory: File =
        checkNotNull(context.getDatabasePath(StoreFiles.PLAINTEXT_NAME).parentFile)
    private val files = StoreFiles(directory)
    private val keys = KeystoreKey(StoreKeyVault.ALIAS)
    private val opened = ArrayList<MatAventurasDatabase>()

    private class Process(
        val store: RecordStore,
        val database: MatAventurasDatabase,
    ) {
        val repository = LocalRepository(database)

        fun open(): StoreState {
            runBlocking { store.open(database) }
            return store.state.value
        }
    }

    private fun process(): Process {
        val encryption = RecordStore.Encryption(files, keys, SqlCipherEngine())
        val store = RecordStore(encryption, {}, Dispatchers.IO)
        val database =
            store
                .attach(Room.databaseBuilder(context, MatAventurasDatabase::class.java, store.databaseName))
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
        opened.add(database)
        return Process(store, database)
    }

    @Before
    fun clean() {
        directory.mkdirs()
        directory.listFiles()?.forEach { it.delete() }
        keys.delete()
    }

    @After
    fun close() {
        opened.forEach { it.close() }
        opened.clear()
    }

    private fun installReleasedDatabase() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        for (name in listOf("mat_aventuras.db", "mat_aventuras.db-wal")) {
            assets.open("v4/$name").use { input ->
                File(directory, name).outputStream().use(input::copyTo)
            }
        }
    }

    private fun assertReleasedRows(app: Process) =
        runBlocking {
            assertEquals(StoreState.Ready, app.open())
            val first = checkNotNull(app.repository.getProfile(1))
            val second = checkNotNull(app.repository.getProfile(3))
            assertEquals("Marisol Teste" to 25, first.name to first.points)
            assertEquals("Tobias Teste" to 140, second.name to second.points)
            assertEquals(AgeBand.SIX_TO_EIGHT, second.ageGroup)
            assertEquals(Mascot.PINK_PIGLET, second.favouriteMascot)
            assertEquals(1, first.pace.completed)
            assertEquals(
                listOf(Triple(3L, 3, 1), Triple(3L, 8, 2), Triple(1L, 5, 0)),
                app.repository
                    .allSessions()
                    .sortedByDescending { it.startedAtEpochMs }
                    .map { Triple(it.profileId, it.hits, it.misses) },
            )
            assertEquals(setOf("FIRST_STEPS"), app.repository.awards.badgeCodes(1))
            assertEquals(setOf("STAR_COUNTER"), app.repository.awards.badgeCodes(3))
            assertEquals(setOf("STARTER"), app.repository.awards.avatarIds(1))
            assertEquals(setOf("STARTER", "BRONZE_FIXTURE"), app.repository.awards.avatarIds(3))
            // Ids 2 and 4 were deleted in 0.10.0 and must not come back.
            assertEquals(5L, app.repository.createProfile("Nova Teste", AgeBand.THREE_TO_FIVE, Mascot.HERO_PUP))
        }

    private fun assertNothingReadable() {
        assertFalse(files.plaintext.exists())
        assertFalse(File(files.plaintext.path + "-wal").exists())
        assertTrue(files.marker.exists())
        val header = files.encrypted.inputStream().use { it.readNBytesCompat(16) }
        assertFalse(String(header, Charsets.ISO_8859_1).startsWith("SQLite format 3"))
        for (file in checkNotNull(directory.listFiles())) {
            val text = String(file.readBytes(), Charsets.ISO_8859_1)
            for (name in listOf("Marisol", "Tobias", "Nova Teste", "STAR_COUNTER")) {
                assertFalse("$name is readable in ${file.name}", name in text)
            }
        }
    }

    private fun java.io.InputStream.readNBytesCompat(count: Int): ByteArray {
        val bytes = ByteArray(count)
        java.io.DataInputStream(this).readFully(bytes)
        return bytes
    }

    @Test
    fun theReleasedDatabaseWithAHotLogIsEncryptedWithEveryRow() {
        installReleasedDatabase()
        assertTrue("the rows are in the log", File(files.plaintext.path + "-wal").length() > 100_000)
        val app = process()
        assertReleasedRows(app)
        assertNothingReadable()
        app.database.close()
        val again = process()
        assertEquals(StoreState.Ready, again.open())
        assertEquals("Nova Teste", runBlocking { again.repository.getProfile(5) }?.name)
    }

    @Test
    fun neitherPlainSqliteNorAWrongKeyOpensTheStore() {
        installReleasedDatabase()
        process().also { assertEquals(StoreState.Ready, it.open()) }.database.close()
        assertThrows(Exception::class.java) {
            SQLiteDatabase.openDatabase(files.encrypted.path, null, SQLiteDatabase.OPEN_READONLY, {}).use {
                it.rawQuery("SELECT name FROM profiles", null).use { cursor -> cursor.moveToFirst() }
            }
        }
        val wrong = "x'${"0".repeat(64)}'".toByteArray()
        assertThrows(Exception::class.java) {
            net.zetetic.database.sqlcipher.SQLiteDatabase
                .openDatabase(
                    files.encrypted.path,
                    wrong,
                    null,
                    net.zetetic.database.sqlcipher.SQLiteDatabase.OPEN_READWRITE,
                    { _, _ -> },
                    null,
                ).use { it.query("SELECT name FROM profiles").use { cursor -> cursor.moveToFirst() } }
        }
        assertTrue(files.encrypted.exists())
    }

    @Test
    fun olderSchemasAreCopiedAsTheyAreAndThenMigratedByRoom() {
        for (version in 1..3) {
            close()
            clean()
            migrations.createDatabase(StoreFiles.PLAINTEXT_NAME, version).use { old ->
                val age = if (version == 1) "THREE_YEARS" else "THREE_TO_FIVE"
                old.execSQL(
                    "INSERT INTO profiles (name, ageGroup, mascotCode, avatarId, points, createdAtEpochMs" +
                        (if (version == 3) ", prizeLimitSeconds" else "") +
                        ") VALUES ('Marisol Teste', '$age', 'speedy_hedgehog', 'STARTER', 4, 1" +
                        (if (version == 3) ", 60" else "") + ")",
                )
            }
            val app = process()
            assertEquals("v$version", StoreState.Ready, app.open())
            val child = checkNotNull(runBlocking { app.repository.getProfile(1) })
            assertEquals("Marisol Teste" to 4, child.name to child.points)
            assertEquals(AgeBand.THREE_TO_FIVE, child.ageGroup)
            assertEquals(if (version == 3) 60 else 120, child.pace.limitSeconds)
            assertEquals(4, app.database.openHelper.writableDatabase.version)
            assertNothingReadable()
        }
    }

    /** Stands for the process dying. */
    private class Death : Error("process death")

    private class Fuse(
        private val limit: Int,
    ) {
        private var count = 0

        fun tick() {
            count += 1
            if (count == limit) throw Death()
        }
    }

    private fun dying(fuse: Fuse): RecordMigrator {
        val ops =
            object : StorageOps {
                override fun delete(file: File) {
                    val existed = file.exists()
                    PosixOps.delete(file)
                    if (existed) fuse.tick()
                }

                override fun move(
                    from: File,
                    to: File,
                ) {
                    PosixOps.move(from, to)
                    fuse.tick()
                }

                override fun write(
                    file: File,
                    text: String,
                ) {
                    PosixOps.write(file, text)
                    fuse.tick()
                }

                override fun sync(path: File) {
                    PosixOps.sync(path)
                    fuse.tick()
                }
            }
        val real = SqlCipherEngine()
        val engine =
            object : CipherEngine by real {
                override fun export(
                    plaintext: File,
                    copy: File,
                    key: ByteArray,
                ): Boolean = real.export(plaintext, copy, key).also { fuse.tick() }

                override fun matches(
                    plaintext: File,
                    copy: File,
                    key: ByteArray,
                ): Boolean = real.matches(plaintext, copy, key).also { fuse.tick() }
            }
        val store = StoreFiles(directory, ops)
        return RecordMigrator(store, StoreKeyVault(store, keys), engine)
    }

    @Test
    fun deathAfterAnySideEffectLosesNothingWithTheRealEngine() {
        var step = 0
        var died = true
        while (died) {
            step += 1
            close()
            clean()
            installReleasedDatabase()
            died = runCatching { dying(Fuse(step)).prepare() }.exceptionOrNull() is Death
            assertReleasedRows(process())
        }
        assertTrue("the fuse reached every step: $step", step > 12)
    }

    /** Both files present, as after a death between publishing the copy and deleting the plaintext. */
    private fun stopAfterPublishing() {
        installReleasedDatabase()
        val kept = File(context.cacheDir, "kept")
        kept.mkdirs()
        val names = listOf("mat_aventuras.db", "mat_aventuras.db-wal")
        names.forEach { File(directory, it).copyTo(File(kept, it), overwrite = true) }
        process().also { assertEquals(StoreState.Ready, it.open()) }.database.close()
        names.forEach { File(kept, it).copyTo(File(directory, it)) }
    }

    @Test
    fun aLostKeyBesideThePlaintextRebuildsTheCopy() {
        stopAfterPublishing()
        keys.delete()
        assertReleasedRows(process())
        assertNothingReadable()
    }

    @Test
    fun aDamagedCopyBesideThePlaintextIsRebuilt() {
        for (damage in listOf<(ByteArray) -> ByteArray>(
            { it.copyOf(100) },
            { it.copyOf(0) },
            { bytes -> ByteArray(bytes.size) { it.toByte() } },
            { bytes -> bytes.also { for (index in bytes.size / 2 until bytes.size / 2 + 64) bytes[index] = 0 } },
        )) {
            close()
            clean()
            stopAfterPublishing()
            files.encrypted.writeBytes(damage(files.encrypted.readBytes()))
            assertReleasedRows(process())
            assertNothingReadable()
        }
    }

    @Test
    fun aDeletedKeystoreAliasIsKeyLossAndLeavesTheFileAlone() {
        installReleasedDatabase()
        process().also { assertEquals(StoreState.Ready, it.open()) }.database.close()
        val before = files.encrypted.readBytes()
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(StoreKeyVault.ALIAS)
        val app = process()
        assertEquals(StoreState.Failed(StoreFailure.KEY_LOST), app.open())
        assertArrayEquals(before, files.encrypted.readBytes())
        runBlocking {
            app.store.erase(app.database)
            assertEquals(StoreState.Ready, app.store.state.value)
            assertEquals(emptyList<Any>(), app.repository.observeProfiles().first())
        }
    }

    @Test
    fun aDamagedStoreIsReportedAndKept() {
        installReleasedDatabase()
        process().also { assertEquals(StoreState.Ready, it.open()) }.database.close()
        val damaged = files.encrypted.readBytes()
        for (index in 0 until 4_096) damaged[index] = index.toByte()
        files.encrypted.writeBytes(damaged)
        assertEquals(StoreState.Failed(StoreFailure.UNREADABLE), process().open())
        assertArrayEquals(damaged, files.encrypted.readBytes())
    }

    @Test
    fun anEmptiedStoreIsNotAcceptedAsNew() {
        process().also { assertEquals(StoreState.Ready, it.open()) }.database.close()
        files.encrypted.writeBytes(ByteArray(0))
        assertEquals(StoreState.Failed(StoreFailure.UNREADABLE), process().open())
    }
}
