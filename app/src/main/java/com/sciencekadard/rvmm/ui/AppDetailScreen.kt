package com.sciencekadard.rvmm.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sciencekadard.rvmm.data.AppInfo
import com.sciencekadard.rvmm.data.AppVariant
import com.sciencekadard.rvmm.data.AppVersion
import com.sciencekadard.rvmm.data.AssetInfo
import com.sciencekadard.rvmm.data.AssetKind
import com.sciencekadard.rvmm.data.DeviceInfo
import com.sciencekadard.rvmm.data.DownloadState
import com.sciencekadard.rvmm.data.ReleaseParser
import com.sciencekadard.rvmm.data.shortArch
import com.sciencekadard.rvmm.data.suggestVariant

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDetailScreen(
    app: AppInfo,
    siblings: List<AppInfo> = emptyList(),
    state: UiState,
    onBack: () -> Unit,
    onInstallSuggested: (AppInfo) -> Unit,
    onInstallAsset: (AppInfo, AssetKind, AssetInfo) -> Unit,
    onCancelDownload: (String) -> Unit,
    onOpenApp: (AppInfo) -> Unit,
    onUninstall: (AppInfo) -> Unit,
) {
    BackHandler(onBack = onBack)
    val uriHandler = LocalUriHandler.current
    val device = state.device
    val members = remember(app.appId, siblings) {
        (listOf(app) + siblings).distinctBy { it.appId }.sortedBy { it.experimental }
    }
    var streamId by rememberSaveable(app.appId) { mutableStateOf(app.appId) }
    val selected = members.firstOrNull { it.appId == streamId } ?: app
    val current = ReleaseParser.installedVersion(selected, state.installed)
    val update = state.showsUpdate(selected)
    val suggestion = suggestVariant(selected, device)
    val history = remember(selected.appId, state.releases) {
        ReleaseParser.appHistory(state.releases, selected.appId)
    }

    val enter = rememberEnterProgress()
    val enterOffset = with(LocalDensity.current) { 20.dp.toPx() }
    Column(Modifier.fillMaxSize().graphicsLayer {
        alpha = enter
        translationY = (1f - enter) * enterOffset
    }) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = selected.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { runCatching { uriHandler.openUri(selected.releaseHtmlUrl) } }) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open release on GitHub")
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (members.size > 1) {
                item {
                    Column {
                        Text(
                            "Choose build",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            members.forEach { member ->
                                ChoiceChip(
                                    text = buildLabel(member),
                                    selected = member.appId == selected.appId,
                                    onClick = { streamId = member.appId },
                                )
                            }
                        }
                    }
                }
            }
            item {
                IdentityCard(
                    app = selected,
                    icon = state.icons[selected.appId] ?: state.icons[app.appId],
                    installedPackage = state.installed[selected.appId]?.packageName,
                    current = current,
                    update = update,
                    onOpenApp = onOpenApp,
                    onUninstall = onUninstall,
                )
            }
            item {
                if (state.optionFor(suggestion?.asset)?.eligible == false) {
                    QuietCard {
                        Text("Incompatible update", style = MaterialTheme.typography.titleSmall)
                        Text("This APK cannot update your installed app in place. Compare sources in Updates.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item { SectionTitle("Files") }
            if (selected.hasApk) {
                item {
                    KindCard(selected, AssetKind.APK, state, suggestion, onInstallAsset, onCancelDownload)
                }
            }
            if (selected.hasModule) {
                item {
                    KindCard(selected, AssetKind.MODULE, state, suggestion, onInstallAsset, onCancelDownload)
                }
            }
            item {
                SectionTitle(
                    text = "Version history",
                    trailing = {
                        if (history.size > 1) {
                            Text(
                                "${history.size} versions",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
            }
            items(history, key = { "history-" + it.releaseTag }) { entry ->
                Box(Modifier.animateItem()) {
                VersionCard(
                    app = selected,
                    entry = entry,
                    isLatest = history.firstOrNull() == entry,
                    downloads = state.downloads,
                    state = state,
                    onInstallAsset = onInstallAsset,
                    onCancel = onCancelDownload,
                )
                }
            }
            item { SectionTitle("Release notes") }
            item { NotesCard(selected) { runCatching { uriHandler.openUri(selected.releaseHtmlUrl) } } }
        }
    }
}

@Composable
private fun IdentityCard(
    app: AppInfo,
    icon: Bitmap?,
    installedPackage: String?,
    current: String?,
    update: Boolean,
    onOpenApp: (AppInfo) -> Unit,
    onUninstall: (AppInfo) -> Unit,
) {
    QuietCard(padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(appId = app.appId, size = 52.dp, icon = icon)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(app.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(2.dp))
                Text(
                    listOfNotNull(
                        app.brand,
                        app.repo.takeIf { it.isNotBlank() },
                        installedPackage ?: app.apkPackage ?: app.packageName ?: "package unknown",
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        when {
            update && current != null -> VersionChange(current, app.version)
            current != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(8.dp))
                Text("Installed", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(8.dp))
                Text(
                    "v$current",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> Text("Not installed", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (current != null && app.packageName != null) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onOpenApp(app) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Open app")
                }
                TextButton(onClick = { onUninstall(app) }) {
                    Text("Uninstall", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        Spacer(Modifier.height(12.dp))
        InfoRow("Latest version", "v${app.version}", mono = true)
        InfoRow("Published", formatDateTime(app.publishedAt))
        InfoRow("Release", app.releaseTag, mono = true)
        app.variants.firstOrNull()?.asset?.source?.takeIf { it.isNotBlank() }?.let { InfoRow("Source", it) }
    }
}

@Composable
private fun KindCard(
    app: AppInfo,
    kind: AssetKind,
    state: UiState,
    suggestion: AppVariant?,
    onInstallAsset: (AppInfo, AssetKind, AssetInfo) -> Unit,
    onCancel: (String) -> Unit,
) {
    QuietCard {
        Text(kind.longLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(2.dp))
        Text(
            if (kind == AssetKind.APK) "Installs without root" else "Opens in Magisk or KernelSU",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        val variants = app.variantsOf(kind)
        variants.forEachIndexed { index, variant ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                )
            }
            VariantRow(
                variant = variant,
                primary = index == 0,
                compatible = state.device.supportsArch(variant.arch),
                blocked = state.optionFor(variant.asset)?.eligible == false,
                download = state.downloads[variant.asset.key],
                onInstall = { onInstallAsset(app, kind, variant.asset) },
                onCancel = { onCancel(variant.asset.key) },
            )
        }
    }
}

@Composable
private fun VariantRow(
    variant: AppVariant,
    primary: Boolean,
    compatible: Boolean,
    blocked: Boolean,
    download: DownloadState?,
    onInstall: () -> Unit,
    onCancel: () -> Unit,
) {
    val asset = variant.asset
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        shortArch(variant.arch),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (blocked) {
                        Spacer(Modifier.width(8.dp))
                        Text("Incompatible", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (!compatible) {
                        Spacer(Modifier.width(8.dp))
                        Text("Different CPU", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(2.dp))
                val meta = buildString {
                    append(formatBytes(asset.sizeBytes))
                    when (download) {
                        is DownloadState.Running -> append(" • downloading ${(download.percent * 100).toInt()}%")
                        is DownloadState.Completed -> append(" • downloaded")
                        is DownloadState.Failed -> append(" • failed")
                        null -> Unit
                    }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (download is DownloadState.Failed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Spacer(Modifier.width(12.dp))
            if ((!blocked && compatible) || download is DownloadState.Running) when (download) {
                is DownloadState.Running -> TextButton(onClick = onCancel) {
                    Text("Cancel", style = MaterialTheme.typography.labelMedium)
                }
                is DownloadState.Failed -> ActionButton("Retry", primary = primary, onClick = onInstall)
                is DownloadState.Completed -> ActionButton(
                    if (variant.kind == AssetKind.APK) "Install" else "Open",
                    primary = primary,
                    onClick = onInstall,
                )
                null -> ActionButton(
                    if (variant.kind == AssetKind.APK) "Install" else "Open module",
                    primary = primary,
                    onClick = onInstall,
                )
            }
        }
        if (download is DownloadState.Running) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { download.percent },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        }
    }
}

@Composable
private fun ActionButton(label: String, primary: Boolean, onClick: () -> Unit) {
    val padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    val shape = RoundedCornerShape(12.dp)
    if (primary) {
        Button(onClick = onClick, shape = shape, contentPadding = padding) {
            Text(label)
        }
    } else {
        OutlinedButton(onClick = onClick, shape = shape, contentPadding = padding) {
            Text(label)
        }
    }
}

@Composable
private fun VersionCard(
    app: AppInfo,
    entry: AppVersion,
    isLatest: Boolean,
    downloads: Map<String, DownloadState>,
    state: UiState,
    onInstallAsset: (AppInfo, AssetKind, AssetInfo) -> Unit,
    onCancel: (String) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    var expanded by rememberSaveable(entry.releaseTag) { mutableStateOf(isLatest) }
    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "versionChevron",
    )
    QuietCard {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "v${entry.version}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (isLatest) {
                        Spacer(Modifier.width(8.dp))
                        Text("Latest", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "Release ${entry.releaseTag} • ${formatDateTime(entry.publishedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Hide files" else "Show files",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(chevron),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(140)),
        ) {
            Column {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(Modifier.height(4.dp))
            entry.variants.forEach { variant ->
                val download = downloads[variant.asset.key]
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${variant.kind.label} · ${shortArch(variant.arch)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val meta = buildString {
                            append(formatBytes(variant.asset.sizeBytes))
                            if (download is DownloadState.Running) {
                                append(" • ${(download.percent * 100).toInt()}%")
                            }
                            if (download is DownloadState.Completed) append(" • downloaded")
                        }
                        Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (download is DownloadState.Running) {
                        TextButton(onClick = { onCancel(variant.asset.key) }) {
                            Text("Cancel", style = MaterialTheme.typography.labelMedium)
                        }
                    } else if (state.optionFor(variant.asset)?.eligible == false) {
                        Text("Incompatible", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    } else if (!state.device.supportsArch(variant.arch)) {
                        Text("Different CPU", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    } else {
                        ActionButton(
                            label = if (variant.kind == AssetKind.MODULE) "Open module" else "Install APK",
                            primary = false,
                            onClick = { onInstallAsset(app, variant.kind, variant.asset) },
                        )
                    }
                }
                if (download is DownloadState.Running) {
                    LinearProgressIndicator(
                        progress = { download.percent },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }
            if (entry.appliedPatches.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Applied patches: ${entry.appliedPatches.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (entry.patches.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                entry.patches.forEach { patch ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(patch.source, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                patch.artifact,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (patch.changelogUrl != null) {
                            TextButton(
                                onClick = { runCatching { uriHandler.openUri(patch.changelogUrl) } },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text("Changelog", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun NotesCard(app: AppInfo, onOpen: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    QuietCard {
        Text("Release ${app.releaseTag}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(2.dp))
        Text(
            "Published ${formatDateTime(app.publishedAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (app.notes.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                "App versions in this release",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            app.notes.forEach { note ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(note.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    Text(
                        note.version,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        if (app.patches.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Patch bundles",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            app.patches.forEach { patch ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(patch.source, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            patch.artifact,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (patch.changelogUrl != null) {
                        TextButton(
                            onClick = { runCatching { uriHandler.openUri(patch.changelogUrl) } },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text("Changelog", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        if (app.appliedPatches.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Applied patches",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                app.appliedPatches.joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (app.cli.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            app.cli.forEach { cli ->
                Text(
                    "CLI  $cli",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("Open release on GitHub")
        }
    }
}
