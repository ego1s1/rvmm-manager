package com.sciencekadard.rvmm.data

import org.junit.Assert.*
import org.junit.Test

class UpdateCatalogTest {
    private val device = DeviceInfo("test", "test", "15", 35, listOf("arm64-v8a"), "arm64-v8a", setOf("arm64-v8a"), null)
    private val id = "music-morphe"
    private val pkg = "app.morphe.android.apps.youtube.music"
    private val installed = InstalledApp("1.0", pkg, 10, setOf("a"))
    private val match = ApkIdentity(pkg, 20, "2.0", setOf("a"), 26)

    private fun release(repo: String, version: Int, arch: String = "all", kind: AssetKind = AssetKind.APK): ReleaseInfo {
        val asset = AssetInfo("file.apk", "https://github.com/$repo/releases/download/$version/file.apk",
            100, id, "$version.0", arch, kind)
        return ReleaseInfo("v$version", "Build", "2026-01-01T00:00:00Z", "", "", listOf(asset),
            emptyList(), emptyList(), emptyList())
    }

    private fun group(
        first: ApkIdentity?, second: ApkIdentity?, origin: String? = null, version: Int = 3,
    ): PackageUpdates {
        val sources = mapOf(
            "a/newest" to UpdateCatalog.apps(listOf(release("a/newest", version)), device),
            "b/other" to UpdateCatalog.apps(listOf(release("b/other", 2)), device),
        )
        return UpdateCatalog.resolve(sources, mapOf(id to installed), device,
            { if (it.source == "a/newest") first else second }, { origin }).single()
    }

    @Test fun differentSignerNeverWinsEvenForANewerVersion() {
        val group = group(match.copy(signers = setOf("b"), version = "3.0", versionCode = 30), match)
        assertEquals("b/other", group.recommended?.repo)
        assertEquals(1, group.candidates.size)
    }

    @Test fun orderByVersionThenMatchThenRecordedSourceThenActive() {
        assertEquals("a/newest", group(null, match).recommended?.repo)
        assertEquals("b/other", group(null, match, version = 2).recommended?.repo)
        assertEquals("b/other", group(match, match, "b/other", 2).recommended?.repo)
        assertEquals("a/newest", group(match, match, version = 2).recommended?.repo)
    }

    @Test fun excludeIncompatibleAndNonIncreasingCodes() {
        assertNull(group(match.copy(packageName = "different"), match.copy(versionCode = 10)).recommended)
        assertNull(group(match.copy(minSdk = 36), match.copy(signers = emptySet())).recommended)
        assertNull(group(match.copy(versionCode = 9), match.copy(signers = setOf("a", "b"))).recommended)
    }

    @Test fun keepNewestSupportedApkEvenWithNewerModulesOrOtherArchitectures() {
        val apps = UpdateCatalog.apps(listOf(
            release("a/b", 9, kind = AssetKind.MODULE), release("a/b", 10, "x86"),
            release("a/b", 2), release("a/b", 3),
        ), device)
        assertEquals("3.0", apps.single().version)
    }

    @Test fun repositoryPackageWinsOverGuessedNameAndMatchesInstalledApp() {
        val appId = "youtube-music-anddea"
        val asset = AssetInfo("youtube-music-anddea-v21.0-all.apk",
            "https://github.com/nullcpy/rvb/releases/download/1/y.apk", 100, appId, "21.0", "all", AssetKind.APK)
        val release = ReleaseInfo("1", "Build", "2026-01-01T00:00:00Z", "", "", listOf(asset),
            emptyList(), emptyList(), emptyList(),
            packages = mapOf(appId to "anddea.youtube.music"),
            meta = mapOf(appId to AppSourceMeta("YouTube Music", "anddea", "youtubemusic", "")),
            repo = "nullcpy/rvb")
        val releases = listOf(release)
        val app = ReleaseParser.buildApps(releases).single()
        assertEquals("com.google.android.apps.youtube.music", app.packageName)
        assertEquals("anddea.youtube.music", app.apkPackage)
        assertEquals("YouTube Music", app.name)
        val installedApp = InstalledApp("20.0", "anddea.youtube.music", 5, setOf("a"))
        val sources = mapOf("nullcpy/rvb" to UpdateCatalog.apps(releases, device).map { it.copy(repo = "nullcpy/rvb") })
        val groups = UpdateCatalog.resolve(sources, mapOf(app.appId to installedApp), device, { null }, { null })
        assertEquals(1, groups.size)
        assertEquals("21.0", groups.single().newer.single().version)
    }

    @Test fun cacheKeysAreSpecificToRepoAndAssetRevision() {
        val a = release("a/repo", 2).assets.single()
        assertNotEquals(a.key, release("b/repo", 2).assets.single().key)
        assertNotEquals(a.key, a.copy(releaseAssetId = 42).key)
        assertNotEquals(a.key, a.copy(digest = "sha256:updated").key)
    }
}
