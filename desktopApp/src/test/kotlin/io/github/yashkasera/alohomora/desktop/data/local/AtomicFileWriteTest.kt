package io.github.yashkasera.alohomora.desktop.data.local

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class AtomicFileWriteTest {

    @Test
    fun `replaces the content and leaves no temp file beside it`() {
        val dir = createTempDirectory("atomic").toFile()
        try {
            val target = dir.resolve("nested/set.json")
            target.writeTextAtomically("first")
            target.writeTextAtomically("second")
            assertEquals("second", target.readText())
            assertEquals(listOf("set.json"), target.parentFile.list()!!.toList())
        } finally {
            dir.deleteRecursively()
        }
    }
}
