package io.github.yashkasera.alohomora.desktop.data.local

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

// A plain writeText interrupted mid-write left a truncated file that readers skip as corrupt, so
// the item vanished and the next save wrote a second copy beside the orphan.
internal fun File.writeTextAtomically(text: String) {
    parentFile?.mkdirs()
    val temp = File.createTempFile(".$name", ".tmp", parentFile)
    try {
        temp.writeText(text)
        try {
            Files.move(temp.toPath(), toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(temp.toPath(), toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        temp.delete()
    }
}
