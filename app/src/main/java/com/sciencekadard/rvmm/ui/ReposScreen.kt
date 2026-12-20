package com.sciencekadard.rvmm.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sciencekadard.rvmm.ui.theme.AppHaptic
import com.sciencekadard.rvmm.ui.theme.rememberAppHaptics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReposScreen(
    state: UiState,
    onBack: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onAdd: (String) -> String?,
    onRemove: (String) -> Unit,
    backState: PredictiveBackState? = null,
) {
    val internalBack = rememberPredictiveBackState(enabled = backState == null, onBack = onBack)
    val activeBack = backState ?: internalBack
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val colors = MaterialTheme.colorScheme
    Scaffold(
        containerColor = colors.background,
        topBar = {
            ExpressiveCollapsingTopBar(
                title = "Repositories",
                subtitle = "Manage build sources and feeds",
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    ExpressiveIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .predictiveBackSurface(
                pull = activeBack.progress,
                direction = activeBack.direction,
                touchY = activeBack.touchY,
                exitProgress = activeBack.exitProgress,
                borderColor = colors.outlineVariant,
            ),
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val activeCount = state.enabledRepos.size
                val totalCount = state.repos.size
                Column {
                    Text(
                        text = "$activeCount of $totalCount active",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 6.dp),
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = colors.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.extraLarge),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            state.repos.forEachIndexed { index, repo ->
                                key(repo) {
                                    RepoListItem(
                                        repo = repo,
                                        enabled = repo in state.enabledRepos,
                                        canRemove = state.repos.size > 1,
                                        onToggle = { checked -> onToggle(repo, checked) },
                                        onRemove = { onRemove(repo) },
                                    )
                                }
                                if (index < state.repos.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        thickness = 1.dp,
                                        color = colors.surfaceContainerHighest.copy(alpha = 0.7f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item {
                AddRepoCard(onAdd = onAdd)
            }
            item {
                Text(
                    "Builds and Releases combine apps from all active repositories, picking the highest version when duplicated. Each repository keeps its own cached releases.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun RepoListItem(
    repo: String,
    enabled: Boolean,
    canRemove: Boolean,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var optimisticEnabled by remember(repo, enabled) { mutableStateOf(enabled) }
    val name = repo.substringAfter("/")
    val owner = repo.substringBefore("/")
    ListItem(
        headlineContent = {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                color = if (optimisticEnabled) colors.onSurface else colors.onSurface.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = owner,
                style = MaterialTheme.typography.bodySmall,
                color = if (optimisticEnabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (optimisticEnabled) colors.primaryContainer else colors.surfaceContainerHigh,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (optimisticEnabled) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = if (optimisticEnabled) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveSwitch(
                    checked = optimisticEnabled,
                    onCheckedChange = { checked ->
                        optimisticEnabled = checked
                        onToggle(checked)
                    },
                    modifier = Modifier.semantics {
                        contentDescription = "${if (optimisticEnabled) "Turn off" else "Turn on"} $repo"
                    },
                )
                ExpressiveIconButton(
                    onClick = onRemove,
                    enabled = canRemove,
                    haptic = AppHaptic.Warning,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove $repo",
                        tint = if (canRemove) colors.onSurfaceVariant else colors.outlineVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Suppress("DEPRECATION")
@Composable
private fun AddRepoCard(onAdd: (String) -> String?) {
    var input by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current
    val haptics = rememberAppHaptics()
    val colors = MaterialTheme.colorScheme
    QuietCard {
        Text(
            "Add repository",
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "Paste a github.com link or type owner/repo",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = input,
            onValueChange = {
                input = it
                error = null
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("github.com/owner/repo") },
            trailingIcon = {
                ExpressiveIconButton(
                    onClick = {
                        val pasted = runCatching { clipboard.getText()?.text?.trim() }.getOrNull()
                        if (!pasted.isNullOrEmpty()) {
                            input = pasted
                            error = null
                        }
                    },
                    haptic = AppHaptic.Tick,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = "Paste repository URL",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            singleLine = true,
            shape = CircleShape,
            isError = error != null,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surface,
                unfocusedContainerColor = colors.surface,
                unfocusedBorderColor = colors.outlineVariant,
            ),
        )
        if (error != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = error.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
            )
        }
        Spacer(Modifier.height(12.dp))
        ExpressivePrimaryButton(
            onClick = {
                val result = onAdd(input)
                if (result == null) {
                    input = ""
                    error = null
                    haptics(AppHaptic.Confirm)
                } else {
                    error = result
                    haptics(AppHaptic.Reject)
                }
            },
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            haptic = AppHaptic.Tap,
        ) {
            Text("Add repository")
        }
    }
}
