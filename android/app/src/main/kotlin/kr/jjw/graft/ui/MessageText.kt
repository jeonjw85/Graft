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
    is UserMessage.Local -> when (message.id) {
        LocalMessage.CONNECT_TO_MAC_FIRST -> stringResource(R.string.message_connect_to_mac_first)
        LocalMessage.CLIPBOARD_EMPTY -> stringResource(R.string.message_clipboard_empty)
        LocalMessage.CLIPBOARD_TOO_LARGE -> stringResource(R.string.message_clipboard_too_large)
        LocalMessage.COULD_NOT_READ_FILE -> stringResource(R.string.message_could_not_read_file)
        LocalMessage.COULD_NOT_START_TRANSFER -> stringResource(R.string.message_could_not_start_transfer)
        LocalMessage.COULD_NOT_SEND_FILE -> stringResource(R.string.message_could_not_send_file)
        LocalMessage.MAC_REFUSED -> stringResource(R.string.message_mac_refused)
        LocalMessage.RE_PAIR_REQUIRED -> stringResource(R.string.message_repair_required)
        LocalMessage.CONNECTION_LOST_RETRYING -> stringResource(R.string.message_connection_lost_retrying)
        LocalMessage.MAC_APP_TOO_OLD ->
            stringResource(R.string.message_update_mac, message.argument.orEmpty())
        LocalMessage.PHONE_APP_TOO_OLD ->
            stringResource(R.string.message_update_phone, message.argument.orEmpty())
        LocalMessage.PROTOCOL_UNSUPPORTED -> stringResource(R.string.message_protocol_unsupported)
    }
}
