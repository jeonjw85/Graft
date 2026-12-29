package kr.jjw.graft.ui.onboarding

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import kr.jjw.graft.R
import kr.jjw.graft.service.ConnectionService
import kr.jjw.graft.ui.ManualPairingError
import kr.jjw.graft.ui.ManualPairingRules
import kr.jjw.graft.ui.theme.GraftPalette
import kr.jjw.graft.ui.theme.GraftShapes
import kr.jjw.graft.ui.theme.GraftSizes
import kr.jjw.graft.ui.theme.GraftSpacing

/** Code + fingerprint prefix + address, for phones with no camera or a blocked camera. */
@Composable
fun ManualPairingForm(
    context: Context,
    onPaired: () -> Unit = {},
) {
    var code by rememberSaveable { mutableStateOf("") }
    var prefix by rememberSaveable { mutableStateOf("") }
    var host by rememberSaveable { mutableStateOf("") }
    var port by rememberSaveable { mutableStateOf("47800") }
    var error by rememberSaveable { mutableStateOf<ManualPairingError?>(null) }
    val focusManager = LocalFocusManager.current

    fun submit() {
        focusManager.clearFocus()
        when (val result = ManualPairingRules.validate(code, prefix, host, port)) {
            is ManualPairingRules.Result.Invalid -> error = result.error
            is ManualPairingRules.Result.Valid -> {
                error = null
                ConnectionService.saveManualPairing(
                    context = context,
                    host = result.pairing.host,
                    port = result.pairing.port,
                    prefix = result.pairing.prefix,
                    token = result.pairing.code,
                )
                onPaired()
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(GraftSpacing.s),
    ) {
        Text(
            stringResource(R.string.pairing_manual_title),
            style = MaterialTheme.typography.titleSmall,
            color = GraftPalette.onSurface,
        )
        Text(
            stringResource(R.string.pairing_manual_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = code,
            onValueChange = { input ->
                code = input.filter { it.isDigit() }.take(6)
                if (error != null) error = null
            },
            label = { Text(stringResource(R.string.pairing_field_code)) },
            singleLine = true,
            isError = error == ManualPairingError.INVALID_CODE,
            supportingText = if (error == ManualPairingError.INVALID_CODE) {
                { Text(stringResource(R.string.pairing_error_code)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = prefix,
            onValueChange = { input ->
                prefix = input.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(8)
                if (error != null) error = null
            },
            label = { Text(stringResource(R.string.pairing_field_fingerprint)) },
            singleLine = true,
            isError = error == ManualPairingError.INVALID_FINGERPRINT,
            supportingText = if (error == ManualPairingError.INVALID_FINGERPRINT) {
                { Text(stringResource(R.string.pairing_error_fingerprint)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = host,
            onValueChange = { input ->
                host = input
                if (error != null) error = null
            },
            label = { Text(stringResource(R.string.pairing_field_host)) },
            singleLine = true,
            isError = error == ManualPairingError.MISSING_HOST,
            supportingText = if (error == ManualPairingError.MISSING_HOST) {
                { Text(stringResource(R.string.pairing_error_host)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = port,
            onValueChange = { input ->
                port = input.filter { it.isDigit() }.take(5)
                if (error != null) error = null
            },
            label = { Text(stringResource(R.string.pairing_field_port)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { submit() },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = GraftSizes.buttonMinHeight),
            shape = GraftShapes.card,
            colors = ButtonDefaults.buttonColors(
                containerColor = GraftPalette.primary,
                contentColor = GraftPalette.onPrimary,
            ),
        ) {
            Text(stringResource(R.string.action_pair))
        }
    }
}
