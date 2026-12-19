package com.sciencekadard.rvmm.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sciencekadard.rvmm.data.DownloadState
import com.sciencekadard.rvmm.data.InstallManager
import com.sciencekadard.rvmm.data.MicroG
import com.sciencekadard.rvmm.data.shortArch
import com.sciencekadard.rvmm.ui.theme.AppHaptic
import com.sciencekadard.rvmm.ui.theme.LocalExpressiveMotionEnabled
import com.sciencekadard.rvmm.ui.theme.RVMMMotion
import com.sciencekadard.rvmm.ui.theme.rememberAppHaptics

private fun notificationsAllowed(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= 33) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return false
    }
    return NotificationManagerCompat.from(context).areNotificationsEnabled()
}

private fun openNotificationSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        // Settings screen not available.
    }
}

@Composable
fun OnboardingScreen(
    state: UiState,
    initialStep: Int = 0,
    onComplete: () -> Unit,
    onInstallMicroG: (Boolean) -> Unit,
    onRefreshMicroG: () -> Unit,
    onOpenMicroG: () -> Unit,
    onCancelDownload: (String) -> Unit,
    onAutoUpdate: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val totalSteps = 4
    var step by rememberSaveable(initialStep) { mutableStateOf(initialStep.coerceIn(0, totalSteps - 1)) }
    var hideIcon by rememberSaveable { mutableStateOf(state.settings.microgHideIcon) }
    var canInstall by remember { mutableStateOf(InstallManager.canInstallPackages(context)) }
    var notificationsOk by remember { mutableStateOf(notificationsAllowed(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsOk = granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canInstall = InstallManager.canInstallPackages(context)
                notificationsOk = notificationsAllowed(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val backState = rememberPredictiveBackState(enabled = step > 0) { step -= 1 }
    val peekingPrevious = step > 0 && backState.active
    val expressiveMotion = LocalExpressiveMotionEnabled.current

    val microg = state.microg
    val release = microg.release
    val defer = (step == 2 && !microg.installed) || (step == 3 && !canInstall)
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
    ) {
        // Step progress indicator clearly below the status bar.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(totalSteps) { index ->
                val barColor by animateColorAsState(
                    targetValue = if (index <= step) colors.primary else colors.surfaceContainerHighest,
                    animationSpec = if (expressiveMotion) RVMMMotion.defaultEffectsSpec() else RVMMMotion.calmFadeSpec(),
                    label = "stepBar",
                )
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .weight(1f)
                        .clip(CircleShape)
                        .background(barColor),
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (peekingPrevious) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background)
                        .predictiveBackUnderlay(backState.progress, backState.direction, backState.exitProgress),
                ) {
                    OnboardingStepContent(
                        current = step - 1,
                        state = state,
                        hideIcon = hideIcon,
                        onHideIconChange = { hideIcon = it },
                        canInstall = canInstall,
                        notificationsOk = notificationsOk,
                        onInstallMicroG = onInstallMicroG,
                        onRefreshMicroG = onRefreshMicroG,
                        onOpenMicroG = onOpenMicroG,
                        onCancelDownload = onCancelDownload,
                        onAutoUpdate = onAutoUpdate,
                        onRequestInstallPermission = { InstallManager.openInstallPermissionSettings(context) },
                        onRequestNotifications = {
                            if (Build.VERSION.SDK_INT >= 33) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                openNotificationSettings(context)
                            }
                        },
                        onOpenMicroGReleases = {
                            runCatching { uriHandler.openUri(release?.htmlUrl ?: MicroG.RELEASES_URL) }
                        },
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.14f * (1f - backState.progress))),
                )
            }

            AnimatedContent(
                targetState = step,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (peekingPrevious) {
                            Modifier
                                .predictiveBackSurface(
                                    pull = backState.progress,
                                    direction = backState.direction,
                                    touchY = backState.touchY,
                                    exitProgress = backState.exitProgress,
                                    borderColor = colors.outlineVariant,
                                )
                                .background(colors.background)
                        } else {
                            Modifier
                        },
                    ),
                transitionSpec = {
                    if (!expressiveMotion) {
                        fadeIn(RVMMMotion.calmFadeSpec()) togetherWith fadeOut(RVMMMotion.calmFadeSpec())
                    } else {
                        val dir = if (targetState > initialState) 1 else -1
                        (fadeIn(RVMMMotion.tabEnterSpec()) +
                            slideInHorizontally(RVMMMotion.fastSpatialSpec()) { dir * it / 10 }) togetherWith
                            (fadeOut(RVMMMotion.tabExitSpec()) +
                                slideOutHorizontally(RVMMMotion.tabExitSpec()) { -dir * it / 12 })
                    }
                },
                label = "onboardingStep",
            ) { current ->
                OnboardingStepContent(
                    current = current,
                    state = state,
                    hideIcon = hideIcon,
                    onHideIconChange = { hideIcon = it },
                    canInstall = canInstall,
                    notificationsOk = notificationsOk,
                    onInstallMicroG = onInstallMicroG,
                    onRefreshMicroG = onRefreshMicroG,
                    onOpenMicroG = onOpenMicroG,
                    onCancelDownload = onCancelDownload,
                    onAutoUpdate = onAutoUpdate,
                    onRequestInstallPermission = { InstallManager.openInstallPermissionSettings(context) },
                    onRequestNotifications = {
                        if (Build.VERSION.SDK_INT >= 33) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openNotificationSettings(context)
                        }
                    },
                    onOpenMicroGReleases = {
                        runCatching { uriHandler.openUri(release?.htmlUrl ?: MicroG.RELEASES_URL) }
                    },
                )
            }
        }

        Surface(
            color = colors.background,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (step > 0) {
                    ExpressiveTextButton(onClick = { step -= 1 }) { Text("Back") }
                }
                Spacer(Modifier.weight(1f))
                ExpressivePrimaryButton(
                    onClick = { if (step == totalSteps - 1) onComplete() else step += 1 },
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                ) {
                    Text(
                        when (step) {
                            0 -> "Get started"
                            2 -> if (defer) "Skip" else "Continue"
                            totalSteps - 1 -> if (defer) "Skip & finish" else "Finish"
                            else -> "Continue"
                        },
                        style = type.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingStepContent(
    current: Int,
    state: UiState,
    hideIcon: Boolean,
    onHideIconChange: (Boolean) -> Unit,
    canInstall: Boolean,
    notificationsOk: Boolean,
    onInstallMicroG: (Boolean) -> Unit,
    onRefreshMicroG: () -> Unit,
    onOpenMicroG: () -> Unit,
    onCancelDownload: (String) -> Unit,
    onAutoUpdate: (Boolean) -> Unit,
    onRequestInstallPermission: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenMicroGReleases: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val device = state.device
    val microg = state.microg
    val release = microg.release
    val asset = remember(release, device.arch, hideIcon) {
        release?.let { MicroG.pickAsset(it, device, hideIcon) }
    }
    val download = asset?.let { state.downloads[it.key] }
    val running = download as? DownloadState.Running
    val failed = download as? DownloadState.Failed
    val scroll = rememberLazyListState()

    LazyColumn(
        state = scroll,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (current) {
            0 -> {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = colors.primaryContainer,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ManagerLogo(Modifier.size(36.dp))
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                        Text(
                            "RVMM Manager",
                            style = type.displaySmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.onBackground,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Install and update patched apps for your device.",
                            style = type.bodyLarge,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                item {
                    QuietCard(padding = 20.dp) {
                        FeatureItem(
                            icon = Icons.Rounded.Download,
                            title = "Browse builds",
                            text = "From your GitHub repositories",
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 16.dp),
                            color = colors.outlineVariant.copy(alpha = 0.5f),
                        )
                        FeatureItem(
                            icon = Icons.Rounded.Smartphone,
                            title = "Device-matched",
                            text = "Auto-picks APK or root module",
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 16.dp),
                            color = colors.outlineVariant.copy(alpha = 0.5f),
                        )
                        FeatureItem(
                            icon = Icons.Rounded.Update,
                            title = "Stay updated",
                            text = "Track new releases automatically",
                        )
                    }
                }
            }

            1 -> {
                item {
                    StepHeader(
                        title = "Your device",
                        subtitle = "Used to recommend compatible builds.",
                    )
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = colors.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Smartphone,
                                contentDescription = null,
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text(
                                    "Recommended",
                                    style = type.labelMedium,
                                    color = colors.onPrimaryContainer.copy(alpha = 0.78f),
                                )
                                Text(
                                    "${if (device.isRootLikely) "Root module" else "Non-root APK"} · ${shortArch(device.arch)}",
                                    style = type.titleLarge,
                                    color = colors.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
                item {
                    QuietCard(padding = 20.dp) {
                        InfoRow("Hardware", device.hardwareLabel)
                        Spacer(Modifier.height(6.dp))
                        InfoRow("Android", "${device.androidRelease} (API ${device.sdkInt})")
                        Spacer(Modifier.height(6.dp))
                        InfoRow("CPU", device.archSummary)
                        Spacer(Modifier.height(6.dp))
                        InfoRow("Root", device.rootManager ?: "None")
                    }
                }
            }

            2 -> {
                item {
                    StepHeader(
                        title = "MicroG",
                        subtitle = "Required for Google sign-in in Morphe builds.",
                    )
                }
                item {
                    QuietCard(padding = 20.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusDot(
                                color = if (microg.installed) colors.secondary else colors.primary,
                                size = 10.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                when {
                                    state.installing == MicroG.LABEL -> "Installing…"
                                    !microg.installed -> "Not installed"
                                    microg.hasUpdate -> "Update available"
                                    else -> "Ready"
                                },
                                style = type.titleMedium,
                                color = if (microg.installed) colors.secondary else colors.primary,
                            )
                            Spacer(Modifier.weight(1f))
                            if (release != null) {
                                Text(
                                    "v${release.version}",
                                    style = type.labelLarge,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                        if (asset != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${MicroG.assetArchLabel(asset)} · ${formatBytes(asset.sizeBytes)}",
                                style = type.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        if (microg.error != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(microg.error, style = type.bodySmall, color = colors.error)
                        }
                        if (running != null) {
                            Spacer(Modifier.height(14.dp))
                            DownloadProgress(running) { onCancelDownload(asset.key) }
                        } else if (failed != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(failed.error, style = type.bodySmall, color = colors.error)
                        }
                        Spacer(Modifier.height(16.dp))
                        when {
                            running != null || state.installing == MicroG.LABEL -> Unit
                            release == null -> ExpressiveOutlinedButton(
                                onClick = onRefreshMicroG,
                                enabled = !microg.loading,
                            ) {
                                Text(if (microg.loading) "Loading…" else "Load release")
                            }
                            microg.installed && !microg.hasUpdate -> FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ExpressiveOutlinedButton(onClick = onOpenMicroG) {
                                    Text("Open MicroG")
                                }
                                ExpressiveTextButton(onClick = onRefreshMicroG) {
                                    Text("Recheck")
                                }
                            }
                            asset == null -> Text(
                                "No matching file for this variant.",
                                style = type.bodySmall,
                                color = colors.error,
                            )
                            else -> FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ExpressivePrimaryButton(
                                    onClick = { onInstallMicroG(hideIcon) },
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                                ) {
                                    Text(if (microg.installed) "Update" else "Install")
                                }
                                ExpressiveTextButton(onClick = onRefreshMicroG, enabled = !microg.loading) {
                                    Text("Refresh")
                                }
                            }
                        }
                    }
                }
                item {
                    QuietCard(padding = 20.dp) {
                        Text("App drawer icon", style = type.titleSmall, color = colors.onSurface)
                        Spacer(Modifier.height(12.dp))
                        ExpressiveChoiceGroup(
                            options = listOf(ChoiceOption("Show icon"), ChoiceOption("Hide icon")),
                            selectedIndex = if (hideIcon) 1 else 0,
                            enabled = running == null && state.installing != MicroG.LABEL,
                            onSelect = { onHideIconChange(it == 1) },
                        )
                    }
                }
                item {
                    ExpressiveTextButton(
                        onClick = onOpenMicroGReleases,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    ) {
                        Text("View on GitHub")
                    }
                }
            }

            else -> {
                item {
                    StepHeader(
                        title = "Permissions",
                        subtitle = "Enable installs and update alerts.",
                    )
                }
                item {
                    PermissionCard(
                        icon = Icons.Rounded.Security,
                        title = "Install apps",
                        description = "Open Android installer for APKs",
                        granted = canInstall,
                        actionLabel = "Allow",
                        onAction = onRequestInstallPermission,
                    )
                }
                item {
                    PermissionCard(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications",
                        description = "New build and download alerts",
                        granted = notificationsOk,
                        actionLabel = "Allow",
                        onAction = onRequestNotifications,
                    )
                }
                item {
                    QuietCard(padding = 20.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                Text("Auto-update APKs", style = type.titleSmall, color = colors.onSurface)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Download and prompt installer on check",
                                    style = type.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            ExpressiveSwitch(
                                checked = state.settings.autoUpdate,
                                onCheckedChange = onAutoUpdate,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepHeader(title: String, subtitle: String) {
    Column(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FeatureItem(icon: ImageVector, title: String, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = CircleShape,
            color = colors.secondaryContainer,
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.onSecondaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    QuietCard(padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = if (granted) colors.secondaryContainer else colors.surfaceContainerHigh,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                        contentDescription = null,
                        tint = if (granted) colors.secondary else colors.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            if (granted) {
                Text(
                    "Allowed",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.secondary,
                )
            } else {
                ExpressivePrimaryButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
