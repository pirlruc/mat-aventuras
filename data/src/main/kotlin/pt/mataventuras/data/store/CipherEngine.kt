package pt.mataventuras.data.store

import androidx.sqlite.db.SupportSQLiteOpenHelper
import java.io.File

/** The SQLCipher calls. The production class needs the native library. */
internal interface CipherEngine {
    /**
     * Writes an encrypted copy of [plaintext] to [copy]. Returns false, and writes
     * nothing, when [plaintext] has no schema at all.
     */
    fun export(
        plaintext: File,
        copy: File,
        key: ByteArray,
    ): Boolean

    /** True when [copy] opens with [key], is sound, and holds exactly what [plaintext] holds. */
    fun matches(
        plaintext: File,
        copy: File,
        key: ByteArray,
    ): Boolean

    /** Room's open helper for the encrypted store. */
    fun factory(key: ByteArray): SupportSQLiteOpenHelper.Factory
}
