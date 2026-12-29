package kr.jjw.graft.service

import kr.jjw.graft.core.Envelope
import kr.jjw.graft.core.TransferDirection
import kr.jjw.graft.core.transport.ConnectionEvent
import kr.jjw.graft.core.transport.TransportCloseReason
import kr.jjw.graft.files.TransferProgress
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ConnectionRepositoryTest {
    @BeforeEach
    fun reset() {
        ConnectionRepository.reset()
    }

    @Test
    fun `progress is published as a snapshot, not a live map`() {
        val live = mutableMapOf(
            1u to TransferProgress("a.bin", 0, 10, TransferDirection.receive)
        )
        ConnectionRepository.onTransferProgress(live)

        live[1u] = live.getValue(1u).copy(confirmed = 5)

        assertEquals(0, ConnectionRepository.state.value.transfers.getValue(1u).confirmed)
    }

    @Test
    fun `sending the clipboard does not overwrite what was received`() {
        ConnectionRepository.onClipboardReceived("from mac")

        ConnectionRepository.onSubmitClipboard("from phone")

        assertEquals("from mac", ConnectionRepository.state.value.lastClipboard)
        assertEquals("from phone", ConnectionRepository.state.value.lastSentClipboard)
    }

    @Test
    fun `clearing recent notifications keeps the queue`() {
        ConnectionRepository.onNotification(
            kr.jjw.graft.notifications.PostedNotification(
                pkg = "com.example",
                app = "Example",
                title = "Title",
                text = "Text",
                postedAt = 1,
                key = "key",
                priority = "normal",
            )
        )

        ConnectionRepository.clearRecentNotifications()

        assertTrue(ConnectionRepository.state.value.recentNotifications.isEmpty())
        assertEquals(1, ConnectionRepository.takePendingNotifications().size)
    }

    @Test
    fun `a queued notification wakes the sender`() {
        var woken = 0
        ConnectionRepository.onPendingNotification = { woken += 1 }

        ConnectionRepository.onNotification(
            kr.jjw.graft.notifications.PostedNotification(
                pkg = "com.example",
                app = "Example",
                title = "Title",
                text = "Text",
                postedAt = 1,
                key = "key",
                priority = "normal",
            )
        )

        assertEquals(1, woken, "a live connection must send without waiting for a reconnect")
        assertEquals(1, ConnectionRepository.takePendingNotifications().size)
        ConnectionRepository.onPendingNotification = null
    }

    @Test
    fun `a reset forgets both clipboard sides`() {
        ConnectionRepository.onClipboardReceived("from mac")
        ConnectionRepository.onSubmitClipboard("from phone")

        ConnectionRepository.reset()

        assertNull(ConnectionRepository.state.value.lastClipboard)
        assertNull(ConnectionRepository.state.value.lastSentClipboard)
    }

    @Test
    fun `a pin mismatch is a structured local message`() {
        ConnectionRepository.onEvent(ConnectionEvent.Closed(TransportCloseReason.PIN_MISMATCH))

        assertEquals(
            UserMessage.Local(LocalMessage.RE_PAIR_REQUIRED),
            ConnectionRepository.state.value.lastError,
        )
    }

    @Test
    fun `a network close retries with a local message`() {
        ConnectionRepository.onEvent(ConnectionEvent.Closed(TransportCloseReason.NETWORK))

        assertEquals(
            UserMessage.Local(LocalMessage.CONNECTION_LOST_RETRYING),
            ConnectionRepository.state.value.lastError,
        )
    }

    @Test
    fun `a message from the Mac stays remote`() {
        ConnectionRepository.onEvent(
            ConnectionEvent.Message(
                Envelope.create(
                    "error",
                    buildJsonObject { put("message", JsonPrimitive("Wrong code")) },
                )
            )
        )

        assertEquals(
            UserMessage.Remote("Wrong code"),
            ConnectionRepository.state.value.lastError,
        )
    }
}
