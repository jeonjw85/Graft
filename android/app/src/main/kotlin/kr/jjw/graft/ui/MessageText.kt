package kr.jjw.graft.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import kr.jjw.graft.R
import kr.jjw.graft.service.LocalMessage
import kr.jjw.graft.service.UserMessage

/** Turns a service message into localized text, leaving text from the Mac untouched. */
@Composable
fun userMessageText(message: UserMessage): String = when (message) {
    is UserMessage.Remote -> message.text
    is UserMessage.Local -> stringResource(
        when (message.id) {
            LocalMessage.CONNECT_TO_MAC_FIRST -> R.string.message_connect_to_mac_first
            LocalMessage.CLIPBOARD_EMPTY -> R.string.message_clipboard_empty
            LocalMessage.CLIPBOARD_TOO_LARGE -> R.string.message_clipboard_too_large
            LocalMessage.COULD_NOT_READ_FILE -> R.string.message_could_not_read_file
            LocalMessage.COULD_NOT_START_TRANSFER -> R.string.message_could_not_start_transfer
            LocalMessage.COULD_NOT_SEND_FILE -> R.string.message_could_not_send_file
            LocalMessage.MAC_REFUSED -> R.string.message_mac_refused
            LocalMessage.RE_PAIR_REQUIRED -> R.string.message_repair_required
            LocalMessage.CONNECTION_LOST_RETRYING -> R.string.message_connection_lost_retrying
        }
    )
}
