package kr.jjw.graft.ui.main

import kr.jjw.graft.service.ConnectionStatus
import kr.jjw.graft.ui.theme.StatusTone
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ConnectStatusTest {
    @Test
    fun `each connection state maps to its tone`() {
        assertEquals(StatusTone.Positive, toneFor(ConnectionStatus.Connected("Galaxy S24")))
        assertEquals(StatusTone.Warning, toneFor(ConnectionStatus.Connecting))
        assertEquals(StatusTone.Negative, toneFor(ConnectionStatus.Failed("refused")))
        assertEquals(StatusTone.Neutral, toneFor(ConnectionStatus.Idle))
    }
}
