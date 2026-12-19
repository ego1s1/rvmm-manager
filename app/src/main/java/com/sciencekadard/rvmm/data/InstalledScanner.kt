package com.sciencekadard.rvmm.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import java.security.MessageDigest

object InstalledScanner {

    data class ScanResult(
        val installed: Map<String, InstalledApp>,
        val icons: Map<String, Bitmap>,
    )

    private data class PackageSnapshot(
        val packageName: String,
        val version: String,
        val code: Long,
        val signers: Set<String>,
        val systemApp: Boolean,
    )

    fun scan(context: Context, apps: List<AppInfo>): ScanResult {
        // Query only package names represented by this catalog. Enumerating every
        // installed package and parsing signer data for each one makes startup slow
        // on devices with large app libraries.
        val snapshots = installedSnapshots(context, apps)
        val installed = HashMap<String, InstalledApp>()
        val icons = HashMap<String, Bitmap>()
        val iconCache = HashMap<String, Bitmap?>()
        for (app in apps) {
            detect(context, app, snapshots)?.let { installed[app.appId] = it }
        }
        for (app in apps) {
            val candidates = listOfNotNull(
                installed[app.appId]?.packageName,
                app.apkPackage,
                app.packageName,
            ).distinct()
            for (pkg in candidates) {
                val icon = if (iconCache.containsKey(pkg)) iconCache[pkg] else {
                    loadIcon(context, pkg).also { iconCache[pkg] = it }
                }
                if (icon != null) {
                    icons[app.appId] = icon
                    break
                }
            }
        }
        val microg = if (iconCache.containsKey(MicroG.PACKAGE)) iconCache[MicroG.PACKAGE] else {
            loadIcon(context, MicroG.PACKAGE).also { iconCache[MicroG.PACKAGE] = it }
        }
        if (microg != null) icons["microg"] = microg
        return ScanResult(installed = installed, icons = icons)
    }

    // Check the patched package first. When the patch keeps the stock package name,
    // accept it only when the app was not installed by the Play Store and the signer is not official.
    private fun detect(
        context: Context,
        app: AppInfo,
        snapshots: Map<String, PackageSnapshot>,
    ): InstalledApp? {
        val stock = app.packageName
        val apkPkg = app.apkPackage
        val candidates = listOfNotNull(apkPkg, stock).distinct()
        if (candidates.isEmpty()) return null
        val ordered = candidates.sortedBy { pkg -> if (stock != null && pkg == stock) 1 else 0 }
        for (pkg in ordered) {
            val snap = snapshots[pkg] ?: continue
            if (!isPatched(context, stock ?: pkg, snap)) continue
            return InstalledApp(snap.version, pkg, snap.code, snap.signers)
        }
        return null
    }

    // A preloaded or Play Store app is not evidence that the user installed a patched build.
    // When the official signer is known, any other signer means the app is patched.
    // Unknown apps are accepted when they are a real user install with a readable signer.
    private fun isPatched(context: Context, stockPackage: String, snap: PackageSnapshot): Boolean {
        if (snap.systemApp) return false
        val installer = installerOf(context.packageManager, snap.packageName)
        if (installer == PLAY_STORE) return false
        if (snap.signers.isEmpty()) return installer == context.packageName
        val official = ReleaseParser.officialSignatures(stockPackage)
        if (official.isNotEmpty()) return snap.signers.none { it in official }
        return true
    }

    private fun installedSnapshots(context: Context, apps: List<AppInfo>): Map<String, PackageSnapshot> {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val candidates = apps.asSequence()
            .flatMap { sequenceOf(it.apkPackage, it.packageName) }
            .filterNotNull()
            .distinct()
            .toList()
        val map = HashMap<String, PackageSnapshot>(candidates.size)
        for (packageName in candidates) {
            val info = try {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, flags)
            } catch (_: Exception) {
                continue
            }
            map[packageName] = snapshotOf(info)
        }
        return map
    }

    private fun snapshotOf(info: android.content.pm.PackageInfo): PackageSnapshot {
        val packageName = info.packageName.orEmpty()
        return PackageSnapshot(
            packageName = packageName,
            version = info.versionName?.takeIf { it.isNotEmpty() } ?: "0",
            code = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info),
            signers = certHashes(info),
            systemApp = (info.applicationInfo?.flags ?: 0) and
                (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0,
        )
    }

    private fun snapshot(context: Context, packageName: String): PackageSnapshot? {
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val info = try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, flags)
        } catch (_: Exception) {
            return null
        }
        return snapshotOf(info)
    }

    @Suppress("DEPRECATION")
    private fun installerOf(pm: PackageManager, packageName: String): String? = try {
        if (Build.VERSION.SDK_INT >= 30) {
            pm.getInstallSourceInfo(packageName).installingPackageName
        } else {
            pm.getInstallerPackageName(packageName)
        }
    } catch (_: Exception) {
        null
    }

    fun installedPackage(context: Context, name: String): InstalledApp? {
        val snap = snapshot(context, name) ?: return null
        return InstalledApp(snap.version, name, snap.code, snap.signers)
    }

    internal fun certHashes(info: PackageInfo): Set<String> {
        val signatures = ArrayList<ByteArray>()
        if (Build.VERSION.SDK_INT >= 28) {
            val signing = info.signingInfo
            if (signing != null) {
                signing.apkContentsSigners?.forEach { signatures += it.toByteArray() }
                if (signatures.isEmpty()) {
                    signing.signingCertificateHistory?.forEach { signatures += it.toByteArray() }
                }
            }
        }
        if (signatures.isEmpty()) {
            @Suppress("DEPRECATION")
            info.signatures?.forEach { signatures += it.toByteArray() }
        }
        if (signatures.isEmpty()) return emptySet()
        val digest = MessageDigest.getInstance("SHA-256")
        return signatures.mapNotNull { cert ->
            runCatching {
                val hash = digest.digest(cert)
                val chars = CharArray(hash.size * 2)
                for (i in hash.indices) {
                    val v = hash[i].toInt() and 0xFF
                    chars[i * 2] = HEX_CHARS[v ushr 4]
                    chars[i * 2 + 1] = HEX_CHARS[v and 0x0F]
                }
                String(chars)
            }.getOrNull()
        }.toSet()
    }

    private fun loadIcon(context: Context, packageName: String): Bitmap? {
        val pm = context.packageManager
        return try {
            pm.getApplicationIcon(packageName).toBitmap(72, 72, Bitmap.Config.ARGB_8888)
        } catch (_: Exception) {
            // Package is not installed or has no icon.
            null
        }
    }

    private const val PLAY_STORE = "com.android.vending"
    private val HEX_CHARS = "0123456789abcdef".toCharArray()
}
