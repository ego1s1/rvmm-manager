package com.sciencekadard.rvmm.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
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
    BackHandler(enabled = step > 0) { step -= 1 }

    val device = state.device
    val microg = state.microg
    val release = microg.release
    val asset = remember(release, device.arch, hideIcon) {
        release?.let { MicroG.pickAsset(it, device, hideIcon) }
    }
    val download = asset?.let { state.downloads[it.key] }
    val running = download as? DownloadState.Running
    val failed = download as? DownloadState.Failed
    val defer = (step == 2 && !microg.installed) || (step == 3 && !canInstall)

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(totalSteps) { index ->
                val barColor by animateColorAsState(
                    targetValue = if (index <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    label = "stepBar",
                )
                Box(
                    modifier = Modifier
                        .height(4.dp)
                        .weight(1f)
                        .clip(RoundedCornerShape(2.dp))
                        .background(barColor),
                )
            }
        }

        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (fadeIn(tween(220, delayMillis = 40)) +
                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { dir * it / 10 }) togetherWith
                    (fadeOut(tween(140)) +
                        slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -dir * it / 12 })
            },
            label = "onboardingStep",
        ) { current ->
            val scroll = rememberLazyListState()
            LazyColumn(
                state = scroll,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            when (current) {
                0 -> {
                    item {
                        ManagerName()
                        Spacer(Modifier.height(16.dp))
                        StepHeader(
                            eyebrow = "Step 1 of $totalSteps",
                            title = "Set up your builds",
                            subtitle = "Find ReVanced and Morphe builds for your device, install them and track updates.",
                        )
                    }
                    item {
                        QuietCard {
                            Text("How it works", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(10.dp))
                            FeatureRow(
                                icon = Icons.Rounded.Download,
                                title = "Browse releases",
                                text = "Get builds from your repositories. You can turn each one on or off and add another GitHub repository.",
                            )
                            Spacer(Modifier.height(12.dp))
                            FeatureRow(
                                icon = Icons.Rounded.Smartphone,
                                title = "Choose a build",
                                text = "RVMM checks your CPU and root manager to suggest an APK or module.",
                            )
                            Spacer(Modifier.height(12.dp))
                            FeatureRow(
                                icon = Icons.Rounded.Update,
                                title = "Keep apps current",
                                text = "Compare versions and get alerts when new builds arrive.",
                            )
                        }
                    }
                    item {
                        QuietCard {
                            Text("Before you start", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Connect to the internet to fetch releases. APKs install directly. Root modules need Magisk, KernelSU or APatch.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                1 -> {
                    item {
                        StepHeader(
                            eyebrow = "Step 2 of $totalSteps",
                            title = "Your device",
                            subtitle = "RVMM uses these details to recommend compatible files.",
                        )
                    }
                    item {
                        QuietCard {
                            InfoRow("Hardware", device.hardwareLabel)
                            InfoRow("Android", "${device.androidRelease} (API ${device.sdkInt})")
                            InfoRow("CPU", device.archSummary)
                            InfoRow("Root manager", device.rootManager ?: "Not detected")
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Suggested build",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${if (device.isRootLikely) "Root module" else "Non-root APK"} • ${shortArch(device.arch)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    item {
                        QuietCard {
                            Text("Why this matters", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (device.isRootLikely) {
                                    "${device.rootManager} was found, so the app suggests root modules first. Modules open in your root manager to install. You can still install a non-root APK for any app."
                                } else {
                                    "No root manager was found, so the app suggests non-root APKs. They install like normal apps. If you install Magisk or KernelSU later, restart the app to see modules first."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    item {
                        Text(
                            "You can see these details again in Settings and on the Builds tab.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
                2 -> {
                    item {
                        StepHeader(
                            eyebrow = "Step 3 of $totalSteps",
                            title = "Set up MicroG",
                            subtitle = "MicroG is required for Morphe builds. It lets patched apps use Google sign-in without Google Play services.",
                        )
                    }
                    item {
                        QuietCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusDot(
                                    color = if (microg.installed) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    when {
                                        state.installing == MicroG.LABEL -> "Waiting for Android"
                                        !microg.installed -> "MicroG is not installed"
                                        microg.hasUpdate -> "Installed • update available"
                                        else -> "Installed and ready"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (microg.installed) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                            Spacer(Modifier.height(8.dp))
                            InfoRow(
                                "Installed version",
                                microg.installedVersion?.let { "v$it" } ?: "Not installed",
                                mono = microg.installedVersion != null,
                            )
                            InfoRow(
                                "Latest version",
                                release?.let { "v${it.version}" } ?: if (microg.loading) "Loading" else "Unknown",
                                mono = release != null,
                            )
                            InfoRow("Source", MicroG.REPO, mono = true)
                            if (asset != null) {
                                InfoRow(
                                    "File for this phone",
                                    "${MicroG.assetArchLabel(asset)} • ${formatBytes(asset.sizeBytes)}",
                                )
                            }

                            if (microg.error != null) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    microg.error ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            if (running != null) {
                                Spacer(Modifier.height(12.dp))
                                DownloadProgress(running) { onCancelDownload(asset.key) }
                            } else if (failed != null) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Download failed: ${failed.error}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            when {
                                running != null || state.installing == MicroG.LABEL -> Unit
                                release == null -> OutlinedButton(
                                    onClick = onRefreshMicroG,
                                    enabled = !microg.loading,
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text(if (microg.loading) "Loading MicroG release" else "Load MicroG release")
                                }
                                microg.installed && !microg.hasUpdate -> {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = onOpenMicroG,
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        ) {
                                            Text("Open MicroG")
                                        }
                                        TextButton(onClick = onRefreshMicroG) {
                                            Text("Check again", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                asset == null -> Text(
                                    "No compatible file for this icon choice. Try the other variant.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onInstallMicroG(hideIcon) },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    ) {
                                        Text(if (microg.installed) "Update MicroG" else "Install MicroG")
                                    }
                                    TextButton(onClick = onRefreshMicroG, enabled = !microg.loading) {
                                        Text("Refresh", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        QuietCard {
                            Text("Variant", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Choose whether MicroG appears in your app drawer. RVMM selects the matching CPU version.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChoiceChip(
                                    text = "Show icon",
                                    selected = !hideIcon,
                                    enabled = running == null && state.installing != MicroG.LABEL,
                                    onClick = { hideIcon = false },
                                )
                                ChoiceChip(
                                    text = "Hide icon",
                                    selected = hideIcon,
                                    enabled = running == null && state.installing != MicroG.LABEL,
                                    onClick = { hideIcon = true },
                                )
                            }
                            if (hideIcon) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "With the icon hidden, open MicroG from the system app list or from Settings in this app.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    item {
                        QuietCard {
                            Text(
                                "MicroG is free and open source, made by Morphe. The app only downloads the official APK from GitHub.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            TextButton(
                                onClick = { runCatching { uriHandler.openUri(release?.htmlUrl ?: MicroG.RELEASES_URL) } },
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                            ) {
                                Text("Open MicroG on GitHub")
                            }
                        }
                    }
                }
                else -> {
                    item {
                        StepHeader(
                            eyebrow = "Step 4 of $totalSteps",
                            title = "Permissions",
                            subtitle = "Two permissions make installs and update alerts work. You can change them later in Settings.",
                        )
                    }
                    item {
                        PermissionCard(
                            title = "Install unknown apps",
                            tag = "For APKs",
                            description = "Lets RVMM Manager open the system installer for downloaded APKs. Modules open in your root manager and do not need this.",
                            granted = canInstall,
                            actionLabel = "Allow",
                            onAction = { InstallManager.openInstallPermissionSettings(context) },
                        )
                    }
                    item {
                        PermissionCard(
                            title = "Notifications",
                            tag = "Optional",
                            description = "Tells you when a new build is published and when downloads or installs finish. The app works without it.",
                            granted = notificationsOk,
                            actionLabel = "Allow",
                            onAction = {
                                if (Build.VERSION.SDK_INT >= 33) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    openNotificationSettings(context)
                                }
                            },
                        )
                    }
                    item {
                        QuietCard {
                            Text("Ready to start", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Tap Finish setup to open the Builds tab. You can add repositories, change the theme, and run this guide again from Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    item {
                        QuietCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("Automatic app updates", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "When the app finds APK updates, it downloads them and opens the installer. Modules still open in your root manager.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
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

        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                if (defer) {
                    Text(
                        if (step == 2) "You can install MicroG later from Builds"
                        else "Android will ask for install access when you install an APK",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (step > 0) {
                        TextButton(onClick = { step -= 1 }) { Text("Back") }
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { if (step == totalSteps - 1) onComplete() else step += 1 },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Text(
                            when (step) {
                                0 -> "Get started"
                                2 -> if (defer) "Skip MicroG" else "Continue"
                                totalSteps - 1 -> if (defer) "Finish for now" else "Finish setup"
                                else -> "Continue"
                            },
                        )
                    }
                }

            }
        }
    }
}

@Composable
private fun StepHeader(eyebrow: String, title: String, subtitle: String) {
    Column {
        Text(eyebrow, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 1.dp).size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    tag: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    QuietCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                tag,
                style = MaterialTheme.typography.labelSmall,
                color = if (tag == "Required") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot(
                color = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (granted) "Allowed" else "Not allowed",
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
