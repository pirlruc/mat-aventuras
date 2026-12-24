package pt.mataventuras.data.store

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.runBlocking
import pt.mataventuras.data.local.MatAventurasDatabase
import pt.mataventuras.data.pin.KeyHome
import pt.mataventuras.data.repository.LocalRepository
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.Mascot

/** Stands for the process dying. */
internal class Death : Error("process death")

/** Throws after the [limit]th side effect. */
internal class Fuse(
    private val limit: Int = Int.MAX_VALUE,
) {
    private var count = 0

    fun tick() {
        count += 1
        if (count == limit) throw Death()
    }
}

internal class FusedOps(
    private val fuse: Fuse,
    private val real: StorageOps = PosixOps,
) : StorageOps {
    override fun delete(file: File) {
        val existed = file.exists()
        real.delete(file)
        if (existed) fuse.tick()
    }

    override fun move(
        from: File,
        to: File,
    ) {
        real.move(from, to)
        fuse.tick()
    }

    override fun write(
        file: File,
        text: String,
    ) {
        real.write(file, text)
        fuse.tick()
    }

    override fun sync(path: File) {
        real.sync(path)
        fuse.tick()
    }
}

/** The Keystore, which outlives a process. */
internal class FakeKeys(
    private val fuse: Fuse = Fuse(),
    val entries: MutableMap<String, SecretKey> = HashMap(),
) : KeyHome {
    var fault: Throwable? = null
    private var made = 0

    override fun exists(): Boolean {
        fault?.let { throw it }
        return "db" in entries
    }

    override fun existing(): SecretKey? = entries["db"]

    override fun create(): SecretKey {
        made += 1
        val key = SecretKeySpec(ByteArray(32) { (made + entries.hashCode() + it).toByte() }, "AES")
        entries["db"] = key
        fuse.tick()
        return key
    }

    override fun delete() {
        if (entries.remove("db") != null) fuse.tick()
    }
}

/**
 * Real SQLite in place of SQLCipher. The "key" is remembered in the header's
 * application_id, so it travels with the file through a rename.
 */
internal class FrameworkEngine(
    private val context: Context,
    private val fuse: Fuse = Fuse(),
) : CipherEngine {
    var factories = 0
    var factoryFault: Throwable? = null
    var tamper: (File) -> Unit = {}

    override fun export(
        plaintext: File,
        copy: File,
        key: ByteArray,
    ): Boolean {
        val blank =
            withDatabase(plaintext) {
                CopyChecks.settle(it)
                CopyChecks.isBlank(it)
            }
        if (blank) return false
        copy.writeBytes(byteArrayOf(1, 2, 3))
        fuse.tick()
        plaintext.copyTo(copy, overwrite = true)
        stamp(copy, key)
        tamper(copy)
        fuse.tick()
        return true
    }

    override fun matches(
        plaintext: File,
        copy: File,
        key: ByteArray,
    ): Boolean {
        if (stampOf(copy) != key.contentHashCode()) return false
        var version = 0
        val same =
            withDatabase(plaintext) { source ->
                CopyChecks.settle(source)
                version = source.version
                source.execSQL("ATTACH DATABASE ? AS ${CopyChecks.COPY}", arrayOf(copy.path))
                val result = CopyChecks.copyMatches(source)
                source.execSQL("DETACH DATABASE ${CopyChecks.COPY}")
                result
            }
        return same && withDatabase(copy) { CopyChecks.isSound(it, version) }
    }

    override fun factory(key: ByteArray): SupportSQLiteOpenHelper.Factory {
        factories += 1
        factoryFault?.let { throw it }
        return FrameworkSQLiteOpenHelperFactory()
    }

    private fun stamp(
        file: File,
        key: ByteArray,
    ) {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("PRAGMA application_id = ${key.contentHashCode()}")
        }
    }

    private fun stampOf(file: File): Int? =
        runCatching {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY, {}).use { database ->
                database.rawQuery("PRAGMA application_id", null).use {
                    it.moveToFirst()
                    it.getInt(0)
                }
            }
        }.getOrNull()

    private fun <T> withDatabase(
        file: File,
        block: (SupportSQLiteDatabase) -> T,
    ): T {
        val helper = openRaw(context, file)
        return try {
            block(helper.writableDatabase)
        } finally {
            helper.close()
        }
    }
}

/** A helper that opens [file] as it is, at whatever version it has. */
internal fun openRaw(
    context: Context,
    file: File,
): SupportSQLiteOpenHelper {
    val version =
        if (file.length() > 0) {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { it.version }
        } else {
            0
        }
    val callback =
        object : SupportSQLiteOpenHelper.Callback(version.coerceAtLeast(1)) {
            override fun onCreate(db: SupportSQLiteDatabase) = Unit

            override fun onUpgrade(
                db: SupportSQLiteDatabase,
                oldVersion: Int,
                newVersion: Int,
            ) = Unit

            // The framework helper stamps a version on an unversioned file. SQLCipher does not.
            override fun onOpen(db: SupportSQLiteDatabase) {
                if (version == 0) db.version = 0
            }
        }
    val configuration =
        SupportSQLiteOpenHelper.Configuration
            .builder(context)
            .name(file.path)
            .callback(callback)
            .build()
    return FrameworkSQLiteOpenHelperFactory().create(configuration)
}

/** A plaintext v4 database as release 0.10.0 leaves it, with invented names. */
internal fun seedPlaintext(context: Context) {
    val database =
        Room
            .databaseBuilder(context, MatAventurasDatabase::class.java, StoreFiles.PLAINTEXT_NAME)
            .allowMainThreadQueries()
            .build()
    runBlocking {
        val repository = LocalRepository(database) { 7L }
        val first = repository.createProfile("Marisol Teste", AgeBand.THREE_TO_FIVE, Mascot.SPEEDY_HEDGEHOG)
        repository.createProfile("Tobias Teste", AgeBand.SIX_TO_EIGHT, Mascot.PINK_PIGLET)
        repository.addPoints(first, 25, true)
        repository.awards.unlockBadge(first, "FIRST_STEPS")
    }
    database.close()
}

/** Every row of every table, for comparing before and after. */
internal fun dump(
    context: Context,
    file: File,
): List<String> {
    val helper = openRaw(context, file)
    val database = helper.writableDatabase
    val rows = ArrayList<String>()
    rows.add("version=${database.version}")
    for (table in listOf("profiles", "sessions", "badges", "avatars", "sqlite_sequence")) {
        database.query("SELECT * FROM $table ORDER BY 1, 2").use { cursor ->
            while (cursor.moveToNext()) {
                rows.add(table + (0 until cursor.columnCount).joinToString("|") { cursor.getString(it).orEmpty() })
            }
        }
    }
    helper.close()
    return rows
}

internal fun databaseDirectory(context: Context): File =
    checkNotNull(context.getDatabasePath(StoreFiles.PLAINTEXT_NAME).parentFile).also { it.mkdirs() }
