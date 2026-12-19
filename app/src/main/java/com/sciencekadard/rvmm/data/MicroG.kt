package com.sciencekadard.rvmm.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class MicroGAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
) {
    val key: String get() = "$downloadUrl#0:"
}

data class MicroGRelease(
    val version: String,
    val tag: String,
    val publishedAt: String,
    val htmlUrl: String,
    val assets: List<MicroGAsset>,
)

data class MicroGState(
    val installedVersion: String? = null,
    val release: MicroGRelease? = null,
    val loading: Boolean = false,
    val error: String? = null,
) {
    val installed: Boolean get() = installedVersion != null
    val hasUpdate: Boolean
        get() {
            val current = installedVersion ?: return false
            val latest = release?.version ?: return false
            return ReleaseParser.compareVersions(current, latest) < 0
        }
}

object MicroG {
    const val REPO = "MorpheApp/MicroG-RE"
    const val PACKAGE = "app.revanced.android.gms"
    const val LABEL = "MicroG"
    const val RELEASES_URL = "https://github.com/MorpheApp/MicroG-RE/releases"

    fun installedVersion(context: Context): String? {
        return try {
            @Suppress("DEPRECATION")
            val info = context.packageManager.getPackageInfo(PACKAGE, 0)
            info.versionName?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    fun parseLatest(json: String): MicroGRelease? {
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return null
        var stable: MicroGRelease? = null
        var pre: MicroGRelease? = null
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft", false)) continue
            val release = parseObject(obj) ?: continue
            if (obj.optBoolean("prerelease", false)) {
                if (pre == null) pre = release
            } else if (stable == null) {
                stable = release
            }
        }
        return stable ?: pre
    }

    private fun parseObject(obj: JSONObject): MicroGRelease? {
        val tag = obj.optString("tag_name")
        if (tag.isBlank()) return null
        val assetsJson = obj.optJSONArray("assets") ?: return null
        val assets = ArrayList<MicroGAsset>()
        for (i in 0 until assetsJson.length()) {
            val a = assetsJson.optJSONObject(i) ?: continue
            val name = a.optString("name")
            val url = a.optString("browser_download_url")
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                assets += MicroGAsset(name = name, downloadUrl = url, sizeBytes = a.optLong("size", 0L))
            }
        }
        if (assets.isEmpty()) return null
        return MicroGRelease(
            version = tag,
            tag = tag,
            publishedAt = obj.optString("published_at"),
            htmlUrl = obj.optString("html_url").ifBlank { RELEASES_URL },
            assets = assets,
        )
    }

    fun pickAsset(release: MicroGRelease, device: DeviceInfo, hideIcon: Boolean = false): MicroGAsset? {
        val pool = release.assets.filter { it.name.contains("noicon", ignoreCase = true) == hideIcon }
        val abi = when (device.arch) {
            "arm64-v8a" -> "arm64-v8a"
            "arm-v7a" -> "armeabi-v7a"
            "x86", "x86_64" -> device.arch
            else -> null
        }
        val exact = abi?.let { arch -> pool.firstOrNull { it.name.endsWith("-$arch.apk", true) } }
        return exact ?: pool.firstOrNull { assetArchLabel(it) == "universal" }
    }

    fun assetArchLabel(asset: MicroGAsset): String = when {
        asset.name.contains("arm64-v8a", ignoreCase = true) -> "arm64-v8a"
        asset.name.contains("armeabi-v7a", ignoreCase = true) -> "armv7 (32-bit)"
        asset.name.contains("x86_64", ignoreCase = true) -> "x86_64"
        asset.name.contains("x86", ignoreCase = true) -> "x86"
        else -> "universal"
    }
}
