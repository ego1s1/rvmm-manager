package com.sciencekadard.rvmm.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private data class NavItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppRoot(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf("apps") }
    var selectedAppId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailRepo by rememberSaveable { mutableStateOf<String?>(null) }
    var showRepos by rememberSaveable { mutableStateOf(false) }
    var onboardingStartStep by rememberSaveable { mutableStateOf(0) }
    val onboardingActive = !state.settings.onboardingDone
    val choice = if (detailRepo == null || selectedAppId == null) null else
        state.updates.asSequence().flatMap { it.options.asSequence() }
            .firstOrNull { it.repo == detailRepo && it.app.appId == selectedAppId }
    val selectedApp = if (detailRepo != null) choice?.app else state.apps.firstOrNull { it.appId == selectedAppId }
    val detailSiblings = selectedApp?.let { sel -> state.apps.filter { it.groupKey == sel.groupKey } }.orEmpty()
    val updateCount = state.updates.count { it.recommended != null }
    val overlayOpen = selectedApp != null || showRepos

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }
    LaunchedEffect(selectedAppId, state.apps, state.enabledRepos) {
        if (selectedAppId != null && state.apps.isNotEmpty() && selectedApp == null) {
            selectedAppId = null
            detailRepo = null
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onResume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    state.installError?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::clearInstallError,
            title = { Text("Couldn't install app") },
            text = { Text(error) },
            confirmButton = { TextButton(onClick = viewModel::clearInstallError) { Text("Close") } },
        )
    }

    val pages = rememberSaveableStateHolder()
    val sourceKey = state.enabledRepos.joinToString(",")
    var previousSources by rememberSaveable { mutableStateOf(sourceKey) }
    LaunchedEffect(sourceKey) {
        if (previousSources != sourceKey) {
            pages.removeState("apps:$previousSources")
            pages.removeState("updates:$previousSources")
            pages.removeState("releases:$previousSources")
            previousSources = sourceKey
        }
    }
    BackHandler(enabled = !overlayOpen && !onboardingActive && tab != "apps") { tab = "apps" }
    val dockVisible = !overlayOpen && !onboardingActive
    val bg = MaterialTheme.colorScheme.background
    val light = bg.luminance() > 0.5f
    val view = LocalView.current
    val window = LocalActivity.current?.window
    SideEffect {
        if (window != null) {
            val bars = WindowCompat.getInsetsController(window, view)
            bars.isAppearanceLightStatusBars = light
            bars.isAppearanceLightNavigationBars = light
        }
    }
    val mint = if (light) Color(0xFFD5FBEB) else Color(0xFF102824)
    val blue = if (light) Color(0xFFCFE5FF) else Color(0xFF122540)

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.drawBehind {
            drawRect(bg)
            val depth = 316.dp.toPx()
            drawRect(Brush.radialGradient(listOf(mint, mint.copy(alpha = 0f)), Offset.Zero, depth))
            drawRect(Brush.radialGradient(listOf(blue, blue.copy(alpha = 0f)), Offset(size.width, 0f), depth))
        },
        topBar = {
            state.installing?.let { label ->
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(if (state.checkingSignature) "Checking $label signer" else "Installing $label", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        },
        snackbarHost = {
            val bottom = when {
                dockVisible -> 88.dp
                onboardingActive -> 112.dp
                else -> 0.dp
            }
            SnackbarHost(snackbarHostState, Modifier.padding(bottom = bottom))
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
            contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 800.dp).fillMaxSize()) {
                if (onboardingActive) {
                    OnboardingScreen(
                        state = state,
                        initialStep = onboardingStartStep,
                        onComplete = {
                            onboardingStartStep = 0
                            viewModel.completeOnboarding()
                        },
                        onInstallMicroG = { hideIcon -> viewModel.installMicroG(hideIcon) },
                        onRefreshMicroG = viewModel::refreshMicroG,
                        onOpenMicroG = viewModel::openMicroG,
                        onCancelDownload = viewModel::cancelDownload,
                        onAutoUpdate = viewModel::setAutoUpdate,
                    )
                } else if (showRepos) {
                    ReposScreen(
                        state = state,
                        onBack = { showRepos = false },
                        onToggle = viewModel::toggleRepo,
                        onAdd = { raw ->
                            val error = viewModel.addRepo(raw)
                            if (error == null) {
                                showRepos = false
                            }
                            error
                        },
                        onRemove = { repo -> viewModel.removeRepo(repo) },
                    )
                } else if (selectedApp != null) {
                    AppDetailScreen(
                        app = selectedApp,
                        siblings = detailSiblings,
                        state = if (choice == null) state else state.copy(
                            releases = remember(choice.repo, choice.app.releaseTag) { viewModel.sourceReleases(choice.repo) },
                        ),
                        onBack = {
                            selectedAppId = null
                            detailRepo = null
                        },
                        onInstallSuggested = viewModel::installSuggested,
                        onInstallAsset = { app, kind, asset -> viewModel.installAsset(app, kind, asset) },
                        onCancelDownload = viewModel::cancelDownload,
                        onOpenApp = viewModel::openApp,
                        onUninstall = viewModel::uninstallApp,
                    )
                } else {
                    AnimatedContent(
                        targetState = tab,
                        transitionSpec = {
                            val from = destinations.indexOfFirst { it.key == initialState }
                            val to = destinations.indexOfFirst { it.key == targetState }
                            val dir = if (to >= from) 1 else -1
                            (fadeIn(tween(240, delayMillis = 60)) +
                                slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { dir * it / 14 }) togetherWith
                                (fadeOut(tween(150)) +
                                    slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { -dir * it / 18 })
                        },
                        label = "tab",
                    ) { currentTab ->
                    pages.SaveableStateProvider(if (currentTab == "settings") currentTab else "$currentTab:$sourceKey") {
                    when (currentTab) {
                        "apps" -> AppsScreen(
                            state = state,
                            onRefresh = { viewModel.refresh(true) },
                            onOpenRepos = { showRepos = true },
                            onOpenApp = {
                                detailRepo = null
                                selectedAppId = it.appId
                            },
                            onInstallSuggested = viewModel::installSuggested,
                            onInstallKind = { app, kind -> viewModel.install(app, kind) },
                            onInstallMicroG = viewModel::installMicroG,
                            onRefreshMicroG = viewModel::refreshMicroG,
                            onOpenMicroG = viewModel::openMicroG,
                            onCancelDownload = viewModel::cancelDownload,
                        )
                        "updates" -> UpdatesScreen(
                            state = state,
                            onCheck = { viewModel.refresh(true) },
                            onUpdateAll = viewModel::updateAll,
                            onUpdate = viewModel::updatePackage,
                            onInspect = viewModel::checkSignatures,
                            onOpenRepos = { showRepos = true },
                            onOpenApp = {
                                detailRepo = it.repo
                                selectedAppId = it.app.appId
                            },
                            onInstallMicroG = viewModel::installMicroG,
                            onRefreshMicroG = viewModel::refreshMicroG,
                            onOpenMicroG = viewModel::openMicroG,
                            onCancelDownload = viewModel::cancelDownload,
                        )
                        "releases" -> ReleasesScreen(
                            state = state,
                            onRefresh = { viewModel.refresh(true) },
                        )
                        else -> SettingsScreen(
                            state = state,
                            onTheme = viewModel::setThemeMode,
                            onNotifications = viewModel::setNotificationsEnabled,
                            onNotifyRelease = viewModel::setNotifyNewRelease,
                            onNotifyDownloads = viewModel::setNotifyDownloads,
                            onAutoCheckHours = viewModel::setAutoCheckHours,
                            onClearCache = viewModel::clearCache,
                            onDeleteDownloads = viewModel::deleteDownloads,
                            onOpenRepos = { showRepos = true },
                            onOpenOnboarding = { step ->
                                onboardingStartStep = step
                                viewModel.resetOnboarding()
                            },
                            onAutoUpdate = viewModel::setAutoUpdate,
                        )
                    }
                    }
                    }
                }
            }
            if (dockVisible && !WindowInsets.isImeVisible) {
                AppDock(
                    tab = tab, onSelect = { tab = it },
                    updates = updateCount + if (state.microg.hasUpdate) 1 else 0,
                    refreshing = state.refreshing,
                    onRefresh = {
                        viewModel.refresh(true)
                        if (tab != "releases") viewModel.refreshMicroG()
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

private val destinations = listOf(
    NavItem("apps", "Builds", Icons.Outlined.Apps),
    NavItem("updates", "Updates", Icons.Outlined.SystemUpdateAlt),
    NavItem("releases", "Releases", Icons.Outlined.History),
    NavItem("settings", "Settings", Icons.Outlined.Settings),
)

// A wrapper without a Row or Box scope, so the top-level AnimatedVisibility is used.
@Composable
private fun RefreshButtonSlot(visible: Boolean, content: @Composable () -> Unit) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(120, easing = FastOutSlowInEasing)),
    ) { content() }
}

@Composable
private fun AppDock(
    tab: String,
    onSelect: (String) -> Unit,
    updates: Int,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val light = colors.surface.luminance() > 0.5f
    val showRefresh = tab != "settings"
    val spec = tween<androidx.compose.ui.unit.Dp>(220, easing = FastOutSlowInEasing)
    // The refresh button collapses its space in Settings, so the tab bar stays centered.
    val slot by animateDpAsState(if (showRefresh) 48.dp else 0.dp, spec, label = "refreshSlot")
    val gap by animateDpAsState(if (showRefresh) 8.dp else 0.dp, spec, label = "refreshGap")
    Box(
        modifier.fillMaxWidth().background(
            Brush.verticalGradient(listOf(colors.background.copy(alpha = 0f), colors.background)),
        ).padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            Modifier.widthIn(max = 456.dp).fillMaxWidth().align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(28.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.7f)),
                shadowElevation = if (light) 3.dp else 0.dp,
            ) {
                Row(
                    Modifier.fillMaxWidth().selectableGroup().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    destinations.forEach { item ->
                        val selected = item.key == tab
                        val tint by animateColorAsState(
                            if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                            tween(200, easing = FastOutSlowInEasing), label = "dockTint",
                        )
                        val fill by animateColorAsState(
                            if (selected) colors.primaryContainer else Color.Transparent,
                            tween(200, easing = FastOutSlowInEasing), label = "dockFill",
                        )
                        val count = if (item.key == "updates") updates else 0
                        Column(
                            Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(24.dp)).background(fill)
                                .selectable(selected, role = Role.Tab, onClick = { onSelect(item.key) }),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box {
                                Icon(item.icon, when {
                                    count == 1 -> "1 update available"
                                    count > 1 -> "$count updates available"
                                    else -> null
                                }, tint = tint, modifier = Modifier.size(22.dp))
                                if (count > 0) {
                                    StatusDot(colors.primary, Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-2).dp))
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(item.label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
                        }
                    }
                }
            }
            Spacer(Modifier.width(gap))
            Box(Modifier.size(slot), contentAlignment = Alignment.Center) {
                RefreshButtonSlot(visible = showRefresh) {
                    Surface(
                        onClick = onRefresh, enabled = !refreshing, shape = CircleShape,
                        color = colors.primary, contentColor = colors.onPrimary,
                        shadowElevation = if (light) 3.dp else 0.dp, modifier = Modifier.size(48.dp),
                    ) {
                        AnimatedContent(
                            targetState = refreshing,
                            transitionSpec = {
                                (fadeIn(tween(180)) + scaleIn(tween(200, easing = FastOutSlowInEasing), initialScale = 0.7f)) togetherWith
                                    (fadeOut(tween(120)) + scaleOut(tween(140, easing = FastOutSlowInEasing), targetScale = 0.7f))
                            },
                            label = "refreshState",
                            modifier = Modifier.fillMaxSize(),
                        ) { busy ->
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = colors.onPrimary, strokeWidth = 2.dp)
                                else Icon(Icons.Outlined.Refresh, if (tab == "updates") "Check for updates" else "Refresh releases")
                            }
                        }
                    }
                }
            }
        }
    }
}
