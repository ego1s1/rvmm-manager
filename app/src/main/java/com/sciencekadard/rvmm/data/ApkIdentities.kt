package com.sciencekadard.rvmm.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

class ApkIdentities(private val context: Context) {
    private val prefs = context.getSharedPreferences("apk_identities", Context.MODE_PRIVATE)

    fun cached(asset: AssetInfo): ApkIdentity? {
        val raw = prefs.getString(asset.key, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            ApkIdentity(json.getString("package"), json.getLong("code"), json.getString("version"),
                json.getString("signers").split(",").filter(String::isNotBlank).toSet(), json.getInt("minSdk"))
        }.getOrNull()
    }

    private fun digestOf(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return "sha256:" + digest.digest().joinToString("") { "%02x".format(it) }
    }

    // A matching binary is stronger evidence than a signing key shared across releases.
    // Read only the installed base APK, never app data. A split install may have no match.
    @Suppress("DEPRECATION")
    fun identifyInstalled(app: InstalledApp, assets: List<AssetInfo>): List<String> {
        if (assets.isEmpty() || app.signers.isEmpty()) return emptyList()
        return runCatching {
            val pkg = context.packageManager.getPackageInfo(app.packageName, 0)
            val info = pkg.applicationInfo ?: return emptyList()
            if (PackageInfoCompat.getLongVersionCode(pkg) != app.versionCode || !info.splitSourceDirs.isNullOrEmpty()) {
                return emptyList()
            }
            val file = File(info.sourceDir)
            val possible = assets.filter { it.sizeBytes == file.length() && it.digest.isNotBlank() }
            if (possible.isEmpty()) return emptyList()
            val cacheKey = "installed:${app.packageName}"
            val stamp = "${pkg.lastUpdateTime}:${file.length()}:${info.sourceDir}:"
            val hash = prefs.getString(cacheKey, null)?.takeIf { it.startsWith(stamp) }?.removePrefix(stamp)
                ?: digestOf(file).also { prefs.edit().putString(cacheKey, stamp + it).apply() }
            val matches = possible.filter { it.digest.equals(hash, ignoreCase = true) }
            val identity = ApkIdentity(app.packageName, app.versionCode, app.version, app.signers, info.minSdkVersion)
            matches.forEach { remember(it, identity) }
            matches.map { it.source }.distinct()
        }.getOrDefault(emptyList())
    }

    // Cached results are for ranking only. Inspect the actual file before every commit.
    @Suppress("DEPRECATION")
    fun inspect(asset: AssetInfo, file: File): ApkIdentity {
        if (asset.digest.isNotBlank()) {
            check(asset.digest.equals(digestOf(file), ignoreCase = true)) {
                "The file does not match the GitHub release. Refresh the sources and retry."
            }
        }
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
            ?: error("Android could not read the APK. Try another source.")
        val apk = ApkIdentity(
            info.packageName, PackageInfoCompat.getLongVersionCode(info), info.versionName.orEmpty(),
            InstalledScanner.certHashes(info), info.applicationInfo?.minSdkVersion ?: 0,
        )
        check(apk.signers.isNotEmpty()) { "Android could not read the APK signing certificate." }
        remember(asset, apk)
        return apk
    }

    private fun remember(asset: AssetInfo, apk: ApkIdentity) {
        val json = JSONObject().put("package", apk.packageName).put("code", apk.versionCode)
            .put("version", apk.version).put("signers", apk.signers.sorted().joinToString(",")).put("minSdk", apk.minSdk)
        prefs.edit().putString(asset.key, json.toString()).apply()
    }

    private fun key(app: InstalledApp) =
        "origin:${app.packageName}:${app.versionCode}:${app.signers.sorted().joinToString(",")}"

    fun origin(app: InstalledApp): String? = prefs.getString(key(app), null)

    fun recordSuccess(asset: AssetInfo) {
        val info = cached(asset) ?: return
        val current = InstalledScanner.installedPackage(context, info.packageName) ?: return
        if (info.versionCode == current.versionCode && info.signers == current.signers && asset.source.isNotBlank()) {
            prefs.edit().putString(key(current), asset.source).apply()
        }
    }
}
