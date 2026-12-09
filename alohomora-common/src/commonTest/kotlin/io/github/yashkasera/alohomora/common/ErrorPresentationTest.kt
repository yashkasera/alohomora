package io.github.yashkasera.alohomora.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ErrorPresentationTest {

    private fun error(id: Long, reason: String = "IllegalStateException: boom", place: String = "A.kt", time: Long = id, viewed: Boolean = false, fatal: Boolean = false) =
        Error(id = id, reason = reason, place = place, time = time, isViewed = viewed, isFatal = fatal)

    @Test
    fun `repeats of one reason and place collapse into one group`() {
        val groups = listOf(
            error(3, time = 30),
            error(2, reason = "IOException: offline", time = 20),
            error(1, time = 10, viewed = true, fatal = true),
        ).groupedByCause()

        assertEquals(listOf(3L, 2L), groups.map { it.latest.id })
        assertEquals(2, groups.first().count)
        assertEquals(listOf(3L, 1L), groups.first().ids)
        assertFalse(groups.first().isViewed)
        assertTrue(groups.first().isFatal)
    }

    @Test
    fun `the same reason from another place stays separate`() {
        assertEquals(2, listOf(error(1, place = "A.kt"), error(2, place = "B.kt")).groupedByCause().size)
    }

    @Test
    fun `the message is the reason without its type`() {
        assertEquals("boom: again", error(1, reason = "IllegalStateException: boom: again").exceptionMessage())
        assertNull(error(1, reason = "IllegalStateException").exceptionMessage())
    }

    @Test
    fun `framework frames are told apart from app frames`() {
        val lines = """
            java.lang.IllegalStateException: boom
            	at com.example.Checkout.submit(Checkout.kt:31)
            	at androidx.compose.foundation.ClickableNode.onClick(Clickable.kt:9)
            	at 3 MyApp 0x1f kfun:kotlin.Throwable#<init>(){}
            Caused by: java.io.IOException: offline
            	... 4 more
        """.trimIndent().stackLines()

        assertEquals(
            listOf(
                StackLineKind.HEADER,
                StackLineKind.APP_FRAME,
                StackLineKind.FRAMEWORK_FRAME,
                StackLineKind.FRAMEWORK_FRAME,
                StackLineKind.HEADER,
                StackLineKind.OTHER,
            ),
            lines.map { it.kind },
        )
    }

    @Test
    fun `count labels agree with the number`() {
        assertEquals("1 trace", countLabel(1, "trace"))
        assertEquals("0 traces", countLabel(0, "trace"))
        assertEquals("3 entries", countLabel(3L, "entry", "entries"))
    }

    @Test
    fun `an error frame without isFatal decodes as handled`() {
        val decoded = DevToolsProtocol.json.decodeFromString(
            Error.serializer(),
            """{"id":1,"reason":"IllegalStateException: boom","time":5,"isViewed":false}""",
        )
        assertFalse(decoded.isFatal)
    }
}
