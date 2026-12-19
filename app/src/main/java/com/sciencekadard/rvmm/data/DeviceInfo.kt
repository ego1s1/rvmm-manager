package com.sciencekadard.rvmm.data

import android.content.Context
import android.os.Build
import java.io.File

data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val sdkInt: Int,
    val abis: List<String>,
    val arch: String,
    val supportedArches: Set<String>,
    val rootManager: String?,
) {
    val isRootLikely: Boolean get() = rootManager != null

    val hardwareLabel: String
        get() {
            if (model.startsWith("Android SDK built for", ignoreCase = true)) return "Android emulator"
            return listOf(manufacturer, model)
                .filter { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
                .joinToString(" ")
                .ifBlank { "Android device" }
        }

    val archSummary: String
        get() = when (arch) {
            "arm64-v8a" -> "arm64-v8a, 64-bit"
            "arm-v7a" -> "arm-v7a, 32-bit"
            "x86_64" -> "x86_64, 64-bit"
            "x86" -> "x86, 32-bit"
            else -> abis.firstOrNull() ?: "unknown"
        }

    val suggestedKind: AssetKind
        get() = if (isRootLikely) AssetKind.MODULE else AssetKind.APK

    fun supportsArch(arch: String): Boolean = arch == "all" || arch in supportedArches
}

object DeviceDetector {

    fun detect(context: Context): DeviceInfo {
        return detectHardware().copy(rootManager = detectRootManager(context))
    }

    fun detectHardware(): DeviceInfo {
        val abis = Build.SUPPORTED_ABIS.toList()
        val supported = LinkedHashSet<String>()
        for (abi in abis) {
            when (abi) {
                "arm64-v8a" -> supported += "arm64-v8a"
                "armeabi-v7a" -> supported += "arm-v7a"
                "x86_64" -> supported += "x86_64"
                "x86" -> supported += "x86"
            }
        }
        val arch = when {
            "arm64-v8a" in supported -> "arm64-v8a"
            "arm-v7a" in supported -> "arm-v7a"
            "x86_64" in supported -> "x86_64"
            "x86" in supported -> "x86"
            else -> "all"
        }
        val manufacturer = Build.MANUFACTURER.orEmpty().trim().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty().trim()
        return DeviceInfo(
            manufacturer = manufacturer,
            model = model,
            androidRelease = Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT.toString(),
            sdkInt = Build.VERSION.SDK_INT,
            abis = abis,
            arch = arch,
            supportedArches = supported,
            rootManager = null,
        )
    }

    fun detectRootManager(context: Context): String? {
        val managers = listOf(
            "com.topjohnwu.magisk" to "Magisk",
            "io.github.huskydg.magisk" to "Magisk",
            "me.weishu.kernelsu" to "KernelSU",
            "com.rifsxd.ksunext" to "KernelSU Next",
            "me.bmax.apatch" to "APatch",
        )
        val pm = context.packageManager
        for ((pkg, name) in managers) {
            val installed = try {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
            if (installed) return name
        }
        val markers = listOf(
            "/data/adb/magisk",
            "/data/adb/ksu",
            "/data/adb/apatch",
            "/system/bin/su",
            "/system/xbin/su",
        )
        for (path in markers) {
            if (runCatching { File(path).exists() }.getOrDefault(false)) return "Root access"
        }
        return null
    }
}

fun suggestVariant(app: AppInfo, device: DeviceInfo): AppVariant? {
    val preferred = device.suggestedKind
    val other = if (preferred == AssetKind.APK) AssetKind.MODULE else AssetKind.APK
    return pickVariant(app, preferred, device)
        ?: if (device.isRootLikely) pickVariant(app, other, device) else null
}

fun pickVariant(app: AppInfo, kind: AssetKind, device: DeviceInfo): AppVariant? {
    val variants = app.variantsOf(kind).filter { device.supportsArch(it.arch) }
    if (variants.isEmpty()) return null
    return variants.firstOrNull { it.arch == device.arch }
        ?: variants.firstOrNull { it.arch == "all" }
        ?: variants.first()
}

fun shortArch(arch: String): String = when (arch) {
    "all" -> "universal"
    "arm64-v8a" -> "arm64-v8a"
    "arm-v7a" -> "arm-v7a"
    "x86_64" -> "x86_64"
    "x86" -> "x86"
    else -> arch
}
