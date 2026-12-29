package kr.jjw.graft.ui.main

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kr.jjw.graft.R
import kr.jjw.graft.notifications.NotificationAccess
import kr.jjw.graft.notifications.NotificationAllowList
import kr.jjw.graft.notifications.PostedNotification
import kr.jjw.graft.service.ConnectionRepository
import kr.jjw.graft.ui.components.EmptyState
import kr.jjw.graft.ui.components.RowDivider
import kr.jjw.graft.ui.components.SectionHeader
import kr.jjw.graft.ui.components.SettingsGroup
import kr.jjw.graft.ui.components.SettingsRow
import kr.jjw.graft.ui.service.installedApps
import kr.jjw.graft.ui.theme.GraftIcons
import kr.jjw.graft.ui.theme.GraftPalette
import kr.jjw.graft.ui.theme.GraftShapes
import kr.jjw.graft.ui.theme.GraftSpacing

data class AlertsScreenState(
    val accessGranted: Boolean,
    val recent: List<PostedNotification>,
)

object AlertsScreenRules {
    const val MAX_RECENT = 10

    fun from(accessGranted: Boolean, recent: List<PostedNotification>): AlertsScreenState =
        AlertsScreenState(accessGranted = accessGranted, recent = recent.take(MAX_RECENT))

    /**
     * The rows the "Forward these apps" card draws, in the user's chosen order.
     *
     * The allow list is the source of truth, not the launcher list: an app that was uninstalled or
     * lost its launch icon must still be shown so it can be switched off.
     */
    fun chosenRows(allowed: Set<String>, installed: List<Pair<String, String>>): List<Pair<String, String>> {
        val labels = installed.toMap()
        return allowed
            .map { pkg -> pkg to (labels[pkg] ?: pkg) }
            .sortedBy { it.second.lowercase() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val connection by ConnectionRepository.state.collectAsStateWithLifecycle()
    var installed by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var allowed by remember { mutableStateOf<Set<String>>(emptySet()) }
    var accessGranted by remember { mutableStateOf(NotificationAccess.isGranted(context)) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun updateAllowed(pkg: String, checked: Boolean) {
        scope.launch {
            if (checked) {
                NotificationAllowList.add(context, pkg)
            } else {
                NotificationAllowList.remove(context, pkg)
            }
            allowed = NotificationAllowList.load(context)
        }
    }

    fun clearAllowed() {
        scope.launch {
            allowed.toList().forEach { pkg -> NotificationAllowList.remove(context, pkg) }
            allowed = NotificationAllowList.load(context)
        }
    }

    // Also runs on the way back from the system permission screen, so newly installed apps appear
    // in the picker without restarting the app.
    LifecycleResumeEffect(Unit) {
        accessGranted = NotificationAccess.isGranted(context)
        scope.launch {
            NotificationAllowList.refresh(context)
            allowed = NotificationAllowList.load(context)
            installed = withContext(Dispatchers.IO) { installedApps(context) }
        }
        onPauseOrDispose { }
    }

    val state = AlertsScreenRules.from(accessGranted, connection.recentNotifications)

    if (picking) {
        AppPickerSheet(
            installed = installed,
            allowed = allowed,
            onToggle = ::updateAllowed,
            onClearAll = ::clearAllowed,
            onDismiss = { picking = false },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = GraftSpacing.l),
        verticalArrangement = Arrangement.spacedBy(GraftSpacing.m),
        contentPadding = PaddingValues(
            top = GraftSpacing.xl,
            bottom = GraftSpacing.xl,
        ),
    ) {
        item {
            Text(
                stringResource(R.string.alerts_title),
                style = MaterialTheme.typography.headlineSmall,
                color = GraftPalette.onSurface,
            )
        }
        item {
            AccessCard(
                granted = state.accessGranted,
                onOpenSettings = { NotificationAccess.openSettings(context) },
            )
        }

        if (state.accessGranted) {
            item { SectionHeader(stringResource(R.string.alerts_forward_apps)) }
            val chosen = AlertsScreenRules.chosenRows(allowed, installed)
            item {
                SettingsGroup {
                    chosen.forEachIndexed { index, (pkg, label) ->
                        if (index > 0) RowDivider()
                        AppToggleRow(
                            packageName = pkg,
                            label = label,
                            checked = true,
                            onCheckedChange = { checked -> updateAllowed(pkg, checked) },
                        )
                    }
                    if (chosen.isNotEmpty()) RowDivider()
                    SettingsRow(
                        label = stringResource(R.string.alerts_add_apps),
                        supporting = stringResource(R.string.alerts_add_apps_desc),
                        onClick = { picking = true },
                        icon = GraftIcons.Add,
                        iconTint = GraftPalette.primary,
                    )
                }
            }
        }

        item {
            SectionHeader(
                text = stringResource(R.string.alerts_recent),
                trailing = if (state.recent.isNotEmpty()) {
                    {
                        TextButton(onClick = { ConnectionRepository.clearRecentNotifications() }) {
                            Text(stringResource(R.string.alerts_clear_recent))
                        }
                    }
                } else {
                    null
                },
            )
        }
        if (state.recent.isEmpty()) {
            item {
                EmptyState(
                    text = stringResource(R.string.alerts_empty),
                    icon = GraftIcons.Alerts,
                )
            }
        } else {
            item {
                SettingsGroup {
                    state.recent.forEachIndexed { index, notification ->
                        if (index > 0) RowDivider()
                        RecentAlertRow(notification)
                    }
                }
            }
        }
    }
}

/** Searchable picker, so the tab shows only the choices the user made. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppPickerSheet(
    installed: List<Pair<String, String>>,
    allowed: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val visible = remember(query, installed) {
        if (query.isBlank()) installed
        else installed.filter { it.second.contains(query, ignoreCase = true) }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GraftPalette.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = GraftSpacing.l)
                .padding(bottom = GraftSpacing.l),
        ) {
            Text(
                stringResource(R.string.alerts_forward_apps),
                style = MaterialTheme.typography.titleLarge,
                color = GraftPalette.onSurface,
            )
            Spacer(Modifier.size(GraftSpacing.s))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.action_search)) },
                leadingIcon = {
                    Icon(imageVector = GraftIcons.Search, contentDescription = null)
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = GraftIcons.Close,
                                contentDescription = stringResource(R.string.action_clear_search),
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = GraftShapes.control,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.size(GraftSpacing.s))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(R.string.alerts_selected_count, allowed.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GraftPalette.onSurfaceVariant,
                )
                if (allowed.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text(stringResource(R.string.alerts_clear_all))
                    }
                }
            }
            if (visible.isEmpty()) {
                EmptyState(
                    if (installed.isEmpty()) {
                        stringResource(R.string.alerts_loading_apps)
                    } else {
                        stringResource(R.string.alerts_no_match)
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    itemsIndexed(visible, key = { _, item -> item.first }) { index, (pkg, label) ->
                        if (index > 0) RowDivider()
                        AppToggleRow(
                            packageName = pkg,
                            label = label,
                            checked = allowed.contains(pkg),
                            onCheckedChange = { onToggle(pkg, it) },
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_done)) }
            }
        }
    }
}

/** One card that says whether forwarding is on, instead of a paragraph plus a large button. */
@Composable
private fun AccessCard(granted: Boolean, onOpenSettings: () -> Unit) {
    val accent = if (granted) GraftPalette.connected else GraftPalette.warning
    val interaction = if (granted) Modifier else Modifier.clickable(onClick = onOpenSettings)
    Surface(
        modifier = Modifier.fillMaxWidth().then(interaction),
        color = GraftPalette.surface,
        shape = GraftShapes.cardLarge,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(GraftSpacing.l),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GraftSpacing.m),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(accent.copy(alpha = 0.14f), CircleShape)
                    .border(1.dp, accent.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GraftIcons.Alerts,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (granted) {
                        stringResource(R.string.alerts_access_allowed)
                    } else {
                        stringResource(R.string.alerts_access_off)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = GraftPalette.onSurface,
                )
                Text(
                    if (granted) {
                        stringResource(R.string.alerts_access_allowed_desc)
                    } else {
                        stringResource(R.string.alerts_access_off_desc)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = GraftPalette.onSurfaceVariant,
                )
            }
            if (!granted) {
                Icon(
                    imageVector = GraftIcons.ChevronRight,
                    contentDescription = null,
                    tint = GraftPalette.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun AppToggleRow(
    packageName: String,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 52.dp)
            .padding(horizontal = GraftSpacing.l, vertical = GraftSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GraftSpacing.m),
    ) {
        AppIcon(packageName = packageName)
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun RecentAlertRow(notification: PostedNotification) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GraftSpacing.l, vertical = GraftSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GraftSpacing.m),
    ) {
        AppIcon(packageName = notification.pkg)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(notification.app, style = MaterialTheme.typography.labelMedium)
            Text(
                notification.title.ifBlank { notification.text },
                style = MaterialTheme.typography.bodySmall,
                color = GraftPalette.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** The app's own launcher icon, loaded off the main thread at the density it will be drawn at. */
@Composable
private fun AppIcon(packageName: String, size: Int = 28) {
    val context = LocalContext.current
    val pixels = with(LocalDensity.current) { (size.dp).roundToPx() }
    val icon by produceState<ImageBitmap?>(initialValue = null, packageName, pixels) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager.getApplicationIcon(packageName)
                    .toBitmap(pixels, pixels)
                    .asImageBitmap()
            }.getOrNull()
        }
    }
    Box(
        modifier = Modifier
            .size(size.dp)
            .background(GraftPalette.surfaceVariant, GraftShapes.iconTile),
        contentAlignment = Alignment.Center,
    ) {
        icon?.let {
            Image(bitmap = it, contentDescription = null, modifier = Modifier.size(size.dp))
        }
    }
}
