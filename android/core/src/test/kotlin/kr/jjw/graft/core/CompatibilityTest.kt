package kr.jjw.graft.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CompatibilityTest {
    private fun check(appVersion: String?, proto: Int? = 1) =
        Compatibility.checkPeer(appVersion, proto, Compatibility.MIN_MAC_APP_VERSION)

    @Test
    fun `the current minimum versions are defined`() {
        assertEquals(1, Compatibility.PROTOCOL_VERSION)
        assertEquals("0.3.0", Compatibility.MIN_MAC_APP_VERSION)
        assertEquals("0.3.0", Compatibility.MIN_ANDROID_APP_VERSION)
    }

    @Test
    fun `a peer on the minimum version is compatible`() {
        assertEquals(Compatibility.Verdict.Compatible, check("0.3.0"))
    }

    @Test
    fun `a newer peer stays compatible`() {
        assertEquals(Compatibility.Verdict.Compatible, check("0.3.1"))
        assertEquals(Compatibility.Verdict.Compatible, check("0.4.0"))
        assertEquals(Compatibility.Verdict.Compatible, check("1.0.0"))
    }

    @Test
    fun `an older peer is rejected with the minimum version`() {
        assertEquals(
            Compatibility.Verdict.PeerTooOld("0.2.9", "0.3.0"),
            check("0.2.9"),
        )
    }

    @Test
    fun `a missing or malformed version is rejected`() {
        assertEquals(Compatibility.Verdict.PeerTooOld(null, "0.3.0"), check(null))
        assertEquals(Compatibility.Verdict.PeerTooOld("", "0.3.0"), check(""))
        assertEquals(Compatibility.Verdict.PeerTooOld("0.3", "0.3.0"), check("0.3"))
    }

    @Test
    fun `a lower or missing protocol is rejected`() {
        assertEquals(Compatibility.Verdict.ProtocolUnsupported(0), check("0.3.0", proto = 0))
        assertEquals(Compatibility.Verdict.ProtocolUnsupported(null), check("0.3.0", proto = null))
    }

    @Test
    fun `a newer protocol keeps speaking v1`() {
        assertEquals(Compatibility.Verdict.Compatible, check("0.3.0", proto = 2))
    }
}
