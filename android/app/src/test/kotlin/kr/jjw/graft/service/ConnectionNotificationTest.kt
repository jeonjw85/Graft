package kr.jjw.graft.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ConnectionNotificationTest {
    @Test
    fun `connected is quiet`() {
        val state = ConnectionNotificationState.forNotice(ConnectionNotice.Connected("Galaxy S24"))

        assertTrue(state.ongoing)
        assertFalse(state.alertOnce)
    }

    @Test
    fun `transferring stays ongoing`() {
        val state = ConnectionNotificationState.forNotice(ConnectionNotice.Sending("Galaxy S24"))

        assertTrue(state.ongoing)
    }

    @Test
    fun `retrying keeps the link pinned`() {
        val state = ConnectionNotificationState.forNotice(ConnectionNotice.Reconnecting(8))

        assertTrue(state.ongoing)
    }

    @Test
    fun `disconnected is not ongoing, so the user can swipe it away`() {
        val state = ConnectionNotificationState.forNotice(ConnectionNotice.Disconnected)

        assertFalse(state.ongoing, "a stopped service must not pin a notification")
        assertTrue(state.alertOnce, "a quiet state should not re-alert")
    }

    @Test
    fun `every notice kind is covered`() {
        val notices = listOf(
            ConnectionNotice.Starting,
            ConnectionNotice.NotPaired,
            ConnectionNotice.Reconnecting(3),
            ConnectionNotice.FoundMac("192.168.0.2"),
            ConnectionNotice.Connected(null),
            ConnectionNotice.Connected("MacBook"),
            ConnectionNotice.Sending(null),
            ConnectionNotice.Sending("MacBook"),
            ConnectionNotice.Disconnected,
        )
        assertEquals(notices.size, notices.map { ConnectionNotificationState.forNotice(it) }.size)
    }
}
