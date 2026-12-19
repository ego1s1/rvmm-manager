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
        val snapshots = installedSnapshots(context)
        val installed = HashMap<String, InstalledApp>()
        val icons = HashMap<String, Bitmap>()
        for (app in apps) {
            detect(context, app, snapshots)?.let { installed[app.appId] = it }
        }
        for (app in apps) {
            val candidates = listOfNotNull(
                installed[app.appId]?.packageName,
                app.apkPackage,
                app.packageName,
            ).distinct()
            loadIcon(context, candidates)?.let { icons[app.appId] = it }
        }
        loadIcon(context, listOf(MicroG.PACKAGE))?.let { icons["microg"] = it }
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
            val snap = snapshots[pkg] ?: snapshot(context, pkg) ?: continue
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

    private fun installedSnapshots(context: Context): Map<String, PackageSnapshot> {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val list: List<PackageInfo> = try {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(flags)
        } catch (_: Exception) {
            return emptyMap()
        }
        val map = HashMap<String, PackageSnapshot>(list.size)
        for (info in list) {
            map[info.packageName] = snapshotOf(info)
        }
        return map
    }

    private fun snapshot(context: Context, packageName: String): PackageSnapshot? {
        val pm = context.packageManager
        val info: PackageInfo = try {
            val flags = if (Build.VERSION.SDK_INT >= 28) {
                PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
            } else {
                PackageManager.GET_SIGNATURES
            }
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, flags)
        } catch (_: Exception) {
            return null
        }
        return snapshotOf(info)
    }

    private fun snapshotOf(info: PackageInfo): PackageSnapshot {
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
                digest.digest(cert).joinToString("") { b -> "%02x".format(b) }
            }.getOrNull()
        }.toSet()
    }

    private fun loadIcon(context: Context, packages: List<String>): Bitmap? {
        val pm = context.packageManager
        for (pkg in packages) {
            try {
                val drawable = pm.getApplicationIcon(pkg)
                return drawable.toBitmap(128, 128, Bitmap.Config.ARGB_8888)
            } catch (_: Exception) {
                // Package is not installed or has no icon.
            }
        }
        return null
    }

    private const val PLAY_STORE = "com.android.vending"
}
