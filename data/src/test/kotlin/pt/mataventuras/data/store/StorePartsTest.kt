package pt.mataventuras.data.store

import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The deferred helper, the compare SQL, and the file calls. */
@RunWith(RobolectricTestRunner::class)
class StorePartsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val directory = context.cacheDir.resolve("parts")

    @Before
    fun clean() {
        directory.deleteRecursively()
        directory.mkdirs()
    }

    private class Recording(
        private val real: SupportSQLiteOpenHelper,
    ) : SupportSQLiteOpenHelper by real {
        var writeAheadLogging: Boolean? = null
        var closed = false

        override fun setWriteAheadLoggingEnabled(enabled: Boolean) {
            writeAheadLogging = enabled
        }

        override fun close() {
            closed = true
            real.close()
        }
    }

    private val configuration =
        SupportSQLiteOpenHelper.Configuration
            .builder(context)
            .name(null)
            .callback(
                object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit

                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int,
                    ) = Unit
                },
            ).build()

    @Test
    fun theHelperPreparesOnTheFirstOpenAndPassesTheLogFlagOn() {
        val made = ArrayList<Recording>()
        val helper =
            DeferredOpenHelper(configuration) {
                SupportSQLiteOpenHelper.Factory {
                    Recording(FrameworkSQLiteOpenHelperFactory().create(it)).also(made::add)
                }
            }
        assertNull(helper.databaseName)
        helper.close()
        helper.setWriteAheadLoggingEnabled(true)
        assertTrue(made.isEmpty())
        val database = helper.writableDatabase
        assertSame(database, helper.readableDatabase)
        assertEquals(1, made.size)
        assertEquals(true, made[0].writeAheadLogging)
        helper.setWriteAheadLoggingEnabled(false)
        assertEquals(false, made[0].writeAheadLogging)
        helper.close()
        assertTrue(made[0].closed)
    }

    @Test
    fun aFailedOpenIsPreparedAgain() {
        var attempts = 0
        val helper =
            DeferredOpenHelper(configuration) {
                attempts += 1
                check(attempts > 1) { "first attempt" }
                FrameworkSQLiteOpenHelperFactory()
            }
        assertThrows(IllegalStateException::class.java) { helper.writableDatabase }
        assertTrue(helper.writableDatabase.isOpen)
        assertEquals(2, attempts)
        helper.close()
    }

    @Test
    fun copiesMustMatchInSchemaVersionAndRows() {
        val source = database("source.db")
        source.execSQL("CREATE TABLE child (id INTEGER PRIMARY KEY, name TEXT)")
        source.execSQL("INSERT INTO child (name) VALUES ('Marisol Teste')")
        assertTrue(differsAfter(source) { })
        assertFalse(differsAfter(source) { it.execSQL("PRAGMA ${CopyChecks.COPY}.user_version = 9") })
        assertFalse(differsAfter(source) { it.execSQL("UPDATE ${CopyChecks.COPY}.child SET name = 'x'") })
        assertFalse(differsAfter(source) { it.execSQL("DELETE FROM ${CopyChecks.COPY}.child") })
        assertFalse(
            differsAfter(source) { it.execSQL("INSERT INTO ${CopyChecks.COPY}.child (name) VALUES ('extra')") },
        )
        assertFalse(differsAfter(source) { it.execSQL("CREATE TABLE ${CopyChecks.COPY}.other (id INTEGER)") })
    }

    @Test
    fun aCopyIsSoundOnlyAtTheSameVersion() {
        val copy = database("sound.db")
        assertTrue(CopyChecks.isSound(copy, copy.version))
        assertFalse(CopyChecks.isSound(copy, copy.version + 1))
    }

    @Test
    fun onlyAnUnusedFileIsBlank() {
        val source = database("blank.db")
        source.version = 0
        assertTrue(CopyChecks.isBlank(source))
        source.execSQL("CREATE TABLE child (id INTEGER)")
        assertFalse(CopyChecks.isBlank(source))
        source.version = 4
        assertFalse(CopyChecks.isBlank(source))
    }

    @Test
    fun settlingLeavesTheLogEmptyAndOff() {
        val source = database("wal.db")
        source.enableWriteAheadLogging()
        source.execSQL("CREATE TABLE child (id INTEGER)")
        source.execSQL("INSERT INTO child VALUES (1)")
        source.disableWriteAheadLogging()
        CopyChecks.settle(source)
        assertFalse(File(directory, "wal.db-wal").length() > 0)
    }

    /** Answers one statement with [answer], to stand for a database that reports trouble. */
    private class Answering(
        private val real: SupportSQLiteDatabase,
        private val sql: String,
        private val answer: String,
    ) : SupportSQLiteDatabase by real {
        override fun query(query: String): Cursor =
            if (query == sql) MatrixCursor(arrayOf("a")).apply { addRow(arrayOf(answer)) } else real.query(query)
    }

    @Test
    fun aBusyOrStillOpenLogStopsTheExport() {
        val source = database("busy.db")
        val busy = Answering(source, "PRAGMA wal_checkpoint(TRUNCATE)", "1")
        assertThrows(IllegalStateException::class.java) { CopyChecks.settle(busy) }
        val still = Answering(source, "PRAGMA journal_mode=DELETE", "wal")
        assertThrows(IllegalStateException::class.java) {
            CopyChecks.settle(Answering(still, "PRAGMA wal_checkpoint(TRUNCATE)", "0"))
        }
    }

    @Test
    fun aCopyThatFailsAnIntegrityCheckIsNotSound() {
        val copy = database("damaged.db")
        assertFalse(CopyChecks.isSound(Answering(copy, "PRAGMA cipher_integrity_check", "page 2"), copy.version))
        assertFalse(CopyChecks.isSound(Answering(copy, "PRAGMA quick_check", "row 1 missing"), copy.version))
    }

    @Test
    fun aDirectoryThatCannotBeCreatedFails() {
        val blocker = File(directory, "blocker").apply { writeText("a") }
        val files = StoreFiles(File(blocker, "databases"))
        assertThrows(IllegalStateException::class.java) { files.prepareDirectory() }
    }

    @Test
    fun aDirectoryThatRefusesAsInvalidCountsAsSynced() {
        val file = File(directory, "f").apply { writeText("a") }
        PosixOps.sync(file)
        PosixOps.sync(directory)
        assertThrows(IOException::class.java) { PosixOps.sync(File(directory, "missing")) }
        assertTrue(PosixOps.refusedByDirectory(directory, IOException("fsync failed: EINVAL")))
        assertTrue(PosixOps.refusedByDirectory(directory, IOException("Invalid argument")))
        assertFalse(PosixOps.refusedByDirectory(directory, IOException("EIO")))
        assertFalse(PosixOps.refusedByDirectory(directory, IOException()))
        assertFalse(PosixOps.refusedByDirectory(file, IOException("EINVAL")))
    }

    private val helpers = ArrayList<SupportSQLiteOpenHelper>()

    @After
    fun close() {
        helpers.forEach { it.close() }
    }

    private fun database(name: String): SupportSQLiteDatabase =
        openRaw(context, File(directory, name)).also(helpers::add).writableDatabase

    // True when the untouched-or-altered copy still matches.
    private fun differsAfter(
        source: SupportSQLiteDatabase,
        alter: (SupportSQLiteDatabase) -> Unit,
    ): Boolean {
        val copy = File(directory, "copy.db")
        copy.delete()
        File(directory, "source.db").copyTo(copy)
        source.execSQL("ATTACH DATABASE ? AS ${CopyChecks.COPY}", arrayOf(copy.path))
        alter(source)
        val same = CopyChecks.copyMatches(source)
        source.execSQL("DETACH DATABASE ${CopyChecks.COPY}")
        return same
    }
}
