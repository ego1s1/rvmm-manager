package com.sciencekadard.rvmm.ui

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
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalUriHandler
import com.sciencekadard.rvmm.ui.theme.IosevkaMono
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sciencekadard.rvmm.ui.theme.LocalExpressiveMotionEnabled
import com.sciencekadard.rvmm.ui.theme.RVMMMotion
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.sciencekadard.rvmm.data.ReleaseInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleasesScreen(state: UiState, onRefresh: () -> Unit) {
    var expandedTag by rememberSaveable { mutableStateOf<String?>(null) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    fun releaseKey(release: ReleaseInfo): String = "${release.repo}|${release.tag}"
    LaunchedEffect(state.releases, state.enabledRepos) {
        if (expandedTag == null || state.releases.none { releaseKey(it) == expandedTag }) {
            val first = state.releases.firstOrNull { it.assets.isNotEmpty() } ?: state.releases.firstOrNull()
            expandedTag = first?.let(::releaseKey)
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ExpressiveCollapsingTopBar(
                title = "Releases",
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
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                "${state.releases.size} releases from ${state.enabledRepos.joinToString(" + ")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.error != null) {
            item { ErrorBanner(state.error, onRetry = onRefresh) }
        }
        if (state.loading && state.releases.isEmpty()) {
            item { LoadingBox() }
        } else if (state.releases.isEmpty()) {
            item {
                EmptyCard(
                    icon = Icons.Rounded.History,
                    title = "No releases yet",
                    message = "Refresh or choose a different repository in Settings",
                )
            }
        } else {
            items(state.releases, key = { releaseKey(it) }) { release ->
                val key = releaseKey(release)
                Box(Modifier.animateItem()) {
                ReleaseCard(
                    release = release,
                    isLatest = release == state.releases.firstOrNull { it.assets.isNotEmpty() },
                    expanded = expandedTag == key,
                    showSource = state.enabledRepos.size > 1,
                    onToggle = {
                        expandedTag = if (expandedTag == key) null else key
                    },
                )
                }
            }
        }
    }
    }
}

@Composable
private fun ReleaseCard(
    release: ReleaseInfo,
    isLatest: Boolean,
    expanded: Boolean,
    showSource: Boolean = false,
    onToggle: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val expressiveMotion = LocalExpressiveMotionEnabled.current
    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (expressiveMotion) RVMMMotion.defaultSpatialSpec() else RVMMMotion.calmFadeSpec(),
        label = "releaseChevron",
    )
    QuietCard(padding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = release.tag,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = IosevkaMono),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (isLatest) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Latest",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    listOfNotNull(
                        release.repo.takeIf { showSource && it.isNotBlank() },
                        formatDateTime(release.publishedAt),
                        "${release.assets.size} files",
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse release" else "Expand release",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(chevron),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = RVMMMotion.accordionEnter(expressiveMotion),
            exit = RVMMMotion.accordionExit(expressiveMotion),
        ) {
            Column {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            if (release.notes.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Apps in this release",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                release.notes.forEach { note ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(note.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        Text(
                            note.version,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = IosevkaMono),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            if (release.patches.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Patch bundles",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                release.patches.forEach { patch ->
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
            if (release.cli.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                release.cli.forEach { cli ->
                    Text(
                        "CLI  $cli",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = IosevkaMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            ExpressiveOutlinedButton(
                onClick = { runCatching { uriHandler.openUri(release.htmlUrl) } },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text("Open on GitHub")
            }
            }
        }
    }
}
