package com.sciencekadard.rvmm.data

enum class AssetKind(val label: String, val longLabel: String) {
    APK("APK", "Non-root APK"),
    MODULE("Module", "Root module"),
}

data class AssetInfo(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val appId: String,
    val version: String,
    val arch: String,
    val kind: AssetKind,
    val digest: String = "",
    val releaseAssetId: Long = 0,
) {
    // Filename and version alone are not unique across repositories or re-uploads.
    val key: String get() = "$downloadUrl#$releaseAssetId:$digest"
    val source: String get() = downloadUrl.substringAfter("github.com/", "").substringBefore("/releases/")
}

data class ReleaseNote(val name: String, val version: String)

data class PatchInfo(
    val source: String,
    val artifact: String,
    val changelogUrl: String?,
)

data class AppSourceMeta(
    val name: String,
    val brand: String,
    val group: String,
    val variant: String = "",
)

data class ReleaseInfo(
    val tag: String,
    val title: String,
    val publishedAt: String,
    val htmlUrl: String,
    val body: String,
    val assets: List<AssetInfo>,
    val notes: List<ReleaseNote>,
    val patches: List<PatchInfo>,
    val cli: List<String>,
    val packages: Map<String, String> = emptyMap(),
    val appliedPatches: Map<String, List<String>> = emptyMap(),
    val meta: Map<String, AppSourceMeta> = emptyMap(),
    val appPatches: Map<String, List<PatchInfo>> = emptyMap(),
    val repo: String = "",
)

data class AppVariant(
    val kind: AssetKind,
    val arch: String,
    val asset: AssetInfo,
)

data class AppVersion(
    val version: String,
    val releaseTag: String,
    val publishedAt: String,
    val releaseHtmlUrl: String,
    val variants: List<AppVariant>,
    val patches: List<PatchInfo>,
    val appliedPatches: List<String> = emptyList(),
)

data class InstalledApp(
    val version: String,
    val packageName: String,
    val versionCode: Long,
    val signers: Set<String>,
)

data class AppInfo(
    val appId: String,
    val name: String,
    val brand: String,
    val packageName: String?,
    val apkPackage: String?,
    val version: String,
    val releaseTag: String,
    val publishedAt: String,
    val variants: List<AppVariant>,
    val notes: List<ReleaseNote>,
    val patches: List<PatchInfo>,
    val cli: List<String>,
    val releaseHtmlUrl: String,
    val appliedPatches: List<String> = emptyList(),
    val repo: String = "",
    val groupKey: String = appId,
    val variantLabel: String = "",
) {
    val experimental: Boolean get() =
        appId.split("-").any { it.equals("experimental", ignoreCase = true) } ||
            variantLabel.contains("experimental", ignoreCase = true)
    fun packageFor(kind: AssetKind): String? = when (kind) {
        AssetKind.APK -> apkPackage ?: packageName
        AssetKind.MODULE -> packageName
    }
    fun variantsOf(kind: AssetKind): List<AppVariant> = variants.filter { it.kind == kind }
    val hasApk: Boolean get() = variants.any { it.kind == AssetKind.APK }
    val hasModule: Boolean get() = variants.any { it.kind == AssetKind.MODULE }
}

data class AppMeta(
    val name: String,
    val brand: String,
    val packageName: String?,
    val apkPackage: String? = null,
)

enum class AppColorScheme(val displayName: String) {
    DEFAULT("Default"),
    OCEAN("Ocean"),
    FOREST("Forest"),
    SUNSET("Sunset"),
    CATPPUCCIN("Catppuccin"),
    NORD("Nord"),
    GRUVBOX("Gruvbox"),
    DRACULA("Dracula"),
    TOKYO_NIGHT("Tokyo Night"),
    EVERFOREST("Everforest"),
    MONOCHROME("Monochrome"),
}

data class AppSettings(
    val themeMode: String = "system",
    val dynamicColor: Boolean = true,
    val colorScheme: AppColorScheme = AppColorScheme.DEFAULT,
    val amoled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val notifyNewRelease: Boolean = true,
    val notifyDownloads: Boolean = true,
    val autoCheckHours: Int = 6,
    val onboardingDone: Boolean = false,
    val autoUpdate: Boolean = false,
    val microgHideIcon: Boolean = false,
)
