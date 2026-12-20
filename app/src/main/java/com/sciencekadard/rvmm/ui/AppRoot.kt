package com.sciencekadard.rvmm.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sciencekadard.rvmm.ui.theme.AppHaptic
import com.sciencekadard.rvmm.ui.theme.LocalExpressiveMotionEnabled
import com.sciencekadard.rvmm.ui.theme.RVMMMotion
import com.sciencekadard.rvmm.ui.theme.rememberAppHaptics

@OptIn(
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun AppRoot(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = rememberAppHaptics()
    val expressiveMotion = LocalExpressiveMotionEnabled.current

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
    val updateCount = state.updates.count { it.recommended != null } + if (state.microg.hasUpdate) 1 else 0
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
            confirmButton = {
                ExpressiveTextButton(onClick = viewModel::clearInstallError) { Text("Close") }
            },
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

    BackHandler(enabled = !overlayOpen && !onboardingActive && tab != "apps") {
        tab = "apps"
    }
    val reposBackState = rememberPredictiveBackState(
        enabled = !onboardingActive && showRepos,
        onBack = { showRepos = false },
    )
    val detailBackState = rememberPredictiveBackState(
        enabled = !onboardingActive && !showRepos && selectedApp != null,
        onBack = {
            selectedAppId = null
            detailRepo = null
        },
    )
    val activeOverlayBack = when {
        showRepos -> reposBackState
        selectedApp != null -> detailBackState
        else -> null
    }
    val overlayPull = activeOverlayBack?.progress ?: 0f
    val overlayDir = activeOverlayBack?.direction ?: 1f
    val overlayExit = activeOverlayBack?.exitProgress ?: 0f
    val overlayActive = activeOverlayBack?.active == true
    val dockVisible = !overlayOpen && !onboardingActive
    val showRefresh = tab != "settings"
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

    Scaffold(
        containerColor = bg,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
        topBar = {
            state.installing?.let { label ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExpressiveLoadingIndicator(Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (state.checkingSignature) "Checking $label signer" else "Installing $label",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        },
        snackbarHost = {
            val bottom = when {
                dockVisible -> 96.dp
                onboardingActive -> 108.dp
                else -> 16.dp
            }
            SnackbarHost(snackbarHostState, Modifier.padding(bottom = bottom))
        },
    ) { padding ->
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
        ) {
            val useRail = maxWidth >= 600.dp && dockVisible
            val dockRevealed = !onboardingActive && !useRail && !WindowInsets.isImeVisible &&
                (!overlayOpen || overlayActive)
            Row(Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        header = {
                            if (showRefresh) {
                                RefreshCircleButton(
                                    refreshing = state.refreshing,
                                    contentDescription = if (tab == "updates") "Check for updates" else "Refresh releases",
                                    onClick = {
                                        viewModel.refresh(true)
                                        if (tab != "releases") viewModel.refreshMicroG()
                                    },
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                        },
                        modifier = Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
                        ),
                    ) {
                        mainDestinations.forEach { dest ->
                            val isSelected = tab == dest.key
                            val count = if (dest.key == "updates") updateCount else 0
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = {
                                    haptics(AppHaptic.Select)
                                    tab = dest.key
                                },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (count > 0) Badge { Text(count.toString()) }
                                        },
                                    ) {
                                        Icon(
                                            if (isSelected) dest.filledIcon else dest.outlinedIcon,
                                            contentDescription = dest.label,
                                        )
                                    }
                                },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    if (onboardingActive) {
                        Box(Modifier.widthIn(max = 800.dp).fillMaxSize()) {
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
                        }
                    } else {
                        Box(
                            Modifier
                                .widthIn(max = 800.dp)
                                .fillMaxSize()
                                .then(
                                    if (overlayOpen && overlayActive) {
                                        Modifier.predictiveBackUnderlay(overlayPull, overlayDir, overlayExit)
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            AnimatedContent(
                                targetState = tab,
                                transitionSpec = {
                                    if (!expressiveMotion) {
                                        fadeIn(RVMMMotion.calmFadeSpec()) togetherWith
                                            fadeOut(RVMMMotion.calmFadeSpec())
                                    } else {
                                        val from = mainDestinations.indexOfFirst { it.key == initialState }
                                        val to = mainDestinations.indexOfFirst { it.key == targetState }
                                        val sign = if (to >= from) 1 else -1
                                        (fadeIn(RVMMMotion.tabEnterSpec()) +
                                            slideInHorizontally(RVMMMotion.fastSpatialSpec()) { sign * it / 12 }) togetherWith
                                            (fadeOut(RVMMMotion.tabExitSpec()) +
                                                slideOutHorizontally(RVMMMotion.tabExitSpec()) { -sign * it / 12 })
                                    }
                                },
                                label = "mainTabs",
                                modifier = Modifier.fillMaxSize(),
                            ) { currentTab ->
                                pages.SaveableStateProvider(
                                    if (currentTab == "settings") currentTab else "$currentTab:$sourceKey",
                                ) {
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
                                            onLaunchApp = viewModel::openApp,
                                            onInstallMicroG = viewModel::installMicroG,
                                            onRefreshMicroG = viewModel::refreshMicroG,
                                            onOpenMicroG = viewModel::openMicroG,
                                            onCancelDownload = viewModel::cancelDownload,
                                            onDeleteDownload = viewModel::deleteDownloadedAsset,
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
                                            onDynamicColor = viewModel::setDynamicColor,
                                            onColorScheme = viewModel::setColorScheme,
                                            onAmoled = viewModel::setAmoled,
                                            onHaptics = viewModel::setHapticsEnabled,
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

                        if (dockRevealed) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .then(
                                        if (overlayOpen && overlayActive) {
                                            Modifier.predictiveBackUnderlay(overlayPull, overlayDir, overlayExit)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .windowInsetsPadding(
                                        WindowInsets.navigationBarsIgnoringVisibility
                                            .only(WindowInsetsSides.Bottom)
                                            .union(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom)),
                                    )
                                    .padding(bottom = 16.dp),
                            ) {
                                MainNavigator(
                                    selectedTab = tab,
                                    onSelectTab = { tab = it },
                                    updateCount = updateCount,
                                )
                                AnimatedVisibility(
                                    visible = showRefresh,
                                    enter = if (expressiveMotion) {
                                        expandHorizontally(RVMMMotion.fastSpatialSpec()) +
                                            fadeIn(RVMMMotion.defaultEffectsSpec()) +
                                            scaleIn(RVMMMotion.heroSpring(), initialScale = 0.7f)
                                    } else {
                                        fadeIn(RVMMMotion.calmFadeSpec())
                                    },
                                    exit = if (expressiveMotion) {
                                        shrinkHorizontally(RVMMMotion.fastSpatialSpec()) +
                                            fadeOut(RVMMMotion.defaultEffectsSpec()) +
                                            scaleOut(RVMMMotion.heroSpring(), targetScale = 0.7f)
                                    } else {
                                        fadeOut(RVMMMotion.calmFadeSpec())
                                    },
                                ) {
                                    RefreshCircleButton(
                                        refreshing = state.refreshing,
                                        contentDescription = if (tab == "updates") "Check for updates" else "Refresh releases",
                                        onClick = {
                                            viewModel.refresh(true)
                                            if (tab != "releases") viewModel.refreshMicroG()
                                        },
                                    )
                                }
                            }
                        }

                        if (overlayOpen && overlayActive) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.16f * (1f - overlayPull) * (1f - overlayExit))),
                            )
                        }

                        val pageEnter = if (expressiveMotion) {
                            slideInHorizontally(
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 240,
                                    easing = RVMMMotion.EmphasizedDecelerate,
                                ),
                                initialOffsetX = { it / 10 },
                            ) + fadeIn(
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 200,
                                    easing = RVMMMotion.EmphasizedDecelerate,
                                ),
                            )
                        } else {
                            fadeIn(RVMMMotion.calmFadeSpec())
                        }
                        val pageExit = if (expressiveMotion) {
                            slideOutHorizontally(
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 200,
                                    easing = RVMMMotion.EmphasizedAccelerate,
                                ),
                                targetOffsetX = { it / 8 },
                            ) + fadeOut(
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 150,
                                    easing = RVMMMotion.EmphasizedAccelerate,
                                ),
                            )
                        } else {
                            fadeOut(RVMMMotion.calmFadeSpec())
                        }

                        var lastSelectedApp by remember { mutableStateOf(selectedApp) }
                        var lastSiblings by remember { mutableStateOf(detailSiblings) }
                        var lastChoice by remember { mutableStateOf(choice) }
                        if (selectedApp != null) {
                            lastSelectedApp = selectedApp
                            lastSiblings = detailSiblings
                            lastChoice = choice
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showRepos,
                            enter = pageEnter,
                            exit = pageExit,
                            modifier = Modifier.widthIn(max = 800.dp).fillMaxSize(),
                        ) {
                            ReposScreen(
                                state = state,
                                onBack = { showRepos = false },
                                onToggle = viewModel::toggleRepo,
                                onAdd = { raw ->
                                    val error = viewModel.addRepo(raw)
                                    if (error == null) showRepos = false
                                    error
                                },
                                onRemove = { repo -> viewModel.removeRepo(repo) },
                                backState = reposBackState,
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = !showRepos && selectedApp != null,
                            enter = pageEnter,
                            exit = pageExit,
                            modifier = Modifier.widthIn(max = 800.dp).fillMaxSize(),
                        ) {
                            val appToShow = selectedApp ?: lastSelectedApp
                            if (appToShow != null) {
                                val activeChoice = if (selectedApp != null) choice else lastChoice
                                val activeSiblings = if (selectedApp != null) detailSiblings else lastSiblings
                                AppDetailScreen(
                                    app = appToShow,
                                    siblings = activeSiblings,
                                    state = if (activeChoice == null) state else state.copy(
                                        releases = remember(activeChoice.repo, activeChoice.app.releaseTag) {
                                            viewModel.sourceReleases(activeChoice.repo)
                                        },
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
                                    backState = detailBackState,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
