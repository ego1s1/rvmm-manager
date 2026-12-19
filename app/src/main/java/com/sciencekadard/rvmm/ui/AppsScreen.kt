package com.sciencekadard.rvmm.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sciencekadard.rvmm.data.*
import kotlinx.coroutines.launch

@Composable
fun AppsScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onOpenRepos: () -> Unit,
    onOpenApp: (AppInfo) -> Unit,
    onInstallSuggested: (AppInfo) -> Unit,
    onInstallKind: (AppInfo, AssetKind) -> Unit,
    onInstallMicroG: (Boolean) -> Unit,
    onRefreshMicroG: () -> Unit,
    onOpenMicroG: () -> Unit,
    onCancelDownload: (String) -> Unit,
) {
    val sourcesKey = state.enabledRepos.joinToString("|")
    var query by rememberSaveable(sourcesKey) { mutableStateOf("") }
    var filter by rememberSaveable(sourcesKey) { mutableStateOf("All") }
    val latest = state.releases.firstOrNull { it.assets.isNotEmpty() }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var requestSearch by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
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
    val results = remember(matches, state.installed, state.updates) {
        linkedMapOf(
            "All" to matches,
            "APK" to matches.filter { group -> group.members.any { it.hasApk } },
            "Module" to matches.filter { group -> group.members.any { it.hasModule } },
            "Updates" to matches.filter { group -> group.members.any { state.showsUpdate(it) } },
            "Installed" to matches.filter { group -> group.members.any { ReleaseParser.installedVersion(it, state.installed) != null } },
        )
    }
    val installedGroups = remember(matches, state.installed, state.updates) {
        matches.filter { group -> group.members.any { ReleaseParser.installedVersion(it, state.installed) != null } }
            .sortedByDescending { group -> group.members.any { state.showsUpdate(it) } }
    }
    val filtered = results.getValue(filter)
    val searchItemIndex = 3 + if (installedGroups.isEmpty()) 0 else 1 + installedGroups.size
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography

    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                    ManagerLogo(Modifier.size(44.dp))
                    FilledTonalIconButton(
                        onClick = {
                            scope.launch {
                                // The search field follows the header, device, MicroG and installed apps.
                                list.scrollToItem(searchItemIndex)
                                requestSearch = true
                            }
                        },
                        modifier = Modifier.align(Alignment.CenterEnd),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = colors.onSurface.copy(alpha = 0.06f), contentColor = colors.onSurface,
                        ),
                    ) { Icon(Icons.Outlined.Search, "Search apps") }
                }
                Surface(onClick = onOpenRepos, color = androidx.compose.ui.graphics.Color.Transparent,
                    shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.FolderOpen, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                        val total = state.repos.size
                        val on = state.enabledRepos.size
                        Text(
                            when {
                                total == 0 -> "No repository on"
                                total == 1 -> state.enabledRepos.firstOrNull() ?: "No repository on"
                                else -> "$on of $total sources selected"
                            },
                            Modifier.weight(1f, fill = false),
                            style = type.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        Icon(Icons.Outlined.KeyboardArrowDown, "Change repositories", tint = colors.onSurfaceVariant)
                    }
                }
            }
        }
        item { DeviceCard(state.device) }
        item {
            MicroGCard(state, onInstallMicroG, onRefreshMicroG, onOpenMicroG, onCancelDownload)
        }
        if (installedGroups.isNotEmpty()) {
            item {
                SectionTitle("Installed apps") {
                    val updates = installedGroups.count { group -> group.members.any { state.showsUpdate(it) } }
                    latest?.let { release ->
                        val time = relativeTime(release.publishedAt)
                        if (time.isNotBlank()) {
                            Text(time, style = type.bodySmall, color = colors.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                        }
                    }
                    Text(
                        if (updates > 0) "$updates with updates" else "${installedGroups.size} installed",
                        style = type.bodySmall,
                        color = if (updates > 0) colors.primary else colors.onSurfaceVariant,
                    )
                }
            }
            items(installedGroups, key = { "installed-${it.key}" }) { group ->
                Box(Modifier.animateItem()) {
                    BuildCard(group.members.first(), state, onOpenApp, onInstallSuggested, onCancelDownload,
                        onInstallKind = onInstallKind, related = group.members)
                }
            }
        }
        item {
            Column {
                SectionTitle("Patched apps") {
                    if (installedGroups.isEmpty()) {
                        latest?.let { release ->
                            val time = relativeTime(release.publishedAt)
                            if (time.isNotBlank()) {
                                Text(time, style = type.bodySmall, color = colors.onSurfaceVariant)
                                Spacer(Modifier.width(8.dp))
                            }
                        }
                    }
                    Text("${filtered.size} of ${state.apps.size}", style = type.bodySmall, color = colors.onSurfaceVariant)
                }
                Spacer(Modifier.height(12.dp))
                LaunchedEffect(requestSearch) {
                    if (requestSearch) {
                        focus.requestFocus()
                        requestSearch = false
                    }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    placeholder = { Text("Search apps or packages") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Close, "Clear search")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    singleLine = true, shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surface, unfocusedContainerColor = colors.surface,
                        unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                    ),
                )
                FlowRow(
                    Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    results.forEach { (label, apps) ->
                        val selected = label == filter
                        val labelColor by animateColorAsState(
                            if (selected) colors.onSurface else colors.onSurfaceVariant, tween(200), label = "filterColor",
                        )
                        val indicator by animateFloatAsState(
                            if (selected) 1f else 0f, tween(220, easing = FastOutSlowInEasing), label = "filterIndicator",
                        )
                        Column(
                            Modifier.widthIn(min = 48.dp).selectable(selected, role = Role.Tab, onClick = {
                                focusManager.clearFocus()
                                filter = label
                            }).padding(horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                                Text("$label ${apps.size}", style = type.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = labelColor)
                            }
                            Surface(
                                Modifier.size(24.dp, 3.dp).graphicsLayer { alpha = indicator },
                                color = colors.primary, shape = CircleShape,
                            ) {}
                        }
                    }
                }
            }
        }
        state.error?.let { item { ErrorBanner(it, onRetry = onRefresh) } }
        when {
            state.loading && state.apps.isEmpty() -> item { LoadingBox() }
            state.apps.isEmpty() -> item {
                QuietCard {
                    Text("No patched apps found", style = type.titleSmall)
                    Text("Check the release files or turn on another repository", style = type.bodySmall)
                    TextButton(onClick = onOpenRepos) { Text("Open repositories") }
                }
            }
            filtered.isEmpty() -> item {
                QuietCard {
                    Text("No matching apps", style = type.titleSmall)
                    TextButton(onClick = {
                        query = ""
                        filter = "All"
                        focusManager.clearFocus()
                    }) {
                        Text("Clear search and filters")
                    }
                }
            }
            else -> {
                val firstOther = filtered.indexOfFirst { it.key !in state.mainAppIds }
                itemsIndexed(filtered, key = { _, group -> "app-${group.key}" }) { index, group ->
                    Column(
                        Modifier.animateItem().fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (index == firstOther) {
                            Text(
                                "Other apps",
                                style = type.titleMedium,
                                color = colors.onBackground,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        BuildCard(group.members.first(), state, onOpenApp, onInstallSuggested, onCancelDownload,
                            onInstallKind = onInstallKind, related = group.members)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceCard(device: DeviceInfo) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    QuietCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Smartphone, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(device.hardwareLabel, style = type.titleSmall)
        }
        Spacer(Modifier.height(4.dp))
        Text("Android ${device.androidRelease} (API ${device.sdkInt})  ·  ${device.archSummary}",
            style = type.bodySmall, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = colors.outlineVariant)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Install type", style = type.bodySmall, color = colors.onSurfaceVariant)
                Text(device.suggestedKind.longLabel, style = type.titleSmall)
            }
            Column(Modifier.weight(1f)) {
                Text("Root manager", style = type.bodySmall, color = colors.onSurfaceVariant)
                Text(device.rootManager ?: "Not detected", style = type.titleSmall)
            }
        }
    }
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
    QuietCard(onClick = { onOpen(activeApp) }, padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(
                activeApp.appId,
                48.dp,
                icon = state.icons[activeApp.appId] ?: members.firstNotNullOfOrNull { state.icons[it.appId] },
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(activeApp.name, style = type.titleMedium)
                Text(
                    listOfNotNull(
                        activeApp.brand.takeIf { it.isNotBlank() },
                        activeApp.variantLabel.takeIf { it.isNotBlank() },
                        activeApp.repo.takeIf { it.isNotBlank() },
                        relativeTime(activeApp.publishedAt).takeIf { it.isNotBlank() },
                    ).joinToString("  ·  "),
                    style = type.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                if (labels.size > 1) {
                    Text(
                        "${members.size} builds: ${labels.joinToString(", ")}",
                        style = type.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(Icons.Outlined.ChevronRight, "App details", tint = colors.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = colors.outlineVariant)
        Spacer(Modifier.height(12.dp))
        val updateGroup = state.updateForPackage(state.installed[activeApp.appId]?.packageName)
        val experimentalUpdate = activeApp.experimental || updateGroup?.recommended?.experimental == true
        when {
            update && current != null -> {
                VersionChange(current, activeApp.version)
                if (experimentalUpdate) {
                    Text("Experimental update. It may be unstable.", style = type.bodySmall, color = colors.error)
                }
            }
            current != null -> Text("Installed  ·  v$current", style = type.labelLarge, color = colors.secondary)
            else -> Text("v${activeApp.version}  ·  Not installed", style = type.labelLarge)
        }
        if (suggestion != null) {
            Text("${suggestion.kind.longLabel}  ·  ${shortArch(suggestion.arch)}  ·  ${formatBytes(suggestion.asset.sizeBytes)}",
                style = type.bodySmall, color = colors.onSurfaceVariant)
        } else {
            Text(
                if (pickVariant(activeApp, AssetKind.MODULE, state.device) != null) "Only a root module is available for this device"
                else "No matching build for ${state.device.arch}",
                style = type.bodySmall, color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
        if (blocked) {
            Text("This build cannot update your app in place. Compare sources in Updates.",
                style = type.bodySmall, color = colors.error)
        }
        if (state.installing == activeApp.name) {
            Text("Waiting for Android", style = type.labelMedium, color = colors.primary)
        } else if (active != null) {
            val (name, download) = active
            DownloadProgress(download) { onCancel(name) }
        } else {
            if (failed != null) Text(failed.error, color = colors.error, style = type.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (suggestion != null && !blocked) {
                    val action = when {
                        update -> if (experimentalUpdate) "Update (Experimental)" else "Update"
                        current != null -> "Reinstall"
                        else -> "Install"
                    }
                    Button(onClick = { onInstall(activeApp) }, shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(if (suggestion.kind == AssetKind.MODULE) "Open module" else "$action APK")
                    }
                }
                if (alternate) {
                    OutlinedButton(onClick = { onInstallKind?.invoke(activeApp, other) }, shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(if (other == AssetKind.MODULE) "Open module" else "Install APK")
                    }
                }
                if (suggestion == null || blocked) TextButton(onClick = { onOpen(activeApp) }) { Text("View files") }
            }
        }
    }
}

@Composable
fun DownloadProgress(download: DownloadState.Running, onCancel: () -> Unit) {
    val bar = Modifier.fillMaxWidth().height(6.dp)
    if (download.total > 0) LinearProgressIndicator(progress = { download.percent }, modifier = bar)
    else LinearProgressIndicator(modifier = bar)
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
        TextButton(onClick = onCancel) { Text("Cancel") }
    }
}
