package pt.mataventuras.data.store

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The SQL around the export, against [SupportSQLiteDatabase] so that it runs on
 * real SQLite in unit tests. An attached copy is named [COPY].
 */
internal object CopyChecks {
    const val COPY: String = "encrypted"

    private const val QUOTE: String = "\""

    /** Moves every committed row into the main file, then leaves WAL mode. */
    fun settle(source: SupportSQLiteDatabase) {
        check(source.single("PRAGMA wal_checkpoint(TRUNCATE)") == "0") { "the write-ahead log is busy" }
        check(source.single("PRAGMA journal_mode=DELETE").equals("delete", ignoreCase = true)) {
            "the database stayed in WAL mode"
        }
    }

    /** Version 0 and nothing but Android's own table: a file that never held records. */
    fun isBlank(source: SupportSQLiteDatabase): Boolean =
        source.version == 0 &&
            source
                .strings("SELECT name FROM sqlite_master")
                .all { it == "android_metadata" || it.startsWith("sqlite_") }

    /** Schema, version, and every row of every table, compared both ways. */
    fun copyMatches(source: SupportSQLiteDatabase): Boolean =
        source.single("PRAGMA $COPY.user_version") == source.version.toString() &&
            sameRows(source) { "SELECT type, name, tbl_name, sql FROM $it.sqlite_master" } &&
            source
                .strings("SELECT name FROM main.sqlite_master WHERE type = 'table'")
                .all { table -> sameTable(source, table) }

    private fun sameTable(
        database: SupportSQLiteDatabase,
        table: String,
    ): Boolean {
        val name = table.replace(QUOTE, QUOTE + QUOTE)
        return sameRows(database) { schema -> """SELECT * FROM $schema."$name" """ }
    }

    /** The reopened copy passes both integrity checks and kept [version]. */
    fun isSound(
        copy: SupportSQLiteDatabase,
        version: Int,
    ): Boolean =
        copy.strings("PRAGMA cipher_integrity_check").isEmpty() &&
            copy.strings("PRAGMA quick_check") == listOf("ok") &&
            copy.version == version

    // Equal counts plus an empty difference in each direction.
    private fun sameRows(
        database: SupportSQLiteDatabase,
        select: (String) -> String,
    ): Boolean {
        val here = select("main")
        val there = select(COPY)
        return database.count(here) == database.count(there) &&
            database.count("$here EXCEPT $there") == 0L &&
            database.count("$there EXCEPT $here") == 0L
    }

    private fun SupportSQLiteDatabase.count(select: String): Long =
        query("SELECT COUNT(*) FROM ($select)").use { cursor ->
            check(cursor.moveToFirst()) { "no count" }
            cursor.getLong(0)
        }

    private fun SupportSQLiteDatabase.single(sql: String): String? = strings(sql).firstOrNull()

    private fun SupportSQLiteDatabase.strings(sql: String): List<String> = query(sql).use(::firstColumn)

    private fun firstColumn(cursor: Cursor): List<String> =
        buildList {
            while (cursor.moveToNext()) add(cursor.getString(0).orEmpty())
        }
}
