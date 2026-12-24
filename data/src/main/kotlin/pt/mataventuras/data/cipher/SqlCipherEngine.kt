package pt.mataventuras.data.cipher

import android.database.sqlite.SQLiteDatabaseCorruptException
import androidx.sqlite.db.SupportSQLiteOpenHelper
import java.io.File
import net.zetetic.database.DatabaseErrorHandler
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SQLiteNotADatabaseException
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import pt.mataventuras.data.store.CipherEngine
import pt.mataventuras.data.store.CopyChecks

/**
 * SQLCipher calls only; the decisions live in `data.store`. The native library
 * cannot load under Robolectric, so instrumented tests cover this class.
 */
internal class SqlCipherEngine : CipherEngine {
    private val library: Unit by lazy { System.loadLibrary("sqlcipher") }

    override fun export(
        plaintext: File,
        copy: File,
        key: ByteArray,
    ): Boolean =
        open(plaintext, PLAIN).use { source ->
            CopyChecks.settle(source)
            val blank = CopyChecks.isBlank(source)
            if (!blank) {
                attached(source, copy, key) {
                    source.rawExecSQL("SELECT sqlcipher_export('${CopyChecks.COPY}')")
                    source.execSQL("PRAGMA ${CopyChecks.COPY}.user_version = ${source.version}")
                }
            }
            !blank
        }

    override fun matches(
        plaintext: File,
        copy: File,
        key: ByteArray,
    ): Boolean =
        try {
            var version = 0
            val same =
                open(plaintext, PLAIN).use { source ->
                    CopyChecks.settle(source)
                    version = source.version
                    attached(source, copy, key) { CopyChecks.copyMatches(source) }
                }
            same && open(copy, key).use { CopyChecks.isSound(it, version) }
        } catch (_: SQLiteNotADatabaseException) {
            false
        } catch (_: SQLiteDatabaseCorruptException) {
            false
        }

    override fun factory(key: ByteArray): SupportSQLiteOpenHelper.Factory {
        library
        return SupportOpenHelperFactory(key.copyOf())
    }

    // CREATE_IF_NECESSARY because ATTACH inherits the open flags. Callers check existence first.
    private fun open(
        file: File,
        key: ByteArray,
    ): SQLiteDatabase {
        library
        return SQLiteDatabase.openDatabase(
            file.path,
            key.copyOf(),
            null,
            SQLiteDatabase.CREATE_IF_NECESSARY,
            KeepFiles,
            null,
        )
    }

    // The path and key are bound arguments, so neither reaches SQL text or a log.
    private fun <T> attached(
        source: SQLiteDatabase,
        copy: File,
        key: ByteArray,
        block: () -> T,
    ): T {
        source.execSQL("ATTACH DATABASE ? AS ${CopyChecks.COPY} KEY ?", arrayOf(copy.path, key.copyOf()))
        val result = block()
        source.execSQL("DETACH DATABASE ${CopyChecks.COPY}")
        return result
    }

    /** The library's own handler also keeps files in codec builds; this says so. */
    private object KeepFiles : DatabaseErrorHandler {
        override fun onCorruption(
            db: SQLiteDatabase,
            exception: android.database.sqlite.SQLiteException,
        ) = Unit
    }

    private companion object {
        val PLAIN = ByteArray(0)
    }
}
