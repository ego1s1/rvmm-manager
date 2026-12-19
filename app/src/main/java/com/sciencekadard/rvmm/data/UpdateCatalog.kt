package com.sciencekadard.rvmm.data

data class ApkIdentity(
    val packageName: String,
    val versionCode: Long,
    val version: String,
    val signers: Set<String>,
    val minSdk: Int,
)

enum class Compatibility { UNCHECKED, MATCH, DIFFERENT_SIGNER, DIFFERENT_PACKAGE, OLDER, UNSUPPORTED, UNREADABLE }

fun compatibility(installed: InstalledApp, apk: ApkIdentity?, sdk: Int): Compatibility = when {
    apk == null -> Compatibility.UNCHECKED
    apk.packageName != installed.packageName -> Compatibility.DIFFERENT_PACKAGE
    apk.signers.isEmpty() || installed.signers.isEmpty() -> Compatibility.UNREADABLE
    apk.signers != installed.signers -> Compatibility.DIFFERENT_SIGNER
    apk.minSdk > sdk -> Compatibility.UNSUPPORTED
    apk.versionCode < installed.versionCode -> Compatibility.OLDER
    else -> Compatibility.MATCH
}

data class UpdateOption(
    val repo: String,
    val app: AppInfo,
    val asset: AssetInfo,
    val identity: ApkIdentity?,
    val status: Compatibility,
) {
    val version: String get() = identity?.version?.ifBlank { null } ?: asset.version
    val eligible: Boolean get() = status == Compatibility.MATCH || status == Compatibility.UNCHECKED
    val experimental: Boolean get() = app.experimental
}

data class PackageUpdates(
    val installed: InstalledApp,
    val app: AppInfo,
    val origin: String?,
    val options: List<UpdateOption>,
    val identicalSources: List<String> = emptyList(),
) {
    val newer: List<UpdateOption> get() = options.filter { option ->
        val code = option.identity?.versionCode
        if (code != null) code > installed.versionCode
        else ReleaseParser.isUpdateAvailable(installed.version, option.version)
    }
    val candidates: List<UpdateOption> get() = newer.filter { it.eligible }
    val recommended: UpdateOption? get() = candidates.firstOrNull()
    val experimentalCandidates: List<UpdateOption> get() = candidates.filter { it.experimental }
}

object UpdateCatalog {
    // One newest build per app and source. A newer module-only release must not hide the APK.
    // When no APK fits the device, keep the newest APK anyway so the app stays visible.
    fun apps(releases: List<ReleaseInfo>, device: DeviceInfo): List<AppInfo> {
        val supportedTop = HashMap<String, String>()
        val apkTop = HashMap<String, String>()
        val moduleTop = HashMap<String, String>()
        fun bump(map: HashMap<String, String>, id: String, version: String) {
            val old = map[id]
            if (old == null || ReleaseParser.isUpdateAvailable(old, version)) map[id] = version
        }
        for (release in releases) {
            for (asset in release.assets) when (asset.kind) {
                AssetKind.APK -> {
                    bump(apkTop, asset.appId, asset.version)
                    if (device.supportsArch(asset.arch)) bump(supportedTop, asset.appId, asset.version)
                }
                AssetKind.MODULE -> bump(moduleTop, asset.appId, asset.version)
            }
        }
        val target = HashMap<String, String>()
        for (id in apkTop.keys) target[id] = supportedTop[id] ?: apkTop.getValue(id)
        for (id in moduleTop.keys) if (id !in target) target[id] = moduleTop.getValue(id)

        val newest = linkedMapOf<String, AppInfo>()
        for (release in releases) {
            val keep = release.assets.filter { asset -> asset.version == target[asset.appId] }
            if (keep.isEmpty()) continue
            for (app in ReleaseParser.buildApps(listOf(release.copy(assets = keep)))) {
                val old = newest[app.appId]
                if (old == null || ReleaseParser.isUpdateAvailable(old.version, app.version)) newest[app.appId] = app
            }
        }
        return newest.values.toList()
    }

    fun rank(
        options: List<UpdateOption>,
        origin: String?,
    ): List<UpdateOption> = options.sortedWith(
        compareByDescending<UpdateOption> { it.eligible }
            .thenBy { it.experimental }
            .thenComparator { a, b -> ReleaseParser.compareVersions(b.version, a.version) }
            .thenByDescending { it.status == Compatibility.MATCH }
            .thenByDescending { it.identity?.versionCode ?: 0L }
            .thenByDescending { it.repo == origin }
            .thenByDescending { it.app.publishedAt }
            .thenBy { it.repo },
    )

    fun resolve(
        sources: Map<String, List<AppInfo>>,
        installed: Map<String, InstalledApp>,
        device: DeviceInfo,
        identity: (AssetInfo) -> ApkIdentity?,
        origin: (InstalledApp) -> String?,
        identical: Map<InstalledApp, List<String>> = emptyMap(),
    ): List<PackageUpdates> {
        val apps = sources.values.flatten().distinctBy { it.appId }
        val byPackage = apps.mapNotNull { app -> installed[app.appId]?.let { it to app } }
            .distinctBy { it.first.packageName }
        return byPackage.map { (current, app) ->
            val recorded = origin(current)
            val options = sources.flatMap { (repo, builds) ->
                builds.mapNotNull { build ->
                    val apk = pickVariant(build, AssetKind.APK, device)?.asset ?: return@mapNotNull null
                    val info = identity(apk)
                    if (build.packageFor(AssetKind.APK) != current.packageName && info?.packageName != current.packageName) {
                        return@mapNotNull null
                    }
                    UpdateOption(repo, build, apk, info, compatibility(current, info, device.sdkInt))
                }
            }
            val matches = identical[current].orEmpty()
            PackageUpdates(current, app, recorded, rank(options, recorded ?: matches.singleOrNull()), matches)
        }.sortedBy { it.app.name }
    }
}
