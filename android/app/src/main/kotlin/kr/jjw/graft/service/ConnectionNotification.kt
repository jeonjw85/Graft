package kr.jjw.graft.service

/** What the ongoing connection notice is about, without any Android resources. */
sealed interface ConnectionNotice {
    data object Starting : ConnectionNotice
    data object NotPaired : ConnectionNotice
    data class Reconnecting(val seconds: Long) : ConnectionNotice
    data class FoundMac(val host: String) : ConnectionNotice
    data class Connected(val peerName: String?) : ConnectionNotice
    data class Sending(val peerName: String?) : ConnectionNotice
    data object Disconnected : ConnectionNotice
}

/** Flags for the ongoing notification, kept free of Android types so they are testable. */
data class ConnectionNotificationState(
    val ongoing: Boolean,
    val alertOnce: Boolean,
) {
    companion object {
        /**
         * A live or retrying link stays pinned; a stopped link is dismissible and should not re-alert.
         */
        fun forNotice(notice: ConnectionNotice): ConnectionNotificationState = when (notice) {
            ConnectionNotice.Disconnected -> ConnectionNotificationState(ongoing = false, alertOnce = true)
            else -> ConnectionNotificationState(ongoing = true, alertOnce = false)
        }
    }
}
