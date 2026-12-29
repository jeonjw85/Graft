package kr.jjw.graft.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.jjw.graft.R
import kr.jjw.graft.notifications.NotificationAccess
import kr.jjw.graft.service.ConnectionRepository
import kr.jjw.graft.ui.theme.GraftIcons
import kr.jjw.graft.ui.theme.GraftPalette

/** The three jobs of the app: the link, the files, the alerts. */
enum class AppTab(val label: String, val labelRes: Int, val icon: ImageVector) {
    Connection("Connection", R.string.tab_connection, GraftIcons.Link),
    Files("Files", R.string.tab_files, GraftIcons.Files),
    Alerts("Alerts", R.string.tab_alerts, GraftIcons.Alerts),
}

object AppTabRules {
    /** Back returns to the first tab; on the first tab it returns null so the system exits. */
    fun onBack(current: AppTab): AppTab? =
        if (current == AppTab.Connection) null else AppTab.Connection
}

/** Compact phones use bottom navigation; wide screens use a rail and a readable content column. */
enum class LayoutMode {
    Compact,
    Expanded,
}

object AdaptiveLayout {
    const val EXPANDED_MIN_WIDTH_DP = 840

    fun modeFor(widthDp: Int): LayoutMode =
        if (widthDp >= EXPANDED_MIN_WIDTH_DP) LayoutMode.Expanded else LayoutMode.Compact
}

@Composable
fun MainScaffold(
    paired: Boolean,
    onForget: () -> Unit,
    requestedTab: AppTab? = null,
    onTabHandled: () -> Unit = {},
) {
    val context = LocalContext.current
    val connection by ConnectionRepository.state.collectAsStateWithLifecycle()
    val activeTransfers = FilesScreenRules.from(connection.transfers, connection.history).active.size
    var notificationsGranted by remember { mutableStateOf(NotificationAccess.isGranted(context)) }
    LifecycleResumeEffect(Unit) {
        notificationsGranted = NotificationAccess.isGranted(context)
        onPauseOrDispose { }
    }
    val layoutMode = AdaptiveLayout.modeFor(LocalConfiguration.current.screenWidthDp)

    var tabName by rememberSaveable { mutableStateOf((requestedTab ?: AppTab.Connection).name) }
    val tab = AppTab.valueOf(tabName)
    var settingsOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            tabName = requestedTab.name
            settingsOpen = false
            onTabHandled()
        }
    }

    // Back leaves the app from the first tab; from another tab it returns to the first.
    BackHandler(enabled = AppTabRules.onBack(tab) != null) {
        AppTabRules.onBack(tab)?.let { tabName = it.name }
    }

    if (settingsOpen) {
        // Back must close settings, not leave the app.
        BackHandler(enabled = true) { settingsOpen = false }
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            SettingsScreen(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(),
                onClose = { settingsOpen = false },
            )
        }
        return
    }

    val contentModifier = Modifier
        .widthIn(max = 640.dp)
        .fillMaxWidth()
        .fillMaxHeight()

    Scaffold(
        containerColor = GraftPalette.background,
        bottomBar = {
            if (layoutMode == LayoutMode.Compact) {
                Column {
                    HorizontalDivider(thickness = 1.dp, color = GraftPalette.outline)
                    NavigationBar(
                        containerColor = GraftPalette.surface,
                        tonalElevation = 0.dp,
                    ) {
                        AppTab.entries.forEach { entry ->
                            val title = stringResource(entry.labelRes)
                            NavigationBarItem(
                                selected = tab == entry,
                                onClick = { tabName = entry.name },
                                icon = {
                                    TabIcon(
                                        entry = entry,
                                        activeTransfers = activeTransfers,
                                        notificationsGranted = notificationsGranted,
                                    )
                                },
                                label = { Text(title) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = GraftPalette.primary,
                                    selectedTextColor = GraftPalette.onSurface,
                                    indicatorColor = GraftPalette.secondaryContainer,
                                    unselectedIconColor = GraftPalette.onSurfaceVariant,
                                    unselectedTextColor = GraftPalette.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        Row(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            if (layoutMode == LayoutMode.Expanded) {
                NavigationRail(
                    containerColor = GraftPalette.surface,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    Spacer(Modifier.height(24.dp))
                    AppTab.entries.forEach { entry ->
                        val title = stringResource(entry.labelRes)
                        NavigationRailItem(
                            selected = tab == entry,
                            onClick = { tabName = entry.name },
                            icon = {
                                TabIcon(
                                    entry = entry,
                                    activeTransfers = activeTransfers,
                                    notificationsGranted = notificationsGranted,
                                )
                            },
                            label = { Text(title) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = GraftPalette.primary,
                                selectedTextColor = GraftPalette.onSurface,
                                indicatorColor = GraftPalette.secondaryContainer,
                                unselectedIconColor = GraftPalette.onSurfaceVariant,
                                unselectedTextColor = GraftPalette.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter,
            ) {
                when (tab) {
                    AppTab.Connection -> ConnectScreen(
                        paired = paired,
                        onForget = onForget,
                        onOpenSettings = { settingsOpen = true },
                        onSendFile = { tabName = AppTab.Files.name },
                        modifier = contentModifier,
                    )
                    AppTab.Files -> FilesScreen(modifier = contentModifier)
                    AppTab.Alerts -> AlertsScreen(modifier = contentModifier)
                }
            }
        }
    }
}

@Composable
private fun TabIcon(entry: AppTab, activeTransfers: Int, notificationsGranted: Boolean) {
    val transferCount = if (entry == AppTab.Files) activeTransfers else 0
    val showAccessDot = entry == AppTab.Alerts && !notificationsGranted
    val accessDescription = stringResource(R.string.badge_notification_access)
    BadgedBox(
        badge = {
            when {
                transferCount > 0 -> Badge { Text(transferCount.coerceAtMost(99).toString()) }
                showAccessDot -> Badge(
                    modifier = Modifier.semantics { contentDescription = accessDescription }
                )
            }
        },
    ) {
        Icon(entry.icon, contentDescription = null)
    }
}
