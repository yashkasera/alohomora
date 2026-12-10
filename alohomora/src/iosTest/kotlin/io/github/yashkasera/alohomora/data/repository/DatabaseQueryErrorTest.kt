package io.github.yashkasera.alohomora.data.repository

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory

@OptIn(ExperimentalForeignApi::class)
class DatabaseQueryErrorTest {

    private val path = NSTemporaryDirectory() + "alohomora_query_error_test.db"
    private val accessor = PlatformDatabaseAccessor()

    @BeforeTest
    fun setUp() {
        NSFileManager.defaultManager.removeItemAtPath(path, null)
        BundledSQLiteDriver().open(path).apply {
            execSQL("CREATE TABLE posts (id INTEGER PRIMARY KEY, title TEXT)")
            execSQL("INSERT INTO posts (title) VALUES ('hello')")
            close()
        }
    }

    @AfterTest
    fun tearDown() {
        NSFileManager.defaultManager.removeItemAtPath(path, null)
    }

    @Test
    fun `a bad query reports what SQLite said`() = runTest {
        val result = accessor.executeQuery(path, "SELECT * FROM nope")

        assertFalse(result.success)
        assertTrue(
            result.errorMessage.orEmpty().contains("no such table"),
            "was: ${result.errorMessage}",
        )
    }

    @Test
    fun `a valid query still returns its rows`() = runTest {
        val result = accessor.executeQuery(path, "SELECT title FROM posts")

        assertTrue(result.success)
        assertEquals(listOf(mapOf("title" to "hello")), result.data.rows)
    }
}
