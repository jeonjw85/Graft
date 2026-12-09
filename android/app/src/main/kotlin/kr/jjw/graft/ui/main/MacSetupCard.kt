package kr.jjw.graft.ui.main

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kr.jjw.graft.R
import kr.jjw.graft.ui.MacSetupLinks
import kr.jjw.graft.ui.components.RowDivider
import kr.jjw.graft.ui.components.SettingsGroup
import kr.jjw.graft.ui.components.SettingsRow
import kr.jjw.graft.ui.openWebLink
import kr.jjw.graft.ui.theme.GraftIcons
import kr.jjw.graft.ui.theme.GraftPalette
import kr.jjw.graft.ui.theme.GraftSpacing

/**
 * Tells someone who installed only the phone app what the product still needs.
 *
 * Pairing is impossible without the Mac half, and a Play Store install gives no hint that a second
 * download exists, so the steps and both links live here instead of only in the README.
 */
@Composable
fun MacSetupCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val guide = MacSetupLinks.guideUrl(configuration.locales[0].toLanguageTag())
    val openFailed = stringResource(R.string.mac_setup_open_failed)

    fun open(url: String) {
        if (!openWebLink(context, url)) {
            Toast.makeText(context, openFailed, Toast.LENGTH_SHORT).show()
        }
    }

    SettingsGroup(modifier = modifier) {
        Column(
            modifier = Modifier.padding(
                start = GraftSpacing.l,
                end = GraftSpacing.l,
                top = GraftSpacing.l,
                bottom = GraftSpacing.m,
            ),
            verticalArrangement = Arrangement.spacedBy(GraftSpacing.s),
        ) {
            Text(
                stringResource(R.string.mac_setup_title),
                style = MaterialTheme.typography.titleMedium,
                color = GraftPalette.onSurface,
            )
            Text(
                stringResource(R.string.mac_setup_desc),
                style = MaterialTheme.typography.bodySmall,
                color = GraftPalette.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(GraftSpacing.xs)) {
                Text(
                    stringResource(R.string.mac_setup_step_download),
                    style = MaterialTheme.typography.bodySmall,
                    color = GraftPalette.onSurface,
                )
                Text(
                    stringResource(R.string.mac_setup_step_install),
                    style = MaterialTheme.typography.bodySmall,
                    color = GraftPalette.onSurface,
                )
                Text(
                    stringResource(R.string.mac_setup_step_pair),
                    style = MaterialTheme.typography.bodySmall,
                    color = GraftPalette.onSurface,
                )
            }
            Text(
                stringResource(R.string.mac_setup_first_launch),
                style = MaterialTheme.typography.bodySmall,
                color = GraftPalette.warning,
                modifier = Modifier.padding(top = GraftSpacing.xs),
            )
        }
        RowDivider()
        SettingsRow(
            label = stringResource(R.string.action_download_for_mac),
            supporting = stringResource(R.string.mac_setup_download_supporting),
            onClick = { open(MacSetupLinks.Releases) },
            icon = GraftIcons.OpenInNew,
            iconTint = GraftPalette.primary,
        )
        RowDivider()
        SettingsRow(
            label = stringResource(R.string.action_mac_setup_guide),
            supporting = stringResource(R.string.mac_setup_guide_supporting),
            onClick = { open(guide) },
            icon = GraftIcons.Info,
        )
    }
}
