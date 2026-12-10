package io.github.yashkasera.alohomora.desktop.presentation.viewmodel

import kotlin.test.Test
import kotlin.test.assertEquals

class NaturalCompareTest {

    private fun sorted(vararg names: String) = names.sortedWith(::naturalCompare)

    @Test
    fun `numbers inside names sort by value`() {
        assertEquals(
            listOf("screen_1", "screen_2", "screen_10", "screen_100"),
            sorted("screen_10", "screen_2", "screen_100", "screen_1"),
        )
    }

    @Test
    fun `leading zeros and plain text still order sensibly`() {
        assertEquals(listOf("a", "a_7", "a_08", "b"), sorted("b", "a_08", "a", "a_7"))
        assertEquals(listOf("button_click", "screen_view"), sorted("screen_view", "button_click"))
    }
}
