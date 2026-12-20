package com.sciencekadard.rvmm.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sciencekadard.rvmm.data.*
import com.sciencekadard.rvmm.ui.theme.AppHaptic
import com.sciencekadard.rvmm.ui.theme.rememberAppHaptics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onOpenRepos: () -> Unit,
    onOpenApp: (AppInfo) -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onInstallSuggested: (AppInfo) -> Unit,
    onInstallKind: (AppInfo, AssetKind) -> Unit,
    onInstallMicroG: (Boolean) -> Unit,
    onRefreshMicroG: () -> Unit,
    onOpenMicroG: () -> Unit,
    onCancelDownload: (String) -> Unit,
    onDeleteDownload: (String) -> Unit = {},
) {
    val sourcesKey = state.enabledRepos.joinToString("|")
    var query by rememberSaveable(sourcesKey) { mutableStateOf("") }
    var filter by rememberSaveable(sourcesKey) { mutableStateOf("All") }
    val list = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val haptics = rememberAppHaptics()
    val groups = remember(state.apps) { groupApps(state.apps) }
    val matches = remember(groups, query) {
        val term = query.trim()
        if (term.isEmpty()) groups
        else groups.filter { group ->
            group.members.any { app ->
                listOfNotNull(app.name, app.brand, app.variantLabel, app.appId, app.version, app.packageName, app.apkPackage)
                    .any { it.contains(term, ignoreCase = true) } ||
                    app.appliedPatches.any { it.contains(term, ignoreCase = true) } ||
                    app.patches.any { it.source.contains(term, true) || it.artifact.contains(term, true) }
            }
        }
    }
    val results = remember(matches, state.updates, state.installed, state.device) {
        linkedMapOf(
            "All" to matches,
            "APK" to matches.filter { group -> group.members.any { it.hasApk } },
            "Module" to matches.filter { group -> group.members.any { it.hasModule } },
            "Updates" to matches.filter { group -> group.members.any { state.showsUpdate(it) } },
        )
    }
    val activeFilter = filter.takeIf { it in results } ?: "All"
    val filtered = results.getValue(activeFilter)
    LaunchedEffect(activeFilter) {
        if (filter != activeFilter) filter = activeFilter
    }
    val installedGroups = remember(filtered, state.installed, state.updates, state.device) {
        filtered.filter { group ->
            group.members.any { ReleaseParser.installedVersion(it, state.installed) != null }
        }.sortedWith(
            compareByDescending<AppGroup> { group -> group.members.any(state::showsUpdate) }
                .thenBy { group -> group.members.firstOrNull()?.name.orEmpty() },
        )
    }
    val installedKeys = remember(installedGroups) { installedGroups.mapTo(hashSetOf()) { it.key } }
    val catalogGroups = remember(filtered, installedKeys) { filtered.filterNot { it.key in installedKeys } }
    val installedUpdates = remember(installedGroups, state.updates, state.installed, state.device) {
        installedGroups.count { group -> group.members.any(state::showsUpdate) }
    }
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        containerColor = colors.background,
        topBar = {
            ExpressiveCollapsingTopBar(
                title = "Builds",
                scrollBehavior = scrollBehavior,
                actions = {
                    val on = state.enabledRepos.size
                    val total = state.repos.size
                    Surface(
                        onClick = {
                            haptics(AppHaptic.Select)
                            onOpenRepos()
                        },
                        color = colors.secondaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Outlined.FolderOpen,
                                contentDescription = "Repositories",
                                modifier = Modifier.size(16.dp),
                                tint = colors.onSecondaryContainer,
                            )
                            if (total > 0) {
                                Text(
                                    "$on/$total",
                                    style = type.labelMedium,
                                    color = colors.onSecondaryContainer,
                                )
                            }
                        }
                    }
                },
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    ) { innerPadding ->
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = innerPadding.calculateTopPadding() + 4.dp,
            bottom = 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { DeviceSourceStrip(state, onOpenRepos) }
        item {
            MicroGCard(state, onInstallMicroG, onRefreshMicroG, onOpenMicroG, onCancelDownload)
        }
        item {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search apps or packages") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) ExpressiveIconButton(
                            onClick = { query = "" },
                            haptic = AppHaptic.Tick,
                        ) {
                            Icon(Icons.Outlined.Close, "Clear search")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    singleLine = true, shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceContainerLow, unfocusedContainerColor = colors.surfaceContainerLow,
                        unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                    ),
                )
                Spacer(Modifier.height(8.dp))
                val filterKeys = results.keys.toList()
                val filterIndex = filterKeys.indexOf(activeFilter).coerceAtLeast(0)
                ExpressiveFilterPills(
                    options = results.map { (label, apps) -> ChoiceOption("$label ${apps.size}") },
                    selectedIndex = filterIndex,
                    onSelect = { idx ->
                        focusManager.clearFocus()
                        filter = filterKeys[idx]
                    },
                )
            }
        }
        state.error?.let { item { ErrorBanner(it, onRetry = onRefresh) } }
        if (installedGroups.isNotEmpty()) {
            item {
                SectionTitle("Installed apps") {
                    Text(
                        when (installedUpdates) {
                            0 -> "${installedGroups.size} installed"
                            1 -> "1 update available"
                            else -> "$installedUpdates updates available"
                        },
                        style = type.bodySmall,
                        color = if (installedUpdates > 0) colors.primary else colors.onSurfaceVariant,
                    )
                }
            }
            items(installedGroups, key = { "app-${it.key}" }) { group ->
                Box(Modifier.animateItem()) {
                    BuildCard(group.members.first(), state, onOpenApp, onInstallSuggested, onCancelDownload,
                        onInstallKind = onInstallKind, related = group.members, onLaunchApp = onLaunchApp, onDeleteDownload = onDeleteDownload)
                }
            }
        }
        when {
            state.loading && state.apps.isEmpty() -> item { LoadingBox() }
            state.apps.isEmpty() -> item {
                QuietCard {
                    Text("No patched apps found", style = type.titleSmall)
                    Text("Check the release files or turn on another repository", style = type.bodySmall)
                    ExpressiveTextButton(onClick = onOpenRepos) { Text("Open repositories") }
                }
            }
            filtered.isEmpty() -> item {
                QuietCard {
                    Text(
                        if (activeFilter == "Updates" && query.isBlank()) "No updates available" else "No matching apps",
                        style = type.titleSmall,
                    )
                    ExpressiveTextButton(
                        onClick = {
                            query = ""
                            filter = "All"
                            focusManager.clearFocus()
                        },
                        haptic = AppHaptic.Select,
                    ) {
                        Text(if (query.isBlank()) "Show all apps" else "Clear search and filters")
                    }
                }
            }
            catalogGroups.isNotEmpty() -> {
                item {
                    SectionTitle(if (installedGroups.isEmpty()) "Patched apps" else "More apps") {
                        Text("${catalogGroups.size}", style = type.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                items(catalogGroups, key = { "app-${it.key}" }) { group ->
                    Box(Modifier.animateItem()) {
                        BuildCard(group.members.first(), state, onOpenApp, onInstallSuggested, onCancelDownload,
                            onInstallKind = onInstallKind, related = group.members)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun DeviceSourceStrip(state: UiState, onOpenRepos: () -> Unit) {
    val device = state.device
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val total = state.repos.size
    val on = state.enabledRepos.size
    val sourceLabel = when {
        total == 0 -> "No sources"
        total == 1 -> state.enabledRepos.firstOrNull() ?: "No sources"
        else -> "$on/$total sources"
    }
    val details = listOf(
        device.hardwareLabel.ifBlank { "This device" },
        "API ${device.sdkInt}",
        shortArch(device.arch),
        device.suggestedKind.label,
        device.rootManager ?: "No root",
    ).joinToString(" · ")
    Text(
        text = details,
        style = type.bodyMedium,
        color = colors.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    )
}

data class AppGroup(val key: String, val members: List<AppInfo>)

private fun groupApps(apps: List<AppInfo>): List<AppGroup> =
    apps.groupBy { it.groupKey }.map { (key, members) -> AppGroup(key, members) }

fun buildLabel(app: AppInfo): String =
    listOfNotNull(
        app.brand.takeIf { it.isNotBlank() },
        app.variantLabel.takeIf { it.isNotBlank() },
    ).joinToString(" · ").ifBlank { app.appId }

@Composable
fun BuildCard(
    app: AppInfo,
    state: UiState,
    onOpen: (AppInfo) -> Unit,
    onInstall: (AppInfo) -> Unit,
    onCancel: (String) -> Unit,
    onInstallKind: ((AppInfo, AssetKind) -> Unit)? = null,
    related: List<AppInfo> = emptyList(),
    onLaunchApp: ((AppInfo) -> Unit)? = null,
    onDeleteDownload: (String) -> Unit = {},
) {
    val members = related.ifEmpty { listOf(app) }
    val installedMembers = members.filter { ReleaseParser.installedVersion(it, state.installed) != null }
    val installedMember = installedMembers.let { list ->
        if (list.isEmpty()) null else {
            val versionOf = { a: AppInfo -> state.installed[a.appId]?.version.orEmpty() }
            list.firstOrNull { it.version == versionOf(it) }
                ?: list.filter { ReleaseParser.compareVersions(versionOf(it), it.version) <= 0 }
                    .minWithOrNull { a, b -> ReleaseParser.compareVersions(a.version, b.version) }
                ?: list.sortedBy { it.experimental }.first()
        }
    }
    val usable = members.filter { suggestVariant(it, state.device) != null }
    val best = (usable.ifEmpty { members }).sortedWith(
        compareBy<AppInfo> { it.experimental }
            .thenComparator { a, b -> ReleaseParser.compareVersions(a.version, b.version) },
    ).lastOrNull()
    val activeApp = installedMember ?: best ?: app
    val current = ReleaseParser.installedVersion(activeApp, state.installed)
    val update = state.showsUpdate(activeApp)
    val suggestion = suggestVariant(activeApp, state.device)
    val blocked = state.optionFor(suggestion?.asset)?.eligible == false
    val other = if (suggestion?.kind == AssetKind.APK) AssetKind.MODULE else AssetKind.APK
    val otherAsset = pickVariant(activeApp, other, state.device)?.asset
    val alternate = suggestion != null && onInstallKind != null && otherAsset != null &&
        state.optionFor(otherAsset)?.eligible != false
    val active = activeApp.variants.firstNotNullOfOrNull { variant ->
        val name = variant.asset.key
        (state.downloads[name] as? DownloadState.Running)?.let { name to it }
    }
    val failed = activeApp.variants.firstNotNullOfOrNull { state.downloads[it.asset.key] as? DownloadState.Failed }
    val labels = members.map { buildLabel(it) }.distinct()
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val haptics = rememberAppHaptics()
    QuietCard(
        onClick = {
            haptics(AppHaptic.ImpactLight)
            onOpen(activeApp)
        },
        padding = 14.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppIcon(
                activeApp.appId,
                40.dp,
                icon = state.icons[activeApp.appId] ?: members.firstNotNullOfOrNull { state.icons[it.appId] },
            )
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        activeApp.name,
                        style = type.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (labels.size > 1) {
                        Tag("${members.size} builds")
                    }
                }
                Text(
                    listOfNotNull(
                        activeApp.brand.takeIf { it.isNotBlank() },
                        activeApp.variantLabel.takeIf { it.isNotBlank() },
                        relativeTime(activeApp.publishedAt).takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    style = type.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                when {
                    update && current != null -> VersionChange(current, activeApp.version)
                    current != null -> Text(
                        "v$current",
                        style = type.labelMedium,
                        color = colors.secondary,
                        maxLines = 1,
                    )
                    else -> Text(
                        "v${activeApp.version}",
                        style = type.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                if (current != null && !update) {
                    Text("Installed", style = type.labelSmall, color = colors.secondary, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val updateGroup = state.updateForPackage(state.installed[activeApp.appId]?.packageName)
        val experimentalUpdate = activeApp.experimental || updateGroup?.recommended?.experimental == true
        val canLaunch = current != null && onLaunchApp != null
        val launchFirst = canLaunch && !update && failed == null
        val compactPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                if (suggestion != null) {
                    Text(
                        "${suggestion.kind.label} · ${shortArch(suggestion.arch)} · ${formatBytes(suggestion.asset.sizeBytes)}",
                        style = type.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        if (pickVariant(activeApp, AssetKind.MODULE, state.device) != null) "Root module only"
                        else "No build for ${state.device.arch}",
                        style = type.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (state.installing != activeApp.name && active == null && failed == null) {
                when {
                    launchFirst -> ExpressivePrimaryButton(
                        onClick = { onLaunchApp?.invoke(activeApp) },
                        contentPadding = compactPadding,
                    ) {
                        Text("Open app")
                    }
                    suggestion != null && !blocked -> {
                        val action = when {
                            update -> if (experimentalUpdate) "Update (Exp.)" else "Update"
                            current != null -> "Reinstall"
                            else -> "Install"
                        }
                        val primaryLabel = if (suggestion.kind == AssetKind.MODULE) "Open module" else "$action APK"
                        if (alternate || canLaunch) {
                            var menuOpen by remember { mutableStateOf(false) }
                            Box {
                                ExpressiveSplitButton(
                                    label = primaryLabel,
                                    onPrimaryClick = { onInstall(activeApp) },
                                    expanded = menuOpen,
                                    onTrailingClick = { menuOpen = !menuOpen },
                                    trailingContentDescription = "More actions",
                                )
                                ExpressiveDropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                ) {
                                    if (canLaunch) {
                                        DropdownMenuItem(
                                            text = { Text("Open app") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null) },
                                            onClick = {
                                                menuOpen = false
                                                onLaunchApp?.invoke(activeApp)
                                            },
                                        )
                                    }
                                    if (alternate) {
                                        DropdownMenuItem(
                                            text = { Text(if (other == AssetKind.MODULE) "Open module" else "Install APK") },
                                            leadingIcon = {
                                                Icon(
                                                    if (other == AssetKind.MODULE) Icons.Outlined.Extension else Icons.Outlined.Download,
                                                    null,
                                                )
                                            },
                                            onClick = {
                                                menuOpen = false
                                                onInstallKind?.invoke(activeApp, other)
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("View details") },
                                        leadingIcon = { Icon(Icons.Outlined.Info, null) },
                                        onClick = {
                                            menuOpen = false
                                            onOpen(activeApp)
                                        },
                                    )
                                }
                            }
                        } else {
                            ExpressivePrimaryButton(
                                onClick = { onInstall(activeApp) },
                                contentPadding = compactPadding,
                            ) {
                                Text(primaryLabel)
                            }
                        }
                    }
                    else -> ExpressiveTextButton(onClick = { onOpen(activeApp) }) { Text("View files") }
                }
            }
        }
        if (update && experimentalUpdate) {
            Spacer(Modifier.height(4.dp))
            Text("Experimental update. It may be unstable.", style = type.bodySmall, color = colors.error)
        }
        if (blocked) {
            val downloadedBlocked = suggestion?.asset?.takeIf { asset ->
                (state.downloads[asset.key] as? DownloadState.Completed)?.file?.exists() == true
            } ?: activeApp.variants.firstNotNullOfOrNull { v ->
                v.asset.takeIf { (state.downloads[it.key] as? DownloadState.Completed)?.file?.exists() == true }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "This build cannot update your app in place. Compare sources in Updates.",
                    style = type.bodySmall,
                    color = colors.error,
                    modifier = Modifier.weight(1f),
                )
                if (downloadedBlocked != null) {
                    ExpressiveTextButton(
                        onClick = { onDeleteDownload(downloadedBlocked.key) },
                        haptic = AppHaptic.Warning,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = colors.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = colors.error, style = type.labelMedium)
                    }
                }
            }
        }
        if (state.installing == activeApp.name) {
            Spacer(Modifier.height(6.dp))
            Text("Waiting for Android", style = type.labelMedium, color = colors.primary)
        } else if (active != null) {
            Spacer(Modifier.height(8.dp))
            val (name, download) = active
            DownloadProgress(download) { onCancel(name) }
        } else {
            val showRetryRow = failed != null
            if (showRetryRow) {
                Spacer(Modifier.height(4.dp))
                Text(failed!!.error, color = colors.error, style = type.bodySmall)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!launchFirst && suggestion != null && !blocked) {
                        val action = when {
                            update -> if (experimentalUpdate) "Update (Exp.)" else "Update"
                            current != null -> "Reinstall"
                            else -> "Install"
                        }
                        ExpressivePrimaryButton(
                            onClick = { onInstall(activeApp) },
                            contentPadding = compactPadding,
                        ) {
                            Text(if (suggestion.kind == AssetKind.MODULE) "Open module" else "$action APK")
                        }
                    }
                    if (canLaunch && !launchFirst) {
                        ExpressiveOutlinedButton(
                            onClick = { onLaunchApp?.invoke(activeApp) },
                            contentPadding = compactPadding,
                        ) {
                            Text("Open app")
                        }
                    }
                    if (alternate && !launchFirst) {
                        ExpressiveOutlinedButton(
                            onClick = { onInstallKind?.invoke(activeApp, other) },
                            contentPadding = compactPadding,
                        ) {
                            Text(if (other == AssetKind.MODULE) "Open module" else "Install APK")
                        }
                    }
                    if (suggestion == null || blocked) {
                        ExpressiveTextButton(onClick = { onOpen(activeApp) }) { Text("View files") }
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadProgress(download: DownloadState.Running, onCancel: () -> Unit) {
    val bar = Modifier.fillMaxWidth()
    ExpressiveProgressBar(
        progress = if (download.total > 0) ({ download.percent }) else null,
        modifier = bar,
        contentDescription = "Download progress",
        animated = true,
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        val amount = if (download.total > 0) "${(download.percent * 100).toInt()}%" else formatBytes(download.downloaded)
        Column(Modifier.weight(1f)) {
            Text("Downloading  ·  $amount", style = MaterialTheme.typography.labelLarge)
            if (download.total > 0L) {
                val copied = if (download.downloaded == 0L) "0 B" else formatBytes(download.downloaded)
                Text("$copied of ${formatBytes(download.total)}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        ExpressiveTextButton(onClick = onCancel) { Text("Cancel") }
    }
}
