package pt.mataventuras.data.store

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/** The file system calls the store depends on. Every failure throws. */
internal interface StorageOps {
    fun delete(file: File)

    /** Atomic rename that replaces [to]. */
    fun move(
        from: File,
        to: File,
    )

    fun write(
        file: File,
        text: String,
    )

    /** Forces one file, or one directory entry list, to storage. */
    fun sync(path: File)
}

internal object PosixOps : StorageOps {
    override fun delete(file: File) {
        Files.deleteIfExists(file.toPath())
    }

    override fun move(
        from: File,
        to: File,
    ) {
        Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE)
    }

    override fun write(
        file: File,
        text: String,
    ) {
        FileOutputStream(file).use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    // A read-only channel also works on a directory.
    override fun sync(path: File) {
        try {
            FileChannel.open(path.toPath(), StandardOpenOption.READ).use { it.force(true) }
        } catch (error: IOException) {
            if (!refusedByDirectory(path, error)) throw error
        }
    }

    /** A directory that rejects fsync with EINVAL has nothing to flush. Every other failure is one. */
    fun refusedByDirectory(
        path: File,
        error: IOException,
    ): Boolean {
        val message = error.message.orEmpty()
        return path.isDirectory && ("EINVAL" in message || "Invalid argument" in message)
    }
}
