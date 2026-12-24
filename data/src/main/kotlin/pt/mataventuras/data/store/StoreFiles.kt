package pt.mataventuras.data.store

import java.io.File

/**
 * The store's files. All of them sit in the `databases/` directory, so one
 * directory fsync covers creations, renames, and deletions.
 */
internal class StoreFiles(
    val directory: File,
    private val ops: StorageOps = PosixOps,
) {
    /** The unencrypted database of releases up to 0.10.0. */
    val plaintext = File(directory, PLAINTEXT_NAME)

    /** The encrypted store. */
    val encrypted = File(directory, ENCRYPTED_NAME)

    /** An export in progress. Always disposable. */
    val temporary = File(directory, "$ENCRYPTED_NAME.tmp")

    /** The wrapped database key. */
    val keyRecord = File(directory, "mat_aventuras_enc.key")

    private val keyDraft = File(directory, "mat_aventuras_enc.key.tmp")

    /** Empty file meaning "this install has had a store". */
    val marker = File(directory, "mat_aventuras_enc.ready")

    fun prepareDirectory() {
        if (directory.isDirectory) return
        check(directory.mkdirs()) { "cannot create the database directory" }
        directory.parentFile?.let(ops::sync)
    }

    fun discardTemporary() {
        deleteDatabase(temporary)
    }

    /** Removes the journals beside [database], so they can never be replayed over a replacement. */
    fun deleteSidecars(database: File) {
        SIDECARS.forEach { suffix -> ops.delete(File(database.path + suffix)) }
    }

    /** Makes the finished [temporary] copy the encrypted store, durably. */
    fun publishTemporary() {
        ops.sync(temporary)
        deleteSidecars(encrypted)
        ops.move(temporary, encrypted)
        syncDirectory()
    }

    /** Sidecars go first, so a death in between leaves the complete main file. */
    fun deletePlaintext() {
        deleteDatabase(plaintext)
        syncDirectory()
    }

    fun deleteEncrypted() {
        discardTemporary()
        deleteDatabase(encrypted)
        syncDirectory()
    }

    fun writeMarker() {
        if (marker.exists()) return
        ops.write(marker, "")
        ops.sync(marker)
        syncDirectory()
    }

    fun deleteMarker() {
        ops.delete(marker)
        syncDirectory()
    }

    /** Write, fsync, rename, fsync the directory. */
    fun writeKeyRecord(text: String) {
        ops.write(keyDraft, text)
        ops.sync(keyDraft)
        ops.move(keyDraft, keyRecord)
        syncDirectory()
    }

    fun deleteKeyRecord() {
        ops.delete(keyDraft)
        ops.delete(keyRecord)
        syncDirectory()
    }

    private fun deleteDatabase(database: File) {
        deleteSidecars(database)
        ops.delete(database)
    }

    private fun syncDirectory() {
        ops.sync(directory)
    }

    companion object {
        const val PLAINTEXT_NAME: String = "mat_aventuras.db"
        const val ENCRYPTED_NAME: String = "mat_aventuras_enc.db"
        private val SIDECARS = listOf("-wal", "-shm", "-journal")
    }
}
