package pt.mataventuras.data.store

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import java.security.KeyStoreException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The decision table, the migration, and death after every side effect. */
@RunWith(RobolectricTestRunner::class)
class RecordMigratorTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val directory = databaseDirectory(context)
    private val keys = FakeKeys()
    private val files = StoreFiles(directory)

    @Before
    fun clean() {
        directory.listFiles()?.forEach { it.delete() }
        keys.entries.clear()
    }

    private fun migrator(
        fuse: Fuse = Fuse(),
        engine: FrameworkEngine = FrameworkEngine(context, fuse),
        keyFuse: FakeKeys = FakeKeys(fuse, keys.entries),
    ): RecordMigrator {
        val store = StoreFiles(directory, FusedOps(fuse))
        return RecordMigrator(store, StoreKeyVault(store, keyFuse), engine)
    }

    @Test
    fun theDecisionTable() {
        assertEquals(StorePlan.FRESH, StorePlan.of(encrypted = false, plaintext = false, marker = false))
        assertEquals(StorePlan.MISSING, StorePlan.of(encrypted = false, plaintext = false, marker = true))
        assertEquals(StorePlan.OPEN, StorePlan.of(encrypted = true, plaintext = false, marker = false))
        assertEquals(StorePlan.OPEN, StorePlan.of(encrypted = true, plaintext = false, marker = true))
        assertEquals(StorePlan.MIGRATE, StorePlan.of(encrypted = false, plaintext = true, marker = false))
        assertEquals(StorePlan.MIGRATE, StorePlan.of(encrypted = false, plaintext = true, marker = true))
        assertEquals(StorePlan.VERIFY, StorePlan.of(encrypted = true, plaintext = true, marker = false))
        assertEquals(StorePlan.VERIFY, StorePlan.of(encrypted = true, plaintext = true, marker = true))
    }

    @Test
    fun aNewInstallMakesOneKeyAndKeepsIt() {
        val first = migrator().prepare()
        assertArrayEquals(first, migrator().prepare())
        assertTrue(String(first).matches(Regex("x'[0-9a-f]{64}'")))
        assertFalse(files.marker.exists())
    }

    @Test
    fun migrationKeepsEveryRowAndRemovesThePlaintext() {
        seedPlaintext(context)
        val before = dump(context, files.plaintext)
        files.temporary.writeText("stale export")
        migrator().prepare()
        assertMigrated(before)
    }

    @Test
    fun deathAfterAnySideEffectLosesNothing() {
        assertEveryDeathRecovers { }
    }

    @Test
    fun deathThenKeyLossStillRebuildsFromThePlaintext() {
        assertEveryDeathRecovers {
            if (files.plaintext.exists()) {
                keys.entries.clear()
                files.keyRecord.delete()
            }
        }
    }

    private fun assertEveryDeathRecovers(between: () -> Unit) {
        var step = 0
        var died = true
        while (died) {
            step += 1
            clean()
            seedPlaintext(context)
            val before = dump(context, files.plaintext)
            died = runCatching { migrator(Fuse(step)).prepare() }.exceptionOrNull() is Death
            if (died) {
                between()
                migrator().prepare()
            }
            assertMigrated(before)
        }
        assertTrue("the fuse reached every step: $step", step > 12)
    }

    private fun assertMigrated(before: List<String>) {
        assertFalse(files.plaintext.exists())
        assertFalse(files.temporary.exists())
        assertTrue(files.marker.exists())
        assertEquals(before, dump(context, files.encrypted))
    }

    @Test
    fun aTransientKeystoreFaultDeletesNothing() {
        seedPlaintext(context)
        migrator().prepare()
        files.encrypted.copyTo(files.plaintext)
        val plain = files.plaintext.readBytes()
        val copy = files.encrypted.readBytes()
        val faulty = FakeKeys(entries = keys.entries).apply { fault = KeyStoreException("busy") }
        assertThrows(KeyStoreException::class.java) { migrator(keyFuse = faulty).prepare() }
        assertArrayEquals(plain, files.plaintext.readBytes())
        assertArrayEquals(copy, files.encrypted.readBytes())
    }

    @Test
    fun aCopyThatDiffersIsRebuiltFromThePlaintext() {
        seedPlaintext(context)
        val before = dump(context, files.plaintext)
        val key = migrator().let { StoreKeyVault(files, keys).loadOrCreate() }
        FrameworkEngine(context).export(files.plaintext, files.encrypted, key)
        SQLiteDatabase.openDatabase(files.encrypted.path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("UPDATE profiles SET points = 9999")
        }
        migrator().prepare()
        assertMigrated(before)
    }

    @Test
    fun aBadExportIsNotPublished() {
        seedPlaintext(context)
        val engine =
            FrameworkEngine(context).apply {
                tamper = { copy ->
                    SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READWRITE).use {
                        it.execSQL("DELETE FROM badges")
                    }
                }
            }
        assertThrows(IllegalStateException::class.java) { migrator(engine = engine).prepare() }
        assertTrue(files.plaintext.exists())
        assertFalse(files.encrypted.exists())
        assertFalse(files.marker.exists())
    }

    @Test
    fun aBlankPlaintextStartsFreshOnlyWhenNothingExisted() {
        files.plaintext.createNewFile()
        migrator().prepare()
        assertFalse(files.plaintext.exists())
        assertFalse(files.encrypted.exists())
        files.writeMarker()
        files.plaintext.createNewFile()
        assertThrows(StoreUnreadableException::class.java) { migrator().prepare() }
    }

    @Test
    fun aBlankPlaintextNeverReplacesAnEncryptedStore() {
        seedPlaintext(context)
        migrator().prepare()
        val copy = files.encrypted.readBytes()
        files.plaintext.createNewFile()
        migrator().prepare()
        assertFalse(files.plaintext.exists())
        assertArrayEquals(copy, files.encrypted.readBytes())
    }

    @Test
    fun aLostKeyWithoutPlaintextIsReportedAndKeepsTheFile() {
        seedPlaintext(context)
        migrator().prepare()
        val copy = files.encrypted.readBytes()
        keys.entries.clear()
        assertThrows(StoreKeyLostException::class.java) { migrator().prepare() }
        assertArrayEquals(copy, files.encrypted.readBytes())
    }

    @Test
    fun theDirectoryIsCreatedWhenMissing() {
        val nested = StoreFiles(context.cacheDir.resolve("missing/databases"))
        nested.prepareDirectory()
        assertTrue(nested.directory.isDirectory)
    }
}
