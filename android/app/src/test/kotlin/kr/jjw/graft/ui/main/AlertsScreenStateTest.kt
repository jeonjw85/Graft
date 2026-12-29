package kr.jjw.graft.ui.main

import kr.jjw.graft.notifications.PostedNotification
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class AlertsScreenStateTest {
    private fun posted(index: Int) = PostedNotification(
        pkg = "com.example.$index",
        app = "App $index",
        title = "Title $index",
        text = "Text $index",
        postedAt = index.toLong(),
        key = "key-$index",
        priority = "normal",
    )

    @Test
    fun `recent alerts are limited to ten`() {
        val state = AlertsScreenRules.from(accessGranted = true, recent = (1..14).map(::posted))

        assertEquals(10, state.recent.size)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), state.recent.map { it.postedAt.toInt() })
    }

    @Test
    fun `denied access still lists what was forwarded before`() {
        val state = AlertsScreenRules.from(accessGranted = false, recent = listOf(posted(1)))

        assertFalse(state.accessGranted)
        assertEquals(1, state.recent.size)
    }

    @Test
    fun `an empty list stays empty`() {
        assertEquals(0, AlertsScreenRules.from(accessGranted = true, recent = emptyList()).recent.size)
    }

    @Test
    fun `chosen rows use launcher labels and keep apps that are not installed`() {
        val installed = listOf("com.example.b" to "Bravo", "com.example.a" to "Alpha")

        val rows = AlertsScreenRules.chosenRows(
            allowed = setOf("com.example.b", "com.example.a", "com.gone.app"),
            installed = installed,
        )

        assertEquals(
            listOf("Alpha", "Bravo", "com.gone.app"),
            rows.map { it.second },
        )
    }
}
