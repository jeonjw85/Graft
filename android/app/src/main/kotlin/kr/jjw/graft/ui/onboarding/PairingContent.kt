package kr.jjw.graft.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kr.jjw.graft.R
import kr.jjw.graft.service.ConnectionService
import kr.jjw.graft.ui.QRScanner
import kr.jjw.graft.ui.ScanError
import kr.jjw.graft.ui.ScanViewModel
import kr.jjw.graft.ui.theme.GraftPalette
import kr.jjw.graft.ui.theme.GraftShapes
import kr.jjw.graft.ui.theme.GraftSizes
import kr.jjw.graft.ui.theme.GraftSpacing

/**
 * The pairing surface: camera first, typed values one tap away.
 *
 * Used by both onboarding and the "Pair another phone" dialog, so a returning user sees exactly
 * what a first-time user sees.
 */
@Composable
fun PairingContent(
    onPermissionDenied: () -> Unit,
    onPaired: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scan = remember { ScanViewModel() }
    val haptic = LocalHapticFeedback.current
    var error by rememberSaveable { mutableStateOf<ScanError?>(null) }
    var showManual by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GraftSpacing.s)) {
        Text(
            stringResource(R.string.pairing_scan_instruction),
            style = MaterialTheme.typography.bodyMedium,
            color = GraftPalette.onSurfaceVariant,
        )

        // The scanner keeps its own permission states (ask, blocked, camera unavailable) and shows
        // the matching prompt in place. Hiding it on denial loses the only path back to Settings.
        QRScanner(
            onScanned = { raw ->
                scan.onQRScanned(raw)
                val offer = scan.state.offer
                if (offer == null) {
                    error = scan.state.error
                } else {
                    error = null
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    ConnectionService.savePairingOffer(context, offer)
                    ConnectionService.start(context)
                    onPaired()
                }
            },
            onPermissionDenied = {
                showManual = true
                onPermissionDenied()
            },
        )

        error?.let {
            Text(
                stringResource(scanErrorRes(it)),
                style = MaterialTheme.typography.bodyMedium,
                color = GraftPalette.error,
            )
        }

        TextButton(
            onClick = { showManual = !showManual },
            modifier = Modifier.heightIn(min = GraftSizes.touchTarget),
        ) {
            Text(
                stringResource(
                    if (showManual) R.string.pairing_manual_hide else R.string.pairing_manual_toggle
                )
            )
        }

        if (showManual) {
            ManualPairingForm(
                context = context,
                onPaired = {
                    ConnectionService.start(context)
                    onPaired()
                },
            )
        }
    }
}

/** The same pairing surface in a window, for adding another phone later. */
@Composable
fun PairingDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = GraftShapes.dialog,
            color = GraftPalette.surface,
            border = BorderStroke(1.dp, GraftPalette.outline),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(GraftSpacing.l),
            ) {
                Text(
                    stringResource(R.string.pairing_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = GraftPalette.onSurface,
                )
                Spacer(Modifier.height(GraftSpacing.s))
                PairingContent(
                    onPermissionDenied = { },
                    onPaired = onDismiss,
                )
                Spacer(Modifier.height(GraftSpacing.s))
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
            }
        }
    }
}

private fun scanErrorRes(error: ScanError): Int = when (error) {
    ScanError.EMPTY_QR -> R.string.scan_error_empty
    ScanError.NOT_GRAFT -> R.string.scan_error_not_graft
    ScanError.DAMAGED -> R.string.scan_error_damaged
    ScanError.NEWER_VERSION -> R.string.scan_error_newer_version
    ScanError.INVALID_ADDRESS -> R.string.scan_error_invalid_address
    ScanError.INVALID_TOKEN -> R.string.scan_error_invalid_token
    ScanError.INVALID_PAIRING_CODE -> R.string.scan_error_invalid_pairing_code
    ScanError.CODE_DIGITS -> R.string.pairing_error_code
    ScanError.HOST_MISSING -> R.string.scan_error_host_missing
    ScanError.FINGERPRINT_MISSING -> R.string.scan_error_fingerprint_missing
}
