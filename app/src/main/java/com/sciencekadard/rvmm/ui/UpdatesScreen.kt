package com.sciencekadard.rvmm.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.sciencekadard.rvmm.ui.theme.LocalExpressiveMotionEnabled
import com.sciencekadard.rvmm.ui.theme.RVMMMotion
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.sciencekadard.rvmm.data.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatesScreen(
    state: UiState,
    onCheck: () -> Unit,
    onUpdateAll: () -> Unit,
    onUpdate: (PackageUpdates) -> Unit,
    onInspect: (PackageUpdates) -> Unit,
    onOpenApp: (UpdateOption) -> Unit,
    onOpenRepos: () -> Unit,
    onInstallMicroG: (Boolean) -> Unit,
    onRefreshMicroG: () -> Unit,
    onOpenMicroG: () -> Unit,
    onCancelDownload: (String) -> Unit,
) {
    val groups = state.updates.sortedWith(
        compareBy<PackageUpdates> { it.recommended == null }
            .thenBy { it.recommended?.experimental == true }
            .thenBy { it.app.name },
    )
    val count = groups.count { it.recommended != null }
    val sources = state.repos.size
    val on = state.enabledRepos.size
    val sourceLabel = if (sources > 1) "$on of $sources sources selected" else "All saved repositories"
    val busy = state.refreshing || state.installing != null || state.downloads.values.any { it is DownloadState.Running }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ExpressiveCollapsingTopBar(
                title = "Updates",
                subtitle = "Available app updates across sources",
                scrollBehavior = scrollBehavior,
                actions = {
                    ExpressiveTextButton(onClick = onOpenRepos) {
                        Text(if (sources > 1) "$on of $sources" else "$sources ${if (sources == 1) "source" else "sources"}")
                        Icon(Icons.Outlined.KeyboardArrowDown, null)
                    }
                },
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
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                if (state.refreshing) "Checking sources" else sourceLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.unavailableSources.isNotEmpty()) item {
            ErrorBanner("Could not refresh ${state.unavailableSources.joinToString()}. Showing saved releases where available.", onCheck)
        }
        if (state.settings.autoUpdate) item {
            Text("Automatic APK updates are on. RVMM checks the signing certificate before installation.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { MicroGCard(state, onInstallMicroG, onRefreshMicroG, onOpenMicroG, onCancelDownload) }
        item {
            SectionTitle("Patched apps") {
                if (count > 0) ExpressivePrimaryButton(onClick = onUpdateAll, enabled = !busy) {
                    Text("Update all ($count)")
                }
            }
        }
        if (groups.isEmpty()) item {
            if (state.refreshing) LoadingBox() else EmptyCard(
                Icons.Outlined.Apps, "No tracked APKs", "Install a patched APK from Builds or add a source that publishes your app",
            )
        }
        items(groups, key = { it.installed.packageName }) { group ->
            Box(Modifier.animateItem()) {
            PackageCard(group, state, busy, { onUpdate(group) }, { onInspect(group) }, onOpenApp, onCancelDownload)
            }
        }
    }
    }
}

@Composable
private fun PackageCard(
    group: PackageUpdates,
    state: UiState,
    busy: Boolean,
    onUpdate: () -> Unit,
    onInspect: () -> Unit,
    onOpenApp: (UpdateOption) -> Unit,
    onCancel: (String) -> Unit,
) {
    val app = group.app
    val current = group.installed
    val best = group.recommended
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val expressiveMotion = LocalExpressiveMotionEnabled.current
    var expanded by rememberSaveable(current.packageName) { mutableStateOf(false) }
    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (expressiveMotion) RVMMMotion.defaultSpatialSpec() else RVMMMotion.calmFadeSpec(),
        label = "sourceChevron",
    )
    val unchecked = group.options.filter { it.status == Compatibility.UNCHECKED }
    val active = group.options.firstNotNullOfOrNull { option ->
        (state.downloads[option.asset.key] as? DownloadState.Running)?.let { option to it }
    }
    QuietCard(padding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app.appId, 40.dp, icon = state.icons[app.appId])
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(app.name, style = type.titleMedium)
                if (best != null) VersionChange(current.version, best.version)
                else Text("Installed v${current.version}", style = type.bodySmall, color = colors.onSurfaceVariant)
                if (best?.experimental == true) {
                    Text("Experimental update", style = type.labelSmall, color = colors.error)
                }
            }
            if (group.options.isNotEmpty()) {
                Text(
                    "${group.options.size} ${if (group.options.size == 1) "source" else "sources"}",
                    style = type.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
            ExpressiveIconButton(onClick = { expanded = !expanded }) {
                Icon(Icons.Outlined.ExpandMore,
                    if (expanded) "Hide sources" else "Compare sources",
                    modifier = Modifier.rotate(chevron))
            }
        }
        Spacer(Modifier.height(8.dp))
        when {
            active != null -> {
                Text("Checking ${active.first.repo}", style = type.bodySmall)
                Spacer(Modifier.height(6.dp))
                DownloadProgress(active.second) { onCancel(active.first.asset.key) }
            }
            best != null -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(best.repo, style = type.labelLarge)
                        Text(
                            if (best.status == Compatibility.MATCH) "Matching signer" else "Will check signer before install",
                            style = type.bodySmall,
                            color = if (best.status == Compatibility.MATCH) colors.secondary else colors.onSurfaceVariant,
                        )
                    }
                    ExpressiveSplitButton(
                        label = when {
                            best.experimental -> "Update (Exp.)"
                            best.status == Compatibility.MATCH -> "Update"
                            else -> "Check & update"
                        },
                        onPrimaryClick = onUpdate,
                        expanded = expanded,
                        onTrailingClick = { expanded = !expanded },
                        trailingContentDescription = if (expanded) "Hide sources" else "Compare sources",
                        enabled = !busy,
                    )
                }
                if (best.experimental) {
                    Spacer(Modifier.height(4.dp))
                    Text("Experimental build. It may be unstable.", style = type.bodySmall, color = colors.error)
                } else {
                    val other = group.experimentalCandidates.firstOrNull()
                    if (other != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Experimental v${other.version} is also available in ${other.repo}.",
                            style = type.bodySmall, color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
            group.options.isEmpty() -> Text("No compatible APK in your sources", style = type.bodySmall, color = colors.onSurfaceVariant)
            group.newer.isNotEmpty() -> Text("No matching update. Keep your installed version.",
                style = type.bodySmall, color = colors.onSurfaceVariant)
            state.unavailableSources.isNotEmpty() -> Text("No newer APK in the available releases", style = type.bodySmall, color = colors.onSurfaceVariant)
            else -> Text("Up to date", style = type.labelLarge, color = colors.secondary)
        }
        AnimatedVisibility(
            visible = expanded,
            enter = RVMMMotion.accordionEnter(expressiveMotion),
            exit = RVMMMotion.accordionExit(expressiveMotion),
        ) {
            Column {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(Modifier.height(10.dp))
            Text("Installed package", style = type.titleSmall)
            SelectionContainer {
                Column {
                    Text(current.packageName, style = type.bodySmall)
                    group.origin?.let { Text("Last installed by RVMM from $it", style = type.bodySmall) }
                    Text("Signer SHA-256", style = type.labelMedium, modifier = Modifier.padding(top = 8.dp))
                    Text(current.signers.joinToString("\n").ifEmpty { "Unavailable" },
                        style = type.labelSmall.copy(fontFamily = FontFamily.Monospace), color = colors.onSurfaceVariant)
                }
            }
            if (group.identicalSources.isNotEmpty()) {
                Text("Identical APK in ${group.identicalSources.joinToString()}", style = type.bodySmall,
                    color = colors.secondary, modifier = Modifier.padding(top = 8.dp))
            } else if (group.origin == null) {
                Text("The original source is unknown. Multiple repositories can share a signer.",
                    style = type.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }
            group.options.forEach { option ->
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = colors.outlineVariant)
                Surface(
                    onClick = { onOpenApp(option) },
                    color = colors.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(option.repo, style = type.labelLarge)
                            Text(
                                (if (option.experimental) "Experimental  ·  " else "") +
                                    "v${option.version}  /  ${formatBytes(option.asset.sizeBytes)}",
                                style = type.bodySmall,
                            )
                            Text(
                                when (option.status) {
                                    Compatibility.MATCH -> "Matching signer"
                                    Compatibility.UNCHECKED -> "Signer not checked"
                                    Compatibility.DIFFERENT_SIGNER -> "Different signer"
                                    Compatibility.DIFFERENT_PACKAGE -> "Different package"
                                    Compatibility.UNSUPPORTED -> "Needs a newer Android version"
                                    Compatibility.OLDER -> "Older version code"
                                    Compatibility.UNREADABLE -> "Signer unavailable"
                                },
                                style = type.labelMedium,
                                color = when (option.status) {
                                    Compatibility.MATCH -> colors.secondary
                                    Compatibility.UNCHECKED -> colors.onSurfaceVariant
                                    else -> colors.error
                                },
                            )
                        }
                        Icon(Icons.Outlined.ChevronRight, "View source build")
                    }
                }
            }
            if (unchecked.isNotEmpty()) {
                Text("Checking downloads the APKs without installing them. Results are saved on this device.",
                    style = type.bodySmall, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                ExpressiveOutlinedButton(onClick = onInspect, enabled = !busy) {
                    Text("Check signers (${formatBytes(unchecked.sumOf { it.asset.sizeBytes })})")
                }
            }
            }
        }
    }
}
