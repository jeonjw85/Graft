package kr.jjw.graft.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import kr.jjw.graft.R
import kr.jjw.graft.notifications.NotificationAccess
import kr.jjw.graft.ui.MacSetupLinks
import kr.jjw.graft.ui.OnboardingError
import kr.jjw.graft.ui.OnboardingState
import kr.jjw.graft.ui.OnboardingStep
import kr.jjw.graft.ui.OnboardingViewModel
import kr.jjw.graft.ui.openWebLink
import kr.jjw.graft.ui.theme.GraftIcons
import kr.jjw.graft.ui.theme.GraftPalette
import kr.jjw.graft.ui.theme.GraftShapes
import kr.jjw.graft.ui.theme.GraftSizes
import kr.jjw.graft.ui.theme.GraftSpacing

/** The counter shown in the top bar during onboarding. */
object OnboardingProgress {
    const val TOTAL = 3

    fun position(step: OnboardingStep): Int? = when (step) {
        OnboardingStep.Welcome -> 1
        OnboardingStep.Permissions -> 2
        OnboardingStep.Scan -> 3
        OnboardingStep.Done -> null
    }
}

/**
 * The three preparation steps, each with its own scroll and a pinned primary button.
 *
 * Pairing can finish at any time (the phone scans and the service connects), so the caller decides
 * what "finished" means; this screen only reports it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingFlow(onFinished: () -> Unit) {
    val context = LocalContext.current
    val viewModel = remember { OnboardingViewModel() }
    var state by rememberSaveable(stateSaver = OnboardingStateSaver) {
        mutableStateOf(viewModel.state)
    }

    fun refresh(action: () -> Unit) {
        viewModel.restore(state)
        action()
        state = viewModel.state
    }

    BackHandler(enabled = state.step != OnboardingStep.Welcome && state.step != OnboardingStep.Done) {
        refresh { viewModel.back() }
    }

    Scaffold(
        containerColor = GraftPalette.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            stringResource(stepTitleRes(state.step)),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    navigationIcon = {
                        if (state.step != OnboardingStep.Welcome && state.step != OnboardingStep.Done) {
                            IconButton(onClick = { refresh { viewModel.back() } }) {
                                Icon(
                                    imageVector = GraftIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                )
                            }
                        }
                    },
                    actions = {
                        if (state.step == OnboardingStep.Permissions) {
                            TextButton(onClick = { refresh { viewModel.advance() } }) {
                                Text(stringResource(R.string.action_skip))
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = GraftPalette.background,
                        titleContentColor = GraftPalette.onSurface,
                        navigationIconContentColor = GraftPalette.onSurface,
                    ),
                )
                OnboardingProgress.position(state.step)?.let { position ->
                    LinearProgressIndicator(
                        progress = { position / OnboardingProgress.TOTAL.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = GraftPalette.primary,
                        trackColor = GraftPalette.surfaceVariant,
                    )
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.padding(GraftSpacing.l)) {
                state.error?.let {
                    Text(
                        stringResource(onboardingErrorRes(it)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GraftPalette.error,
                        modifier = Modifier.padding(bottom = GraftSpacing.s),
                    )
                }
                val primaryRes = primaryActionLabelRes(state.step)
                if (primaryRes != null) {
                    Button(
                        onClick = {
                            when (state.step) {
                                OnboardingStep.Welcome -> refresh { viewModel.advance() }
                                OnboardingStep.Permissions -> refresh {
                                    viewModel.onPermissionResult(
                                        "notifications",
                                        NotificationAccess.isGranted(context),
                                    )
                                    viewModel.advance()
                                }
                                else -> Unit
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = GraftSizes.buttonMinHeight),
                        shape = GraftShapes.card,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GraftPalette.primary,
                            contentColor = GraftPalette.onPrimary,
                        ),
                    ) {
                        Text(stringResource(primaryRes))
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = GraftSpacing.xl)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GraftSpacing.m),
        ) {
            when (state.step) {
                OnboardingStep.Welcome -> WelcomeStep()
                OnboardingStep.Permissions -> PermissionsStep(context = context)
                OnboardingStep.Scan -> PairingContent(
                    onPermissionDenied = {
                        refresh { viewModel.onPermissionResult("camera", false) }
                    },
                    onPaired = {
                        refresh { viewModel.advance() }
                        onFinished()
                    },
                )
                OnboardingStep.Done -> Unit
            }
        }
    }
}

private fun stepTitleRes(step: OnboardingStep): Int = when (step) {
    OnboardingStep.Welcome -> R.string.onboarding_step_welcome
    OnboardingStep.Permissions -> R.string.onboarding_step_permissions
    OnboardingStep.Scan -> R.string.onboarding_step_scan
    OnboardingStep.Done -> R.string.app_name
}

private fun primaryActionLabelRes(step: OnboardingStep): Int? = when (step) {
    OnboardingStep.Welcome -> R.string.action_get_started
    OnboardingStep.Permissions -> R.string.action_continue
    OnboardingStep.Scan, OnboardingStep.Done -> null
}

@Composable
private fun WelcomeStep() {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val openFailed = stringResource(R.string.mac_setup_open_failed)
    Spacer(Modifier.height(GraftSpacing.m))
    Box(
        modifier = Modifier
            .size(56.dp)
            .background(GraftPalette.secondaryContainer, GraftShapes.cardLarge),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = GraftIcons.Link,
            contentDescription = null,
            tint = GraftPalette.primary,
            modifier = Modifier.size(28.dp),
        )
    }
    Text(
        stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineMedium,
        color = GraftPalette.onSurface,
    )
    Text(
        stringResource(R.string.onboarding_welcome_desc),
        style = MaterialTheme.typography.bodyLarge,
        color = GraftPalette.onSurfaceVariant,
    )
    Column(verticalArrangement = Arrangement.spacedBy(GraftSpacing.m)) {
        WelcomeFeature(
            icon = GraftIcons.Upload,
            title = stringResource(R.string.onboarding_feature_files),
            description = stringResource(R.string.onboarding_feature_files_desc),
        )
        WelcomeFeature(
            icon = GraftIcons.Clipboard,
            title = stringResource(R.string.onboarding_feature_clipboard),
            description = stringResource(R.string.onboarding_feature_clipboard_desc),
        )
        WelcomeFeature(
            icon = GraftIcons.Alerts,
            title = stringResource(R.string.onboarding_feature_alerts),
            description = stringResource(R.string.onboarding_feature_alerts_desc),
        )
    }
    // The phone app is useless without the Mac half; say so before the user reaches the scanner.
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = GraftPalette.surface,
        shape = GraftShapes.card,
        border = BorderStroke(1.dp, GraftPalette.outline),
    ) {
        Column(
            modifier = Modifier.padding(GraftSpacing.l),
            verticalArrangement = Arrangement.spacedBy(GraftSpacing.m),
        ) {
            Text(
                stringResource(R.string.onboarding_mac_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = GraftPalette.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = {
                    val url = MacSetupLinks.guideUrl(configuration.locales[0].toLanguageTag())
                    if (!openWebLink(context, url)) {
                        Toast.makeText(context, openFailed, Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = GraftSizes.touchTarget),
                shape = GraftShapes.control,
            ) {
                Icon(
                    imageVector = GraftIcons.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(GraftSpacing.s))
                Text(stringResource(R.string.action_download_for_mac))
            }
        }
    }
    Spacer(Modifier.height(GraftSpacing.s))
}

@Composable
private fun WelcomeFeature(icon: ImageVector, title: String, description: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(GraftSpacing.m),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(GraftPalette.primary.copy(alpha = 0.14f), GraftShapes.tile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = GraftPalette.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = GraftPalette.onSurface,
            )
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = GraftPalette.onSurfaceVariant,
            )
        }
    }
}

private fun canPostNotifications(context: android.content.Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

@Composable
private fun PermissionsStep(context: android.content.Context) {
    var granted by remember { mutableStateOf(NotificationAccess.isGranted(context)) }
    var canPost by remember { mutableStateOf(canPostNotifications(context)) }
    val askPostNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { canPost = canPostNotifications(context) }

    // The user leaves for system settings; refresh the answer when they come back.
    LifecycleResumeEffect(Unit) {
        granted = NotificationAccess.isGranted(context)
        canPost = canPostNotifications(context)
        onPauseOrDispose { }
    }

    Spacer(Modifier.height(GraftSpacing.xs))
    PermissionCard(
        icon = GraftIcons.Alerts,
        title = stringResource(R.string.settings_section_notifications),
        description = if (granted) {
            stringResource(R.string.onboarding_notifications_granted)
        } else {
            stringResource(R.string.onboarding_notifications_prompt)
        },
        granted = granted,
        actionLabel = if (granted) null else stringResource(R.string.action_open_notification_access),
        onAction = { NotificationAccess.openSettings(context) },
    )

    // Android 13+ hides the ongoing "connected" notice without this, which makes the background
    // link invisible. Ask here, where the user is already granting permissions.
    if (!canPost) {
        PermissionCard(
            icon = GraftIcons.Info,
            title = stringResource(R.string.onboarding_background_notice),
            description = stringResource(R.string.onboarding_background_notice_desc),
            granted = false,
            actionLabel = stringResource(R.string.action_allow_notifications),
            onAction = { askPostNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) },
        )
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String?,
    onAction: (() -> Unit)?,
) {
    val accent = if (granted) GraftPalette.connected else GraftPalette.warning
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = GraftPalette.surface,
        shape = GraftShapes.card,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(GraftSpacing.l),
            verticalArrangement = Arrangement.spacedBy(GraftSpacing.m),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GraftSpacing.m),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(accent.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (granted) GraftIcons.Check else icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = GraftPalette.onSurface,
                )
            }
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = GraftPalette.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = GraftSizes.touchTarget),
                    shape = GraftShapes.control,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GraftPalette.primary,
                        contentColor = GraftPalette.onPrimary,
                    ),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

private fun onboardingErrorRes(error: OnboardingError): Int = when (error) {
    OnboardingError.NOTIFICATIONS_REQUIRED -> R.string.onboarding_error_notifications
    OnboardingError.INVALID_CODE -> R.string.pairing_error_code
}

private val OnboardingStateSaver = listSaver<OnboardingState, Any>(
    save = {
        listOf(
            it.step.name,
            it.notificationAccessGranted,
            it.cameraGranted,
            it.useManualCode,
            it.error?.name ?: "",
        )
    },
    restore = {
        OnboardingState(
            step = OnboardingStep.valueOf(it[0] as String),
            notificationAccessGranted = it[1] as Boolean,
            cameraGranted = it[2] as Boolean,
            useManualCode = it[3] as Boolean,
            error = (it[4] as String).takeIf { name -> name.isNotEmpty() }?.let(OnboardingError::valueOf),
        )
    },
)
