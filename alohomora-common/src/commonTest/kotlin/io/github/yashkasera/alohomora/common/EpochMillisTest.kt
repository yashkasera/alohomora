package io.github.yashkasera.alohomora.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EpochMillisTest {
    @Test
    fun `a millisecond timestamp is recognised`() {
        assertEquals(1_796_816_069_608L, epochMillisOrNull("1796816069608"))
    }

    @Test
    fun `counters seconds and text are not`() {
        assertNull(epochMillisOrNull("2"))
        assertNull(epochMillisOrNull("1796816069"))
        assertNull(epochMillisOrNull("abc"))
    }
}
