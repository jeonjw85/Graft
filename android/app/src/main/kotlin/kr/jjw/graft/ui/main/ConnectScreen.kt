package kr.jjw.graft.ui.main

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kr.jjw.graft.R
import kr.jjw.graft.service.ConnectionRepository
import kr.jjw.graft.service.ConnectionService
import kr.jjw.graft.service.ConnectionStatus
import kr.jjw.graft.service.UserMessage
import kr.jjw.graft.ui.components.RowDivider
import kr.jjw.graft.ui.components.SectionHeader
import kr.jjw.graft.ui.components.SettingsGroup
import kr.jjw.graft.ui.components.SettingsRow
import kr.jjw.graft.ui.components.StatusCard
import kr.jjw.graft.ui.onboarding.PairingDialog
import kr.jjw.graft.ui.userMessageText
import kr.jjw.graft.ui.theme.GraftIcons
import kr.jjw.graft.ui.theme.GraftPalette
import kr.jjw.graft.ui.theme.GraftShapes
import kr.jjw.graft.ui.theme.GraftSizes
import kr.jjw.graft.ui.theme.GraftSpacing
import kr.jjw.graft.ui.theme.StatusTone

/** The semantic tone of a connection state, independent of how it is worded. */
fun toneFor(status: ConnectionStatus): StatusTone = when (status) {
    is ConnectionStatus.Connected -> StatusTone.Positive
    is ConnectionStatus.Connecting -> StatusTone.Warning
    is ConnectionStatus.Failed -> StatusTone.Negative
    ConnectionStatus.Idle -> StatusTone.Neutral
}

@Composable
fun ConnectScreen(
    paired: Boolean,
    onForget: () -> Unit,
    onOpenSettings: () -> Unit,
    onSendFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by ConnectionRepository.state.collectAsStateWithLifecycle()
    var pairingOpen by rememberSaveable { mutableStateOf(false) }
    var confirmForget by rememberSaveable { mutableStateOf(false) }
    var clipboardFeedback by remember { mutableStateOf<ClipboardFeedback?>(null) }
    val tone = toneFor(state.status)
    val connected = state.status is ConnectionStatus.Connected
    val clipboard = remember(context) {
        context.getSystemService(android.content.ClipboardManager::class.java)
    }
    val sentMessage = stringResource(R.string.clipboard_sent_to_mac)
    val localizedError = (state.status as? ConnectionStatus.Failed)?.let { failed ->
        userMessageText(state.lastError ?: UserMessage.Remote(failed.message))
    }

    LaunchedEffect(clipboardFeedback) {
        if (clipboardFeedback != null) {
            delay(2_500)
            clipboardFeedback = null
        }
    }

    val pickFiles = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            ConnectionService.sendFiles(context, uris)
            onSendFile()
        }
    }

    val localizedStatusTitle = when (val status = state.status) {
        is ConnectionStatus.Connected -> stringResource(
            R.string.status_connected,
            state.peerName ?: status.peer,
        )
        is ConnectionStatus.Connecting -> stringResource(R.string.status_connecting)
        is ConnectionStatus.Failed, ConnectionStatus.Idle -> stringResource(R.string.status_not_connected)
    }
    val localizedStatusDetail = when (state.status) {
        is ConnectionStatus.Connected -> stringResource(R.string.status_connected_detail)
        is ConnectionStatus.Connecting -> state.lastError?.let { userMessageText(it) }
            ?: stringResource(R.string.status_connecting_detail)
        is ConnectionStatus.Failed -> null
        ConnectionStatus.Idle -> stringResource(R.string.status_idle_detail)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = GraftSpacing.l, vertical = GraftSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(GraftSpacing.l),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(R.string.connection_title),
                style = MaterialTheme.typography.headlineSmall,
                color = GraftPalette.onSurface,
            )
            if (paired) {
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = GraftIcons.Settings,
                        contentDescription = stringResource(R.string.action_settings),
                        tint = GraftPalette.onSurfaceVariant,
                    )
                }
            }
        }

        StatusCard(
            title = localizedStatusTitle,
            detail = localizedStatusDetail,
            tone = tone,
            error = localizedError,
        )

        // Two-column quick action tiles when connected; single primary CTA otherwise.
        if (paired && connected) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GraftSpacing.m),
            ) {
                QuickActionTile(
                    label = stringResource(R.string.action_send_file_to_mac),
                    icon = GraftIcons.Upload,
                    accent = GraftPalette.primary,
                    emphasized = true,
                    onClick = { pickFiles.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f),
                )
                val feedback = clipboardFeedback
                QuickActionTile(
                    label = stringResource(R.string.action_send_clipboard),
                    supporting = when (feedback) {
                        ClipboardFeedback.Sent -> sentMessage
                        is ClipboardFeedback.Failed -> userMessageText(feedback.error)
                        null -> state.lastSentClipboard?.let {
                            stringResource(R.string.clipboard_last_sent, it.take(24))
                        }
                    },
                    supportingError = feedback is ClipboardFeedback.Failed,
                    icon = GraftIcons.Clipboard,
                    accent = GraftPalette.onSurface,
                    emphasized = false,
                    onClick = {
                        val text = clipboard?.primaryClip
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)
                            ?.coerceToText(context)
                            ?.toString()
                        clipboardFeedback = when (val error = ConnectionService.sendClipboard(text)) {
                            null -> ClipboardFeedback.Sent
                            else -> ClipboardFeedback.Failed(error)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        } else if (paired) {
            Button(
                onClick = { ConnectionService.start(context) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = GraftSizes.buttonMinHeight),
                shape = GraftShapes.card,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GraftPalette.primary,
                    contentColor = GraftPalette.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = GraftIcons.Sync,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(GraftSpacing.s))
                Text(stringResource(R.string.action_reconnect))
            }
        } else {
            Button(
                onClick = { pairingOpen = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = GraftSizes.buttonMinHeight),
                shape = GraftShapes.card,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GraftPalette.primary,
                    contentColor = GraftPalette.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = GraftIcons.QrCode,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(GraftSpacing.s))
                Text(stringResource(R.string.action_pair_mac))
            }
        }

        if (!paired) {
            MacSetupCard()
        }

        if (state.lastClipboard != null) {
            SettingsGroup {
                SettingsRow(
                    label = stringResource(R.string.action_copy_last_clipboard),
                    supporting = state.lastClipboard?.take(60),
                    onClick = {
                        clipboard?.setPrimaryClip(
                            android.content.ClipData.newPlainText("Graft", state.lastClipboard)
                        )
                    },
                    showChevron = false,
                    icon = GraftIcons.Copy,
                    iconTint = GraftPalette.primary,
                )
            }
        }

        if (paired) {
            SectionHeader(stringResource(R.string.connection_section_device))
            SettingsGroup {
                SettingsRow(
                    label = stringResource(R.string.action_pair_another_mac),
                    supporting = stringResource(R.string.action_pair_another_mac_desc),
                    onClick = { pairingOpen = true },
                    icon = GraftIcons.QrCode,
                )
                // A retry loop that cannot be stopped is a trap; offer the exit in both states.
                if (state.status !is ConnectionStatus.Idle) {
                    RowDivider()
                    SettingsRow(
                        label = if (connected) {
                            stringResource(R.string.action_disconnect)
                        } else {
                            stringResource(R.string.action_stop_trying)
                        },
                        supporting = if (connected) {
                            stringResource(R.string.action_disconnect_desc)
                        } else {
                            stringResource(R.string.action_stop_trying_desc)
                        },
                        onClick = { ConnectionService.stop(context) },
                        showChevron = false,
                        icon = GraftIcons.Power,
                    )
                }
            }
            SettingsGroup {
                SettingsRow(
                    label = stringResource(R.string.action_forget_mac),
                    supporting = stringResource(R.string.action_forget_mac_desc),
                    destructive = true,
                    onClick = { confirmForget = true },
                    showChevron = false,
                    icon = GraftIcons.Delete,
                )
            }
        }

        Text(
            stringResource(R.string.privacy_lan_footer),
            style = MaterialTheme.typography.bodySmall,
            color = GraftPalette.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = GraftSpacing.xs),
        )

        if (pairingOpen) {
            PairingDialog(onDismiss = { pairingOpen = false })
        }

        if (confirmForget) {
            AlertDialog(
                onDismissRequest = { confirmForget = false },
                containerColor = GraftPalette.surface,
                title = {
                    Text(
                        stringResource(R.string.action_forget_mac_title),
                        color = GraftPalette.onSurface,
                    )
                },
                text = {
                    Text(
                        stringResource(R.string.action_forget_mac_confirm_message),
                        color = GraftPalette.onSurfaceVariant,
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmForget = false
                            ConnectionService.forget(context)
                            onForget()
                        }
                    ) {
                        Text(stringResource(R.string.action_forget), color = GraftPalette.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmForget = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    emphasized: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    supportingError: Boolean = false,
) {
    val container = if (emphasized) GraftPalette.secondaryContainer else GraftPalette.surface
    val border = if (emphasized) GraftPalette.primary.copy(alpha = 0.45f) else GraftPalette.outline
    val badgeBg = if (emphasized) GraftPalette.primary.copy(alpha = 0.2f) else GraftPalette.surfaceVariant

    Surface(
        onClick = onClick,
        modifier = modifier,
        color = container,
        shape = GraftShapes.card,
        border = BorderStroke(1.dp, border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(GraftSpacing.l),
            verticalArrangement = Arrangement.spacedBy(GraftSpacing.s),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(badgeBg, GraftShapes.tile),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = GraftPalette.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting != null) {
                Text(
                    supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (supportingError) GraftPalette.error else GraftPalette.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

private sealed interface ClipboardFeedback {
    data object Sent : ClipboardFeedback
    data class Failed(val error: UserMessage) : ClipboardFeedback
}
