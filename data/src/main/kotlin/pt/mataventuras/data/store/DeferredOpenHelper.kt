package pt.mataventuras.data.store

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper

/**
 * Room asks for this during `build()`, on the main thread. [prepare] runs only on
 * the first real open, so no DAO call can get ahead of the migration. A failed
 * open discards the helper, so a retry reads the files and the key again.
 */
internal class DeferredOpenHelper(
    private val configuration: SupportSQLiteOpenHelper.Configuration,
    private val prepare: () -> SupportSQLiteOpenHelper.Factory,
) : SupportSQLiteOpenHelper {
    private var writeAheadLogging = false
    private var delegate: SupportSQLiteOpenHelper? = null

    override val databaseName: String? get() = configuration.name

    override val writableDatabase: SupportSQLiteDatabase get() = open()

    override val readableDatabase: SupportSQLiteDatabase get() = open()

    @Synchronized
    override fun setWriteAheadLoggingEnabled(enabled: Boolean) {
        writeAheadLogging = enabled
        delegate?.setWriteAheadLoggingEnabled(enabled)
    }

    @Synchronized
    override fun close() {
        delegate?.close()
        delegate = null
    }

    @Synchronized
    private fun open(): SupportSQLiteDatabase {
        val helper = delegate ?: create()
        return runCatching { helper.writableDatabase }
            .onFailure { close() }
            .getOrThrow()
    }

    private fun create(): SupportSQLiteOpenHelper =
        prepare().create(configuration).also {
            it.setWriteAheadLoggingEnabled(writeAheadLogging)
            delegate = it
        }
}
