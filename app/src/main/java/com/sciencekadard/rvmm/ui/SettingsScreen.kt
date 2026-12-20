package com.sciencekadard.rvmm.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sciencekadard.rvmm.BuildConfig
import com.sciencekadard.rvmm.data.AppColorScheme
import com.sciencekadard.rvmm.data.DownloadState
import com.sciencekadard.rvmm.data.shortArch
import com.sciencekadard.rvmm.ui.theme.AppHaptic
import com.sciencekadard.rvmm.ui.theme.rememberAppHaptics

private fun notificationPermissionGranted(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 33) return true
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: UiState,
    onTheme: (String) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onColorScheme: (AppColorScheme) -> Unit,
    onAmoled: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onNotifications: (Boolean) -> Unit,
    onNotifyRelease: (Boolean) -> Unit,
    onNotifyDownloads: (Boolean) -> Unit,
    onAutoCheckHours: (Int) -> Unit,
    onClearCache: () -> Unit,
    onDeleteDownloads: () -> Unit,
    onOpenRepos: () -> Unit,
    onOpenOnboarding: (Int) -> Unit,
    onAutoUpdate: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberAppHaptics()
    var permissionGranted by remember { mutableStateOf(notificationPermissionGranted(context)) }
    var systemEnabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> permissionGranted = granted }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = notificationPermissionGranted(context)
                systemEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var confirmDeletion by rememberSaveable { mutableStateOf(false) }
    if (confirmDeletion) {
        AlertDialog(
            onDismissRequest = { confirmDeletion = false },
            icon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete downloaded files?") },
            text = { Text("Removes saved APKs and modules from RVMM. Installed apps stay untouched.") },
            confirmButton = {
                ExpressiveTextButton(
                    onClick = {
                        confirmDeletion = false
                        onDeleteDownloads()
                    },
                    haptic = AppHaptic.Warning,
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                ExpressiveTextButton(onClick = { confirmDeletion = false }) { Text("Cancel") }
            },
        )
    }

    val settings = state.settings
    val device = state.device
    val autoOptions = remember {
        listOf(
            0 to "Off",
            1 to "Every 1h",
            3 to "Every 3h",
            6 to "Every 6h",
            12 to "Every 12h",
            24 to "Every 24h",
        )
    }
    val currentIntervalLabel = autoOptions.firstOrNull { it.first == settings.autoCheckHours }?.second ?: "Every 6h"
    var intervalMenuOpen by remember { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val colors = MaterialTheme.colorScheme

    Scaffold(
        containerColor = colors.background,
        topBar = {
            ExpressiveCollapsingTopBar(
                title = "Settings & about",
                subtitle = "Updates, sources, theme, and app info",
                scrollBehavior = scrollBehavior,
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 1. Repositories (Primary action group)
            item {
                SettingsGroupHeader("Sources")
                SettingsGroup {
                    SettingsActionRow(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Repositories",
                        subtitle = "${state.repos.size} saved · ${state.enabledRepos.size} enabled",
                        onClick = onOpenRepos,
                        badge = true,
                    )
                }
            }

            // 2. Updates & Notifications
            item {
                SettingsGroupHeader("Updates & Notifications")
                if (Build.VERSION.SDK_INT >= 33 && !permissionGranted) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = colors.secondaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, colors.secondary.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = colors.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Allow notifications",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSecondaryContainer,
                                )
                                Text(
                                    "Needed for update alerts on Android 13+",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSecondaryContainer.copy(alpha = 0.8f),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            ExpressivePrimaryButton(
                                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            ) {
                                Text("Allow")
                            }
                        }
                    }
                }
                if (!systemEnabled) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = colors.errorContainer.copy(alpha = 0.32f),
                        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    ) {
                        Text(
                            "Notifications are turned off in system settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
                SettingsGroup {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications",
                        subtitle = "Master switch for alerts",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = onNotifications,
                    )
                    SettingsRowGap()
                    SettingsSwitchRow(
                        icon = Icons.Rounded.SystemUpdateAlt,
                        title = "New release alerts",
                        subtitle = "When a build is published",
                        checked = settings.notifyNewRelease && settings.notificationsEnabled,
                        enabled = settings.notificationsEnabled,
                        onCheckedChange = onNotifyRelease,
                    )
                    SettingsRowGap()
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Download,
                        title = "Download & install alerts",
                        subtitle = "Progress and completion status",
                        checked = settings.notifyDownloads && settings.notificationsEnabled,
                        enabled = settings.notificationsEnabled,
                        onCheckedChange = onNotifyDownloads,
                    )
                    SettingsRowGap()
                    Box {
                        ListItem(
                            headlineContent = {
                                Text(
                                    "Background checks",
                                    color = if (settings.notificationsEnabled) colors.onSurface else colors.onSurface.copy(alpha = 0.5f),
                                )
                            },
                            supportingContent = {
                                Text(
                                    currentIntervalLabel,
                                    color = if (settings.notificationsEnabled) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.5f),
                                )
                            },
                            leadingContent = {
                                SettingsIconBox(
                                    icon = Icons.Rounded.Schedule,
                                    tint = if (settings.notificationsEnabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.4f),
                                )
                            },
                            trailingContent = {
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Choose interval",
                                    tint = if (settings.notificationsEnabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.4f),
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable(enabled = settings.notificationsEnabled) {
                                haptics(AppHaptic.Select)
                                intervalMenuOpen = true
                            },
                        )
                        ExpressiveDropdownMenu(
                            expanded = intervalMenuOpen,
                            onDismissRequest = { intervalMenuOpen = false },
                        ) {
                            autoOptions.forEach { (hours, label) ->
                                val selected = settings.autoCheckHours == hours
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            label,
                                            color = if (selected) colors.primary else colors.onSurface,
                                        )
                                    },
                                    leadingIcon = {
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, null, tint = colors.primary)
                                        }
                                    },
                                    onClick = {
                                        haptics(AppHaptic.Select)
                                        intervalMenuOpen = false
                                        onAutoCheckHours(hours)
                                    },
                                )
                            }
                        }
                    }
                    SettingsRowGap()
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Refresh,
                        title = "Auto-update APKs",
                        subtitle = "Download updates and open installer",
                        checked = settings.autoUpdate,
                        onCheckedChange = onAutoUpdate,
                    )
                    SettingsRowGap()
                    SettingsActionRow(
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        title = "System notification settings",
                        subtitle = "Channels and OS overrides",
                        onClick = {
                            runCatching {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }
                        },
                    )
                }
            }

            // 3. Device & MicroG
            item {
                SettingsGroupHeader("Device & MicroG")
                SettingsGroup {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = colors.primaryContainer.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = colors.primary.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.38f)),
                                modifier = Modifier.size(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Smartphone,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    device.hardwareLabel.ifBlank { "This device" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "Android ${device.androidRelease} (API ${device.sdkInt}) · ${device.suggestedKind.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onPrimaryContainer.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    SettingsRowGap()
                    ListItem(
                        headlineContent = { Text("Architecture") },
                        supportingContent = { Text(device.archSummary) },
                        leadingContent = { Icon(Icons.Rounded.Memory, null, tint = colors.onSurfaceVariant) },
                        trailingContent = {
                            Tag(shortArch(device.arch))
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                    SettingsRowGap()
                    ListItem(
                        headlineContent = { Text("Root manager") },
                        supportingContent = { Text(device.rootManager ?: "Not detected") },
                        leadingContent = { Icon(Icons.Rounded.Security, null, tint = colors.onSurfaceVariant) },
                        trailingContent = {
                            Tag(
                                if (device.rootManager != null) "Root" else "Non-root",
                                emphasized = device.rootManager != null,
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                    SettingsRowGap()
                    ListItem(
                        headlineContent = { Text("MicroG") },
                        supportingContent = {
                            Text(
                                when {
                                    !state.microg.installed -> "Required for Google sign-in"
                                    state.microg.hasUpdate -> "v${state.microg.installedVersion} → update available"
                                    else -> "Installed · v${state.microg.installedVersion}"
                                },
                                color = when {
                                    !state.microg.installed -> colors.error
                                    state.microg.hasUpdate -> colors.primary
                                    else -> colors.secondary
                                },
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = when {
                                    !state.microg.installed -> colors.error
                                    state.microg.hasUpdate -> colors.primary
                                    else -> colors.secondary
                                },
                            )
                        },
                        trailingContent = {
                            if (!state.microg.installed || state.microg.hasUpdate) {
                                ExpressiveTonalButton(
                                    onClick = { onOpenOnboarding(2) },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                ) {
                                    Text(if (state.microg.installed) "Update" else "Set up")
                                }
                            } else {
                                Tag("Ready", emphasized = true)
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }

            // 4. Storage & Data
            item {
                SettingsGroupHeader("Storage & Data")
                val busy = state.installing != null || state.downloads.values.any { it is DownloadState.Running }
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text("Active repositories") },
                        supportingContent = {
                            Text(
                                state.enabledRepos.joinToString(", ").ifBlank { "None" },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingContent = { Icon(Icons.Rounded.FolderOpen, null, tint = colors.onSurfaceVariant) },
                        trailingContent = { Tag("${state.enabledRepos.size}") },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                    SettingsRowGap()
                    ListItem(
                        headlineContent = { Text("Last checked") },
                        supportingContent = { Text(formatMillis(state.lastChecked)) },
                        leadingContent = { Icon(Icons.Rounded.Schedule, null, tint = colors.onSurfaceVariant) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                    SettingsRowGap()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ExpressiveTonalButton(
                            onClick = onClearCache,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear cache", maxLines = 1)
                        }
                        ExpressiveOutlinedButton(
                            onClick = { confirmDeletion = true },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                null,
                                tint = if (!busy) colors.error else colors.onSurface.copy(alpha = 0.38f),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Delete files",
                                color = if (!busy) colors.error else colors.onSurface.copy(alpha = 0.38f),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // 5. Appearance
            item {
                SettingsGroupHeader("Appearance")
                SettingsGroup {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        val themeModes = listOf(
                            "system" to ChoiceOption("System", Icons.Rounded.BrightnessAuto),
                            "light" to ChoiceOption("Light", Icons.Rounded.LightMode),
                            "dark" to ChoiceOption("Dark", Icons.Rounded.DarkMode),
                        )
                        ExpressiveChoiceGroup(
                            options = themeModes.map { it.second },
                            selectedIndex = themeModes.indexOfFirst { it.first == settings.themeMode }.coerceAtLeast(0),
                            onSelect = { onTheme(themeModes[it].first) },
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "Color scheme",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        SchemePickerRow(
                            settings = settings,
                            onDynamic = { onDynamicColor(true) },
                            onScheme = onColorScheme,
                        )
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SettingsRowGap()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Palette,
                            title = "Material You colors",
                            subtitle = "Match your wallpaper palette",
                            checked = settings.dynamicColor,
                            onCheckedChange = onDynamicColor,
                        )
                    }
                    SettingsRowGap()
                    SettingsSwitchRow(
                        icon = Icons.Rounded.DarkMode,
                        title = "AMOLED true black",
                        subtitle = "Pure black surfaces in dark mode",
                        checked = settings.amoled,
                        onCheckedChange = onAmoled,
                    )
                    SettingsRowGap()
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Vibration,
                        title = "Haptic feedback",
                        subtitle = "Tactile response on interactions",
                        checked = settings.hapticsEnabled,
                        onCheckedChange = onHaptics,
                    )
                }
            }

            // 6. About
            item {
                SettingsGroupHeader("About")
                SettingsGroup {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        ManagerName()
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Version ${BuildConfig.VERSION_NAME} · Material 3 Expressive",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    SettingsRowGap()
                    SettingsActionRow(
                        icon = Icons.Rounded.RestartAlt,
                        title = "Run setup again",
                        subtitle = "Re-open onboarding and MicroG guide",
                        onClick = { onOpenOnboarding(0) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainerLow.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.36f)),
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge),
    ) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SettingsRowGap() {
    androidx.compose.material3.HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
    )
}

@Composable
private fun SettingsIconBox(
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f),
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    badge: Boolean = false,
) {
    val haptics = rememberAppHaptics()
    val colors = MaterialTheme.colorScheme
    ListItem(
        headlineContent = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingContent = {
            if (badge) {
                SettingsIconBox(
                    icon = icon,
                    tint = colors.primary,
                    containerColor = colors.primaryContainer.copy(alpha = 0.35f),
                    borderColor = colors.primary.copy(alpha = 0.30f),
                )
            } else {
                SettingsIconBox(icon = icon)
            }
        },
        trailingContent = {
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable {
            haptics(AppHaptic.Select)
            onClick()
        },
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val haptics = rememberAppHaptics()
    val colors = MaterialTheme.colorScheme
    ListItem(
        headlineContent = {
            Text(
                title,
                color = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                subtitle,
                color = if (enabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = {
            SettingsIconBox(
                icon = icon,
                tint = if (enabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.4f),
            )
        },
        trailingContent = {
            ExpressiveSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = { next ->
                haptics(if (next) AppHaptic.ToggleOn else AppHaptic.ToggleOff)
                onCheckedChange(next)
            },
        ),
    )
}
