package kr.jjw.graft.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class OutgoingFileStateTest {
    @Test
    fun `a successful offer clears the previous error`() {
        ConnectionRepository.reset()
        ConnectionRepository.onOutgoingFileResult(
            false,
            UserMessage.Local(LocalMessage.COULD_NOT_READ_FILE),
        )

        ConnectionRepository.onOutgoingFileResult(true, null)

        assertNull(ConnectionRepository.state.value.outgoingError)
    }

    @Test
    fun `a failed offer exposes the reason`() {
        ConnectionRepository.reset()

        ConnectionRepository.onOutgoingFileResult(
            false,
            UserMessage.Local(LocalMessage.CONNECT_TO_MAC_FIRST),
        )

        assertEquals(
            UserMessage.Local(LocalMessage.CONNECT_TO_MAC_FIRST),
            ConnectionRepository.state.value.outgoingError,
        )
    }

    @Test
    fun `a failure without a reason still shows something`() {
        ConnectionRepository.reset()

        ConnectionRepository.onOutgoingFileResult(false, null)

        assertEquals(
            UserMessage.Local(LocalMessage.COULD_NOT_SEND_FILE),
            ConnectionRepository.state.value.outgoingError,
        )
    }
}
