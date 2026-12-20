package com.sciencekadard.rvmm.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageInstaller
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sciencekadard.rvmm.RVMMApp
import com.sciencekadard.rvmm.data.AppInfo
import com.sciencekadard.rvmm.data.Compatibility
import com.sciencekadard.rvmm.data.PackageUpdates
import com.sciencekadard.rvmm.data.UpdateCatalog
import com.sciencekadard.rvmm.data.UpdateOption
import com.sciencekadard.rvmm.data.compatibility
import com.sciencekadard.rvmm.data.AppSettings
import com.sciencekadard.rvmm.data.AssetInfo
import com.sciencekadard.rvmm.data.AssetKind
import com.sciencekadard.rvmm.data.DeviceDetector
import com.sciencekadard.rvmm.data.DeviceInfo
import com.sciencekadard.rvmm.data.DownloadState
import com.sciencekadard.rvmm.data.InstallEvents
import com.sciencekadard.rvmm.data.InstallManager
import com.sciencekadard.rvmm.data.InstalledApp
import com.sciencekadard.rvmm.data.InstalledScanner
import com.sciencekadard.rvmm.data.MicroG
import com.sciencekadard.rvmm.data.MicroGState
import com.sciencekadard.rvmm.data.ReleaseInfo
import com.sciencekadard.rvmm.data.ReleaseParser
import com.sciencekadard.rvmm.data.SettingsStore
import com.sciencekadard.rvmm.data.UpdateScheduler
import com.sciencekadard.rvmm.data.pickVariant
import com.sciencekadard.rvmm.data.suggestVariant
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class UiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val releases: List<ReleaseInfo> = emptyList(),
    val apps: List<AppInfo> = emptyList(),
    val installed: Map<String, InstalledApp> = emptyMap(),
    val icons: Map<String, Bitmap> = emptyMap(),
    val downloads: Map<String, DownloadState> = emptyMap(),
    val installing: String? = null,
    val checkingSignature: Boolean = false,
    val installError: String? = null,
    val settings: AppSettings = AppSettings(),
    val lastChecked: Long = 0L,
    val repos: List<String> = emptyList(),
    val mainAppIds: Set<String> = emptySet(),
    val enabledRepos: List<String> = emptyList(),
    val disabledRepos: Set<String> = emptySet(),
    val updates: List<PackageUpdates> = emptyList(),
    val unavailableSources: List<String> = emptyList(),
    val device: DeviceInfo = DeviceInfo(
        manufacturer = "",
        model = "",
        androidRelease = "",
        sdkInt = 0,
        abis = emptyList(),
        arch = "all",
        supportedArches = emptySet(),
        rootManager = null,
    ),
    val microg: MicroGState = MicroGState(),
) {
    // Indexes are built once per state instance, so card reads stay fast during recomposition.
    private val optionIndex: Map<String, UpdateOption> by lazy {
        updates.asSequence().flatMap { it.options.asSequence() }.associateBy { it.asset.key }
    }
    private val eligibleCandidateKeys: Set<String> by lazy {
        updates.asSequence().flatMap { it.candidates.asSequence() }
            .filter { it.eligible }.map { it.asset.key }.toSet()
    }
    private val updateByPackage: Map<String, PackageUpdates> by lazy {
        updates.associateBy { it.installed.packageName }
    }

    fun optionFor(asset: AssetInfo?): UpdateOption? = if (asset == null) null else optionIndex[asset.key]

    fun updateForPackage(packageName: String?): PackageUpdates? =
        if (packageName == null) null else updateByPackage[packageName]

    fun showsUpdate(app: AppInfo): Boolean {
        val variant = suggestVariant(app, device) ?: return false
        if (variant.kind == AssetKind.MODULE) return ReleaseParser.hasUpdate(app, installed)
        val option = optionFor(variant.asset) ?: return ReleaseParser.hasUpdate(app, installed)
        return option.eligible && option.asset.key in eligibleCandidateKeys
    }
}

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private data class PendingAction(
        val label: String,
        val kind: AssetKind,
        val asset: AssetInfo,
        val fromUpdateAll: Boolean,
        val target: String? = null,
        val alternatives: List<AssetInfo> = emptyList(),
        val inspectOnly: Boolean = false,
        val updateOnly: Boolean = false,
    )

    private val appContext = application.applicationContext
    private val repository = (application as RVMMApp).repository
    private val store = repository.settingsStore
    // ABI and Android version are safe to read immediately; package and filesystem
    // checks for root managers run in the background after the first frame.
    private var device: DeviceInfo = DeviceDetector.detectHardware()

    private val _state = MutableStateFlow(
        UiState(
            settings = store.get(),
            repos = store.repos(),
            enabledRepos = store.enabledRepos(),
            disabledRepos = store.disabledRepos(),
            device = device,
            lastChecked = store.enabledRepos().maxOfOrNull { store.lastChecked(it) } ?: 0L,
            microg = MicroGState(release = repository.cachedMicroG()),
        ),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private data class CachedSourcesSnapshot(
        val repos: List<String>,
        val enabled: List<String>,
        val disabled: Set<String>,
        val active: List<ReleaseInfo>,
        val assets: List<AssetInfo>,
        val sourceApps: Map<String, List<AppInfo>>,
        val mainIds: Set<String>,
        val apps: List<AppInfo>,
        val lastChecked: Long,
    )

    private var historyAssets = emptyList<AssetInfo>()
    private var identical = emptyMap<InstalledApp, List<String>>()
    private var identifyJob: Job? = null
    private var loadJob: Job? = null
    private var sourceApps = emptyMap<String, List<AppInfo>>()
    private var refreshJob: Job? = null
    private var afterPermission: (() -> Unit)? = null
    private val waitingApks = ArrayDeque<Pair<PendingAction, File>>()
    private var activeApk: PendingAction? = null
    private val pendingAuto = ConcurrentHashMap<String, PendingAction>()
    private val updateQueue = ArrayDeque<PendingAction>()
    private var activeUpdate: PendingAction? = null
    private var autoUpdateHandledKey: String? = null

    init {
        loadCachedSources()
        viewModelScope.launch {
            val rootManager = withContext(Dispatchers.IO) { DeviceDetector.detectRootManager(appContext) }
            if (rootManager != device.rootManager) {
                device = device.copy(rootManager = rootManager)
                _state.update { it.copy(device = device) }
                rebuildUpdates()
            }
        }
        viewModelScope.launch { refresh(force = false) }
        viewModelScope.launch { refreshMicroG() }
        viewModelScope.launch {
            repository.downloads.collect { downloads ->
                _state.update { it.copy(downloads = downloads) }
                handlePendingDownloads(downloads)
            }
        }
        viewModelScope.launch {
            InstallEvents.results.collect { result -> onInstallResult(result) }
        }
    }

    private fun loadCachedSources() {
        loadJob?.cancel()
        val currentDevice = device
        loadJob = viewModelScope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                val repos = store.repos()
                val enabled = store.enabledRepos()
                val disabled = store.disabledRepos()
                val releases = repos.associateWith(repository::cachedReleases)
                val active = mergedReleases(releases, enabled)
                val assets = collectHistoryAssets(releases, enabled)
                val builds = releases.mapValues { UpdateCatalog.apps(it.value, currentDevice) }
                val mainIds = mainAppIds(builds)
                val apps = ReleaseParser.priorityApps(ReleaseParser.mergeApps(builds, enabled), mainIds)
                val lastChecked = enabled.maxOfOrNull { repo -> store.lastChecked(repo) } ?: 0L
                CachedSourcesSnapshot(
                    repos = repos,
                    enabled = enabled,
                    disabled = disabled,
                    active = active,
                    assets = assets,
                    sourceApps = builds,
                    mainIds = mainIds,
                    apps = apps,
                    lastChecked = lastChecked,
                )
            }
            historyAssets = snapshot.assets
            identical = emptyMap()
            sourceApps = snapshot.sourceApps
            _state.update {
                it.copy(
                    repos = snapshot.repos,
                    mainAppIds = snapshot.mainIds,
                    enabledRepos = snapshot.enabled,
                    disabledRepos = snapshot.disabled,
                    releases = snapshot.active,
                    apps = snapshot.apps,
                    loading = snapshot.active.isEmpty() && snapshot.apps.isEmpty(),
                    lastChecked = snapshot.lastChecked,
                )
            }
            refreshInstalled()
        }
    }

    private fun mergedReleases(releases: Map<String, List<ReleaseInfo>>, enabled: List<String>): List<ReleaseInfo> =
        enabled.flatMap { releases[it].orEmpty() }
            .sortedByDescending { ReleaseParser.releaseInstant(it.publishedAt) }

    private fun mainAppIds(sources: Map<String, List<AppInfo>>): Set<String> =
        sources[SettingsStore.DEFAULT_REPO]?.map { it.groupKey }?.toSet().orEmpty()

    fun sourceReleases(repo: String) = repository.cachedReleases(repo)

    fun refresh(force: Boolean = true) {
        if (refreshJob?.isActive == true) return
        val repos = _state.value.repos
        val currentDevice = device
        refreshJob = viewModelScope.launch {
            _state.update {
                it.copy(refreshing = true, loading = it.releases.isEmpty() && it.apps.isEmpty(), error = null)
            }
            val results = repository.fetchAll(repos, force)
            val snapshot = withContext(Dispatchers.Default) {
                val releases = results.mapValues { (source, result) ->
                    result.getOrNull() ?: repository.cachedReleases(source)
                }
                val builds = releases.mapValues { UpdateCatalog.apps(it.value, currentDevice) }
                val enabled = store.enabledRepos()
                val disabled = store.disabledRepos()
                val active = mergedReleases(releases, enabled)
                val mainIds = mainAppIds(builds)
                val apps = ReleaseParser.priorityApps(ReleaseParser.mergeApps(builds, enabled), mainIds)
                val assets = collectHistoryAssets(releases, enabled)
                val lastChecked = enabled.maxOfOrNull { source -> store.lastChecked(source) } ?: 0L
                CachedSourcesSnapshot(
                    repos = repos,
                    enabled = enabled,
                    disabled = disabled,
                    active = active,
                    assets = assets,
                    sourceApps = builds,
                    mainIds = mainIds,
                    apps = apps,
                    lastChecked = lastChecked,
                )
            }
            if (_state.value.repos != repos) return@launch
            loadJob?.cancel()
            historyAssets = snapshot.assets
            identical = emptyMap()
            sourceApps = snapshot.sourceApps
            results.forEach { (source, result) ->
                result.getOrNull()?.firstOrNull { it.assets.isNotEmpty() }?.let { store.setLastNotifiedTag(source, it.tag) }
            }
            val errors = snapshot.enabled.mapNotNull { source ->
                val result = results[source]
                when {
                    result == null -> null
                    result.isSuccess -> null
                    else -> result.exceptionOrNull()?.message ?: "Could not load $source"
                }
            }
            _state.update {
                it.copy(
                    loading = false, refreshing = false,
                    error = errors.joinToString(" ").takeIf { message -> message.isNotBlank() },
                    unavailableSources = snapshot.enabled.filter { source -> results[source]?.isFailure == true },
                    enabledRepos = snapshot.enabled,
                    disabledRepos = snapshot.disabled,
                    mainAppIds = snapshot.mainIds,
                    releases = snapshot.active,
                    apps = snapshot.apps,
                    lastChecked = snapshot.lastChecked,
                )
            }
            scanJob?.cancel()
            refreshInstalledNow()
            maybeAutoUpdate()
        }
    }

    private fun collectHistoryAssets(releases: Map<String, List<ReleaseInfo>>, enabled: List<String>? = null): List<AssetInfo> {
        val list = if (enabled == null) releases.values.flatten() else enabled.flatMap { releases[it].orEmpty() }
        return list.flatMap { it.assets }
            .filter { it.kind == AssetKind.APK && it.digest.isNotBlank() }
    }

    private var rebuildJob: Job? = null
    private var scanJob: Job? = null

    private suspend fun rebuildUpdatesNow() {
        val state = _state.value
        val enabledSources = sourceApps.filterKeys { it in state.enabledRepos }
        val groups = withContext(Dispatchers.Default) {
            UpdateCatalog.resolve(enabledSources, state.installed, device,
                repository.identities::cached, repository.identities::origin, identical)
        }
        _state.update { it.copy(updates = groups) }
    }

    private fun rebuildUpdates() {
        rebuildJob?.cancel()
        rebuildJob = viewModelScope.launch { rebuildUpdatesNow() }
    }

    fun refreshInstalled() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch { refreshInstalledNow() }
    }

    private suspend fun refreshInstalledNow() {
        val enabledSources = _state.value.enabledRepos
        val apps = (_state.value.apps + enabledSources.flatMap { sourceApps[it].orEmpty() })
            .distinctBy { it.appId }
        val scan = withContext(Dispatchers.IO) { repository.scanInstalled(apps) }
        val microgVersion = withContext(Dispatchers.IO) { MicroG.installedVersion(appContext) }
        _state.update {
            it.copy(
                installed = scan.installed, icons = scan.icons,
                microg = it.microg.copy(installedVersion = microgVersion),
            )
        }
        rebuildUpdatesNow()
        identifyJob?.cancel()
        val packages = scan.installed.values.distinct()
        val assets = historyAssets
        if (packages.isNotEmpty() && assets.isNotEmpty()) {
            identifyJob = viewModelScope.launch {
                val result = withContext(Dispatchers.IO) {
                    packages.associateWith { repository.identities.identifyInstalled(it, assets) }
                }
                identical = result
                rebuildUpdatesNow()
            }
        }
    }

    private fun restartSources() {
        refreshJob?.cancel()
        refreshJob = null
        loadCachedSources()
        refresh(force = true)
    }

    // ---------- microG ----------

    private fun microgAssetInfo(hideIcon: Boolean): AssetInfo? {
        val release = _state.value.microg.release ?: return null
        val asset = MicroG.pickAsset(release, device, hideIcon) ?: return null
        val arch = when (device.arch) {
            "arm64-v8a", "arm-v7a" -> device.arch
            else -> "all"
        }
        return AssetInfo(
            name = asset.name,
            downloadUrl = asset.downloadUrl,
            sizeBytes = asset.sizeBytes,
            appId = "microg",
            version = release.version,
            arch = arch,
            kind = AssetKind.APK,
        )
    }

    fun refreshMicroG() {
        if (_state.value.microg.loading) return
        viewModelScope.launch {
            _state.update { it.copy(microg = it.microg.copy(loading = true, error = null)) }
            repository.fetchMicroG().fold(
                onSuccess = { release ->
                    val installedVersion = withContext(Dispatchers.IO) { MicroG.installedVersion(appContext) }
                    _state.update {
                        it.copy(
                            microg = it.microg.copy(
                                loading = false,
                                error = null,
                                release = release,
                                installedVersion = installedVersion,
                            ),
                        )
                    }
                    maybeAutoUpdate()
                },
                onFailure = { error ->
                    val installedVersion = withContext(Dispatchers.IO) { MicroG.installedVersion(appContext) }
                    _state.update {
                        it.copy(
                            microg = it.microg.copy(
                                loading = false,
                                error = error.message ?: "Could not load MicroG release",
                                installedVersion = installedVersion,
                            ),
                        )
                    }
                },
            )
        }
    }

    fun installMicroG(hideIcon: Boolean = false) {
        val updated = store.update { it.copy(microgHideIcon = hideIcon) }
        _state.update { it.copy(settings = updated) }
        if (_state.value.microg.release == null) {
            _messages.tryEmit("MicroG release is not loaded yet. Check your connection and retry.")
            refreshMicroG()
            return
        }
        val assetInfo = microgAssetInfo(hideIcon)
        if (assetInfo == null) {
            _messages.tryEmit("No MicroG file matches this device")
            return
        }
        requestInstall(PendingAction(MicroG.LABEL, AssetKind.APK, assetInfo, fromUpdateAll = false))
    }

    fun openMicroG() {
        if (!InstallManager.launchApp(appContext, MicroG.PACKAGE)) {
            try {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${MicroG.PACKAGE}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
                _messages.tryEmit("The MicroG icon is hidden. Open it from the system app list.")
            } catch (_: Exception) {
                _messages.tryEmit("Could not open MicroG")
            }
        }
    }

    // ---------- onboarding ----------

    fun completeOnboarding() {
        val updated = store.update { it.copy(onboardingDone = true) }
        _state.update { it.copy(settings = updated) }
        if (_state.value.error != null && _state.value.releases.isEmpty()) refresh()
        refreshMicroG()
        maybeAutoUpdate()
    }

    fun resetOnboarding() {
        val updated = store.update { it.copy(onboardingDone = false) }
        _state.update { it.copy(settings = updated) }
    }

    // ---------- repositories ----------

    fun normalizeRepoInput(raw: String): String? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        s = s.removePrefix("https://").removePrefix("http://")
        s = s.removePrefix("www.")
        s = s.removePrefix("github.com/")
        s = s.trimEnd('/').removeSuffix(".git").trimEnd('/')
        val parts = s.split("/")
        if (parts.size != 2) return null
        val valid = Regex("^[A-Za-z0-9_.-]+$")
        if (!valid.matches(parts[0]) || !valid.matches(parts[1])) return null
        return "${parts[0]}/${parts[1]}"
    }

    fun addRepo(raw: String): String? {
        val slug = normalizeRepoInput(raw)
            ?: return "Enter a GitHub repository like owner/name or a github.com URL"
        val repos = store.repos()
        if (repos.any { it.equals(slug, ignoreCase = true) }) {
            return "$slug is already in the list"
        }
        val updated = repos + slug
        val disabled = store.disabledRepos() - slug
        val newEnabled = updated.filterNot { it in disabled }.ifEmpty { updated.take(1) }
        store.setRepos(updated)
        store.setDisabledRepos(disabled)
        _state.update {
            it.copy(
                repos = updated,
                enabledRepos = newEnabled,
                disabledRepos = disabled,
            )
        }
        _messages.tryEmit("Added $slug")
        restartSources()
        return null
    }

    fun toggleRepo(repo: String, enabled: Boolean) {
        val repos = store.repos()
        if (!repos.contains(repo)) return
        val currentlyEnabled = store.enabledRepos()
        if (!enabled && repo in currentlyEnabled && currentlyEnabled.size <= 1) {
            _messages.tryEmit("Keep at least one repository on")
            return
        }
        val disabled = store.disabledRepos().toMutableSet()
        if (enabled) disabled.remove(repo) else disabled.add(repo)
        store.setDisabledRepos(disabled)
        val newEnabled = repos.filterNot { it in disabled }.ifEmpty { repos.take(1) }
        _state.update {
            it.copy(
                enabledRepos = newEnabled,
                disabledRepos = disabled,
            )
        }
        loadCachedSources()
    }

    fun removeRepo(repo: String) {
        val repos = store.repos()
        if (repos.size <= 1) {
            _messages.tryEmit("Keep at least one repository")
            return
        }
        val updated = repos.filterNot { it == repo }
        store.setRepos(updated)
        var disabled = store.disabledRepos() - repo
        if (updated.none { it !in disabled }) disabled = disabled - updated.first()
        store.setDisabledRepos(disabled)
        val newEnabled = updated.filterNot { it in disabled }.ifEmpty { updated.take(1) }
        _state.update {
            it.copy(
                repos = updated,
                enabledRepos = newEnabled,
                disabledRepos = disabled,
            )
        }
        loadCachedSources()
        _messages.tryEmit("Removed $repo")
    }

    // ---------- installs ----------

    fun installSuggested(app: AppInfo) {
        val variant = suggestVariant(app, device)
        if (variant == null) {
            _messages.tryEmit("No build in ${app.name} matches this device")
            return
        }
        installAsset(app, variant.kind, variant.asset)
    }

    fun install(app: AppInfo, kind: AssetKind) {
        val variant = pickVariant(app, kind, device)
        if (variant == null) {
            _messages.tryEmit("No ${kind.label} file is available for ${app.name}")
            return
        }
        installAsset(app, kind, variant.asset)
    }

    fun installAsset(app: AppInfo, kind: AssetKind, asset: AssetInfo) {
        if (kind == AssetKind.APK && _state.value.optionFor(asset)?.eligible == false) {
            showInstallError("This build cannot update your app in place. Compare sources in Updates.")
            return
        }
        if (kind == AssetKind.APK && !device.supportsArch(asset.arch)) {
            showInstallError("This APK is for ${asset.arch}. Choose a build for ${device.arch} or a universal APK.")
            return
        }
        requestInstall(PendingAction(app.name, kind, asset, fromUpdateAll = false,
            target = _state.value.installed[app.appId]?.packageName))
    }

    private fun withInstallPermission(action: () -> Unit) {
        if (InstallManager.canInstallPackages(appContext)) {
            action()
        } else {
            afterPermission = action
            if (!InstallManager.openInstallPermissionSettings(appContext)) {
                afterPermission = null
                showInstallError("Open Android Settings, find Install unknown apps and allow RVMM Manager.")
            }
        }
    }

    fun onResume() {
        refreshInstalled()
        val action = afterPermission ?: return
        afterPermission = null
        if (InstallManager.canInstallPackages(appContext)) action()
        else _messages.tryEmit("Install access is off. Tap Install to try again.")
    }

    private fun requestInstall(action: PendingAction) {
        if (action.kind == AssetKind.APK && !action.inspectOnly) withInstallPermission { downloadOrInstall(action) }
        else downloadOrInstall(action)
    }

    private fun downloadOrInstall(action: PendingAction) {
        val asset = action.asset
        if (pendingAuto.containsKey(asset.key) || activeApk?.asset == asset ||
            waitingApks.any { it.first.asset == asset }) return
        val existing = repository.downloads.value[asset.key]
        if (existing is DownloadState.Completed && existing.file.exists() && existing.url == asset.downloadUrl) {
            startInstall(action, existing.file)
        } else {
            pendingAuto[asset.key] = action
            repository.startDownload(asset)
        }
    }

    fun clearInstallError() {
        _state.update { it.copy(installError = null) }
        stageNextApk()
    }

    private fun showInstallError(message: String) {
        _state.update { it.copy(installError = message) }
    }

    fun cancelDownload(assetName: String) {
        pendingAuto.remove(assetName)
        repository.cancelDownload(assetName)
        if (activeUpdate?.asset?.key == assetName) {
            updateQueue.clear()
            activeUpdate = null
        }
    }

    private fun installedPackage(app: AppInfo): String? =
        _state.value.installed[app.appId]?.packageName
            ?: app.apkPackage
            ?: app.packageName

    fun openApp(app: AppInfo) {
        val pkg = installedPackage(app) ?: return
        if (!InstallManager.launchApp(appContext, pkg)) {
            _messages.tryEmit("Could not open ${app.name}")
        }
    }

    fun uninstallApp(app: AppInfo) {
        val pm = appContext.packageManager
        val candidates = listOfNotNull(
            _state.value.installed[app.appId]?.packageName,
            app.apkPackage,
            app.packageName,
        ).distinct()
        val pkg = candidates.firstOrNull { name ->
            runCatching { pm.getPackageInfo(name, 0) }.isSuccess
        }
        if (pkg == null) {
            _messages.tryEmit("${app.name} is not installed on this device")
            return
        }
        if (!InstallManager.uninstallApp(appContext, app.name, pkg)) {
            _messages.tryEmit("Could not open the uninstaller")
        }
    }

    private fun handlePendingDownloads(downloads: Map<String, DownloadState>) {
        val names = pendingAuto.keys.toList()
        for (name in names) {
            val action = pendingAuto[name] ?: continue
            if (downloads[name] != repository.downloads.value[name]) continue
            when (val download = downloads[name]) {
                is DownloadState.Completed -> {
                    if (download.url != action.asset.downloadUrl) continue
                    pendingAuto.remove(name)
                    startInstall(action, download.file)
                }
                is DownloadState.Failed -> {
                    pendingAuto.remove(name)
                    skipCandidate(action, "Download failed: ${download.error}")
                }
                else -> Unit
            }
        }
    }

    private fun startInstall(action: PendingAction, file: File) {
        if (action.kind == AssetKind.MODULE) {
            val opened = InstallManager.openModule(appContext, file)
            _messages.tryEmit(
                if (opened) "Choose your root manager to install the module" else "No app can open the module zip",
            )
            if (action.fromUpdateAll) {
                activeUpdate = null
                continueQueue()
            }
            return
        }
        waitingApks.addLast(action to file)
        stageNextApk()
    }

    private fun stageNextApk() {
        if (activeApk != null || _state.value.installError != null) return
        val (action, file) = waitingApks.removeFirstOrNull() ?: return
        activeApk = action
        _state.update { it.copy(installing = action.label, checkingSignature = true) }
        viewModelScope.launch {
            try {
                val apk = withContext(Dispatchers.IO) {
                    try {
                        repository.identities.inspect(action.asset, file)
                    } catch (e: Exception) {
                        repository.discardDownload(action.asset.key)
                        throw e
                    }
                }
                rebuildUpdates()
                val current = InstalledScanner.installedPackage(appContext, action.target ?: apk.packageName)
                val reason = when {
                    action.asset.appId != "microg" && _state.value.enabledRepos.none { it.equals(action.asset.source, true) } ->
                        "This source is no longer enabled."
                    action.asset.appId == "microg" && apk.packageName != MicroG.PACKAGE ->
                        "This file is not the selected MicroG package."
                    apk.minSdk > device.sdkInt -> "This file needs a newer Android version."
                    current == null && action.target != null -> "The installed app changed. Refresh updates."
                    current == null -> null
                    else -> when (compatibility(current, apk, device.sdkInt)) {
                        Compatibility.MATCH -> if (action.target != null && action.updateOnly && apk.versionCode <= current.versionCode)
                            "This file is not newer than your installed version." else null
                        Compatibility.DIFFERENT_PACKAGE -> "The APK has a different package name."
                        Compatibility.DIFFERENT_SIGNER -> "The signing certificate differs from your installed app."
                        Compatibility.OLDER -> "This file would downgrade your installed version."
                        else -> "The signing certificate or Android compatibility could not be verified."
                    }
                }
                if (action.inspectOnly || reason != null) {
                    skipCandidate(action, reason)
                    return@launch
                }
                _state.update { it.copy(checkingSignature = false) }
                withContext(Dispatchers.IO) {
                    InstallManager.installApk(appContext, file, action.label, action.asset.key)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                skipCandidate(action, error.message ?: "Could not inspect the APK.")
            }
        }
    }

    private fun onInstallResult(result: InstallEvents.Result) {
        if (result.uninstall) {
            when {
                result.status == PackageInstaller.STATUS_SUCCESS -> {
                    refreshInstalled()
                    _messages.tryEmit("${result.label} uninstalled")
                }
                result.status == PackageInstaller.STATUS_FAILURE_ABORTED ->
                    _messages.tryEmit("Uninstall canceled")
                else -> {
                    val reason = result.message.orEmpty()
                    _messages.tryEmit("Could not uninstall ${result.label}" + if (reason.isNotBlank()) ": $reason" else "")
                }
            }
            return
        }
        val action = activeApk?.takeIf { it.asset.key == result.assetName }
        if (action != null) {
            activeApk = null
            _state.update { it.copy(installing = null, checkingSignature = false) }
        }
        val success = result.status == PackageInstaller.STATUS_SUCCESS
        val label = result.label
        val raw = result.message.orEmpty()
        when {
            success -> {
                action?.let { repository.identities.recordSuccess(it.asset) }
                refreshInstalled()
                _messages.tryEmit("$label installed")
            }
            result.status == PackageInstaller.STATUS_FAILURE_ABORTED ->
                _messages.tryEmit("$label installation canceled")
            else -> {
                val reason = when {
                    raw.contains("DOWNGRADE", true) -> "A newer version is already installed. Choose an equal or newer build."
                    raw.contains("signatures do not match", true) || raw.contains("UPDATE_INCOMPATIBLE", true) ->
                        "The installed app uses a different signing key. Choose a build from the same source."
                    result.status == PackageInstaller.STATUS_FAILURE_CONFLICT ->
                        "Another installed package conflicts with this build. Check the package name and source."
                    result.status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                        "Choose a build for ${device.arch} and Android ${device.androidRelease}."
                    result.status == PackageInstaller.STATUS_FAILURE_STORAGE ->
                        "Free up storage and retry the installation."
                    result.status == PackageInstaller.STATUS_FAILURE_INVALID -> {
                        repository.discardDownload(result.assetName)
                        "Android rejected this APK. Tap Install to download a fresh copy."
                    }
                    else -> raw.ifBlank { "Android could not install this file. Try another build." }
                }
                showInstallError("$label: $reason")
            }
        }
        if (action != null && activeUpdate == action) {
            activeUpdate = null
            if (success) continueQueue() else updateQueue.clear()
        }
        stageNextApk()
    }

    private fun skipCandidate(action: PendingAction, reason: String?) {
        if (activeApk == action) {
            activeApk = null
            _state.update { it.copy(installing = null, checkingSignature = false) }
        }
        val remaining = action.alternatives.filter { file -> _state.value.enabledRepos.any { it.equals(file.source, true) } }
        if (action.inspectOnly && repository.identities.cached(action.asset) == null && reason != null) {
            _messages.tryEmit("Could not check ${action.asset.source}. $reason")
        }
        if (remaining.isNotEmpty()) {
            val next = action.copy(asset = remaining.first(), alternatives = remaining.drop(1))
            if (activeUpdate == action) activeUpdate = next
            downloadOrInstall(next)
        } else {
            if (reason != null && !action.inspectOnly) {
                val message = "${action.label}: $reason Your installed app was kept."
                if (action.fromUpdateAll) _messages.tryEmit(message) else showInstallError(message)
            } else if (action.inspectOnly && repository.identities.cached(action.asset) != null) {
                _messages.tryEmit("Source check finished for ${action.label}")
            }
            if (activeUpdate == action) {
                activeUpdate = null
                continueQueue()
            }
        }
        stageNextApk()
    }

    private fun updateAction(group: PackageUpdates, batch: Boolean): PendingAction? {
        val files = group.candidates.map { it.asset }
        return PendingAction(group.app.name, AssetKind.APK, files.firstOrNull() ?: return null, batch,
            target = group.installed.packageName, alternatives = files.drop(1), updateOnly = true)
    }

    fun updatePackage(group: PackageUpdates) {
        updateAction(group, false)?.let(::requestInstall)
    }

    fun checkSignatures(group: PackageUpdates) {
        val files = group.options.filter { it.status == Compatibility.UNCHECKED }.map { it.asset }
        requestInstall(PendingAction(group.app.name, AssetKind.APK, files.firstOrNull() ?: return, false,
            target = group.installed.packageName, alternatives = files.drop(1), inspectOnly = true))
    }

    private fun batchActions() = _state.value.updates.mapNotNull { updateAction(it, true) }

    fun updateAll() {
        if (activeUpdate != null || activeApk != null || pendingAuto.isNotEmpty()) {
            _messages.tryEmit("Finish the current installation first")
            return
        }
        withInstallPermission {
            updateQueue.clear()
            updateQueue.addAll(batchActions())
            continueQueue()
        }
    }

    private fun maybeAutoUpdate() {
        val current = _state.value
        if (!current.settings.autoUpdate || !current.settings.onboardingDone || current.refreshing) return
        if (activeUpdate != null || activeApk != null || updateQueue.isNotEmpty() || pendingAuto.isNotEmpty() || afterPermission != null) return
        if (!InstallManager.canInstallPackages(appContext)) return
        val actions = batchActions().toMutableList()
        if (current.microg.hasUpdate) {
            microgAssetInfo(current.settings.microgHideIcon)?.let { asset ->
                actions += PendingAction(MicroG.LABEL, AssetKind.APK, asset, fromUpdateAll = true)
            }
        }
        if (actions.isEmpty()) return
        val key = actions.joinToString { it.asset.key }
        if (autoUpdateHandledKey == key) return
        autoUpdateHandledKey = key
        updateQueue.addAll(actions)
        _messages.tryEmit("Starting ${actions.size} updates")
        continueQueue()
    }

    private fun continueQueue() {
        if (activeUpdate != null) return
        val next = updateQueue.removeFirstOrNull() ?: return
        activeUpdate = next
        downloadOrInstall(next)
    }

    // ---------- settings ----------

    fun setThemeMode(mode: String) {
        val updated = store.update { it.copy(themeMode = mode) }
        _state.update { it.copy(settings = updated) }
    }

    fun setDynamicColor(enabled: Boolean) {
        val updated = store.update { it.copy(dynamicColor = enabled) }
        _state.update { it.copy(settings = updated) }
    }

    fun setColorScheme(scheme: com.sciencekadard.rvmm.data.AppColorScheme) {
        val updated = store.update { it.copy(dynamicColor = false, colorScheme = scheme) }
        _state.update { it.copy(settings = updated) }
    }

    fun setAmoled(enabled: Boolean) {
        val updated = store.update { it.copy(amoled = enabled) }
        _state.update { it.copy(settings = updated) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        val updated = store.update { it.copy(hapticsEnabled = enabled) }
        _state.update { it.copy(settings = updated) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        val updated = store.update { it.copy(notificationsEnabled = enabled) }
        UpdateScheduler.apply(appContext, updated)
        _state.update { it.copy(settings = updated) }
    }

    fun setNotifyNewRelease(enabled: Boolean) {
        val updated = store.update { it.copy(notifyNewRelease = enabled) }
        UpdateScheduler.apply(appContext, updated)
        _state.update { it.copy(settings = updated) }
    }

    fun setNotifyDownloads(enabled: Boolean) {
        val updated = store.update { it.copy(notifyDownloads = enabled) }
        _state.update { it.copy(settings = updated) }
    }

    fun setAutoCheckHours(hours: Int) {
        val updated = store.update { it.copy(autoCheckHours = hours) }
        UpdateScheduler.apply(appContext, updated)
        _state.update { it.copy(settings = updated) }
    }

    fun setAutoUpdate(enabled: Boolean) {
        val updated = store.update { it.copy(autoUpdate = enabled) }
        _state.update { it.copy(settings = updated) }
        autoUpdateHandledKey = null
        if (enabled) {
            maybeAutoUpdate()
        }
    }

    fun clearCache() {
        loadJob?.cancel()
        refreshJob?.cancel()
        refreshJob = null
        sourceApps = emptyMap()
        historyAssets = emptyList()
        identical = emptyMap()
        _state.update {
            it.copy(
                releases = emptyList(),
                apps = emptyList(),
                installed = emptyMap(),
                icons = emptyMap(),
                lastChecked = 0L,
                error = null,
                refreshing = false,
                loading = true,
            )
        }
        _messages.tryEmit("Cache cleared")
        loadJob = viewModelScope.launch {
            withContext(Dispatchers.IO) {
                store.repos().forEach { repository.clearReleaseCache(it) }
            }
            loadCachedSources()
            refresh(force = true)
        }
    }

    fun deleteDownloadedAsset(assetKey: String) {
        pendingAuto.remove(assetKey)
        repository.discardDownload(assetKey)
        _messages.tryEmit("Deleted downloaded build")
    }

    fun deleteDownloads() {
        repository.deleteDownloadedFiles()
        afterPermission = null
        waitingApks.clear()
        pendingAuto.clear()
        updateQueue.clear()
        activeUpdate = null
        _state.update { it.copy(downloads = emptyMap()) }
        _messages.tryEmit("Downloaded files deleted")
    }

    override fun onCleared() {
        loadJob?.cancel()
        refreshJob?.cancel()
        rebuildJob?.cancel()
        scanJob?.cancel()
        identifyJob?.cancel()
        afterPermission = null
        waitingApks.clear()
        updateQueue.clear()
        pendingAuto.clear()
        super.onCleared()
    }
}
