package kr.jjw.graft.service

/** A user-facing message the app can localize itself, or text that came from the paired Mac. */
sealed interface UserMessage {
    data class Local(val id: LocalMessage, val argument: String? = null) : UserMessage
    data class Remote(val text: String) : UserMessage
}

enum class LocalMessage {
    CONNECT_TO_MAC_FIRST,
    CLIPBOARD_EMPTY,
    CLIPBOARD_TOO_LARGE,
    COULD_NOT_READ_FILE,
    COULD_NOT_START_TRANSFER,
    COULD_NOT_SEND_FILE,
    MAC_REFUSED,
    RE_PAIR_REQUIRED,
    CONNECTION_LOST_RETRYING,
    MAC_APP_TOO_OLD,
    PHONE_APP_TOO_OLD,
    PROTOCOL_UNSUPPORTED,
}
