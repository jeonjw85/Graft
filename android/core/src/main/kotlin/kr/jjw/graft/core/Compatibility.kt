package kr.jjw.graft.core

/** The contract that lets a Mac app and an Android app decide whether they can talk. */
object Compatibility {
    const val PROTOCOL_VERSION = 1
    const val MIN_MAC_APP_VERSION = "0.3.0"
    const val MIN_ANDROID_APP_VERSION = "0.3.0"

    sealed interface Verdict {
        data object Compatible : Verdict
        data class ProtocolUnsupported(val peer: Int?) : Verdict
        data class PeerTooOld(val peerVersion: String?, val minimum: String) : Verdict
    }

    fun checkPeer(appVersion: String?, proto: Int?, minimumPeerVersion: String): Verdict {
        if (proto == null || proto < PROTOCOL_VERSION) {
            return Verdict.ProtocolUnsupported(proto)
        }
        val peer = parse(appVersion)
        val minimum = parse(minimumPeerVersion)
        if (peer == null || minimum == null || peer < minimum) {
            return Verdict.PeerTooOld(appVersion, minimumPeerVersion)
        }
        return Verdict.Compatible
    }

    private data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
        override fun compareTo(other: Version): Int =
            compareValuesBy(this, other, Version::major, Version::minor, Version::patch)
    }

    private fun parse(version: String?): Version? {
        val parts = version?.split('.') ?: return null
        if (parts.size != 3) return null
        val numbers = parts.map { it.toIntOrNull() ?: return null }
        return Version(numbers[0], numbers[1], numbers[2])
    }
}
