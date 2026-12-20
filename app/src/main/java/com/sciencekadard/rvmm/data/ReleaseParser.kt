package com.sciencekadard.rvmm.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.time.OffsetDateTime

object ReleaseParser {

    private val assetRegex = Regex("""^(.+?)(-module)?-v([0-9][A-Za-z0-9._-]*?)-(all|arm64-v8a|arm-v7a|x86_64|x86)\.(apk|zip)$""")
    private val fallbackTailRegex = Regex("""-(all|arm64-v8a|arm-v7a|x86_64|x86)\.(apk|zip)$""")
    private val fallbackVersionStart = Regex("""-v(?=[0-9])""")

    private val appLineRegex = Regex("""^([A-Za-z0-9][A-Za-z0-9 ._()+@-]*?):\s+(.+?)\s*$""")
    private val patchLineRegex = Regex("""^Patches:\s+(.+)$""")
    private val cliLineRegex = Regex("""^CLI:\s+(.+)$""")
    private val changelogLineRegex = Regex("""^\[Changelog]\((https://[^)]+)\)""")

    private fun isSafeHttpsUrl(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
    }

    private fun isSafeAssetName(name: String): Boolean =
        name.isNotBlank() &&
            name != "." &&
            name != ".." &&
            !name.contains('/') &&
            !name.contains('\\') &&
            !name.contains('\u0000')

    private val knownApps: Map<String, AppMeta> = mapOf(
        "youtube-morphe" to AppMeta("YouTube", "Morphe", "com.google.android.youtube", "app.morphe.android.youtube"),
        "music-morphe" to AppMeta("YouTube Music", "Morphe", "com.google.android.apps.youtube.music", "app.morphe.android.apps.youtube.music"),
        "reddit-morphe" to AppMeta("Reddit", "Morphe", "com.reddit.frontpage"),
        "googlephotos-devanced" to AppMeta("Google Photos", "DeVanced", "com.google.android.apps.photos", "app.morphe.android.apps.photos"),
        "googlephotos-morphe" to AppMeta("Google Photos", "Morphe", "com.google.android.apps.photos", "app.morphe.android.apps.photos"),
        "twitter-piko" to AppMeta("X (Twitter)", "Piko", "com.twitter.android"),
    )

    // Package name of the non-root APK when the GmsCore support patch renames it.
    private val renamedApkPackages: Map<String, String> = mapOf(
        "youtube" to "app.morphe.android.youtube",
        "music" to "app.morphe.android.apps.youtube.music",
        "youtube-music" to "app.morphe.android.apps.youtube.music",
        "googlephotos" to "app.morphe.android.apps.photos",
    )

    // Official (Play Store) signing certificate SHA-256 hashes, lowercase hex.
    private val officialSignatures: Map<String, Set<String>> = mapOf(
        "com.google.android.youtube" to setOf(
            "3d7a1223019aa39d9ea0e3436ab7c0896bfb4fb679f4de5fe7c23f326c8f994a",
            "5aad2bee6db95d17e05a08d7d1e64c10a1511879154483916b6ae6c7fd9cb0c6",
        ),
        "com.google.android.apps.youtube.music" to setOf(
            "6a2f65ec694a6a632acdcb5080912a565f903d4b8d83f0eb8e44fbdf2660d8e1",
            "a2a1ad7ba7f41dfca4514e2afeb90691719af6d0fdbed4b09bbf0ed897701ceb",
        ),
        "com.google.android.apps.photos" to setOf(
            "3d7a1223019aa39d9ea0e3436ab7c0896bfb4fb679f4de5fe7c23f326c8f994a",
            "5aad2bee6db95d17e05a08d7d1e64c10a1511879154483916b6ae6c7fd9cb0c6",
        ),
        "com.reddit.frontpage" to setOf(
            "970b91143813b4c9d5f3634f672c9fcaa5621b4efaaedafd6c235cbbb869736f",
        ),
        "com.twitter.android" to setOf(
            "0fd9a0cfb07b65950997b4e4aebdc53931392391aa406538a3b04073bc2ce2fe9",
        ),
        "com.facebook.katana" to setOf(
            "e3f9e1e0cf99d0e56a055ba65e241b3399f7cea524326b0cdd6ec1327ed0fdc1",
            "911d604446084ca7f4760b775bfc160fa8702441240a7258645d7a72c4312d27",
        ),
        "com.facebook.orca" to setOf(
            "e3f9e1e0cf99d0e56a055ba65e241b3399f7cea524326b0cdd6ec1327ed0fdc1",
            "911d604446084ca7f4760b775bfc160fa8702441240a7258645d7a72c4312d27",
        ),
    )

    private val displayNames: Map<String, String> = mapOf(
        "youtube" to "YouTube",
        "youtube-music" to "YouTube Music",
        "youtubemusic" to "YouTube Music",
        "music" to "YouTube Music",
        "reddit" to "Reddit",
        "googlephotos" to "Google Photos",
        "photos" to "Google Photos",
        "twitter" to "X (Twitter)",
        "instagram" to "Instagram",
        "tiktok" to "TikTok",
        "facebook" to "Facebook",
        "messenger" to "Messenger",
        "snapchat" to "Snapchat",
        "telegram" to "Telegram",
        "discord" to "Discord",
        "spotify" to "Spotify",
        "soundcloud" to "SoundCloud",
        "imdb" to "IMDb",
        "pinterest" to "Pinterest",
        "twitch" to "Twitch",
        "threads" to "Threads",
        "gboard" to "Gboard",
        "strava" to "Strava",
        "viber" to "Viber",
        "bandcamp" to "Bandcamp",
        "letterboxd" to "Letterboxd",
        "peacock" to "Peacock",
    )

    private val packageByPrefix: Map<String, String> = mapOf(
        "youtube" to "com.google.android.youtube",
        "music" to "com.google.android.apps.youtube.music",
        "youtube-music" to "com.google.android.apps.youtube.music",
        "reddit" to "com.reddit.frontpage",
        "googlephotos" to "com.google.android.apps.photos",
        "twitter" to "com.twitter.android",
        "twitch" to "tv.twitch.android.app",
        "instagram" to "com.instagram.android",
        "tiktok" to "com.zhiliaoapp.musically",
        "facebook" to "com.facebook.katana",
        "messenger" to "com.facebook.orca",
        "snapchat" to "com.snapchat.android",
        "telegram" to "org.telegram.messenger",
        "discord" to "com.discord",
        "spotify" to "com.spotify.music",
        "soundcloud" to "com.soundcloud.android",
        "imdb" to "com.imdb.mobile",
        "pinterest" to "com.pinterest",
    )

    private val appOrder = listOf(
        "youtube-morphe",
        "music-morphe",
        "reddit-morphe",
        "googlephotos-devanced",
        "twitter-piko",
    )

    private val archOrder = listOf("all", "arm64-v8a", "arm-v7a", "x86_64", "x86")

    fun parseReleases(json: String): List<ReleaseInfo> {
        val array = JSONArray(json)
        val result = ArrayList<ReleaseInfo>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft", false)) continue
            result += parseRelease(obj)
        }
        return result.sortedByDescending { releaseInstant(it.publishedAt) }
    }

    fun releaseInstant(iso: String): Long = runCatching {
        OffsetDateTime.parse(iso).toInstant().toEpochMilli()
    }.getOrDefault(0L)

    private fun parseRelease(obj: JSONObject): ReleaseInfo {
        val tag = obj.optString("tag_name")
        val title = obj.optString("name").ifBlank { "Release $tag" }
        val publishedAt = obj.optString("published_at").ifBlank { obj.optString("created_at") }
        val htmlUrl = obj.optString("html_url").takeIf { isSafeHttpsUrl(it) }.orEmpty()
        val body = obj.optString("body")
        val assets = ArrayList<AssetInfo>()
        val seen = HashSet<String>()
        val assetsJson = obj.optJSONArray("assets") ?: JSONArray()
        for (j in 0 until assetsJson.length()) {
            val a = assetsJson.optJSONObject(j) ?: continue
            val url = a.optString("browser_download_url")
            if (!isSafeHttpsUrl(url)) continue
            val parsed = parseAsset(
                name = a.optString("name"),
                url = url,
                size = a.optLong("size", 0L),
            ) ?: continue
            if (seen.add(parsed.name)) assets += parsed.copy(
                digest = a.optString("digest").takeIf { it.startsWith("sha256:") }.orEmpty(),
                releaseAssetId = a.optLong("id", 0L),
            )
        }
        val parsedBody = parseBody(body)
        val packages = LinkedHashMap<String, String>()
        obj.optJSONObject("rvmm_packages")?.let { map ->
            val keys = map.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val pkg = map.optString(key)
                if (pkg.isNotBlank()) packages[key] = pkg
            }
        }
        val appliedPatches = LinkedHashMap<String, List<String>>()
        obj.optJSONObject("rvmm_patches")?.let { map ->
            val keys = map.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val arr = map.optJSONArray(key) ?: continue
                val names = (0 until arr.length()).mapNotNull { idx ->
                    arr.optString(idx).trim().takeIf { it.isNotEmpty() }
                }
                if (names.isNotEmpty()) appliedPatches[key] = names
            }
        }
        val meta = LinkedHashMap<String, AppSourceMeta>()
        obj.optJSONObject("rvmm_meta")?.let { map ->
            val keys = map.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val item = map.optJSONObject(key) ?: continue
                meta[key] = AppSourceMeta(
                    name = item.optString("name"),
                    brand = item.optString("brand"),
                    group = item.optString("group"),
                    variant = item.optString("variant"),
                )
            }
        }
        val appPatches = LinkedHashMap<String, List<PatchInfo>>()
        obj.optJSONObject("rvmm_apppatches")?.let { map ->
            val keys = map.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val arr = map.optJSONArray(key) ?: continue
                val list = (0 until arr.length()).mapNotNull { idx ->
                    val item = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val source = item.optString("source").trim()
                    val changelog = item.optString("changelog").trim().takeIf { isSafeHttpsUrl(it) }
                    if (source.isEmpty() && changelog == null) null
                    else patchBundle(source, changelog)
                }
                if (list.isNotEmpty()) appPatches[key] = list
            }
        }
        return ReleaseInfo(
            tag = tag,
            title = title,
            publishedAt = publishedAt,
            htmlUrl = htmlUrl,
            body = body,
            assets = assets,
            notes = parsedBody.notes,
            patches = parsedBody.patches,
            cli = parsedBody.cli,
            packages = packages,
            appliedPatches = appliedPatches,
            meta = meta,
            appPatches = appPatches,
        )
    }

    private fun patchBundle(full: String, url: String?): PatchInfo {
        val parts = full.split("/")
        val source = if (parts.size <= 2) parts[0] else parts.take(2).joinToString("/")
        val artifact = if (parts.size <= 2) parts.getOrElse(1) { "" } else parts.drop(2).joinToString("/")
        return PatchInfo(source = source, artifact = artifact, changelogUrl = url)
    }

    private fun parseFallbackAsset(name: String, url: String, size: Long): AssetInfo? {
        val tail = fallbackTailRegex.find(name) ?: return null
        if (tail.range.last != name.lastIndex) return null
        val head = name.substring(0, tail.range.first)
        val split = fallbackVersionStart.find(head)?.range?.first ?: head.lastIndexOf("-v")
        if (split <= 0) return null
        var appId = head.substring(0, split)
        val version = head.substring(split + 2).trim()
        if (version.isEmpty()) return null
        val isModule = appId.endsWith("-module")
        if (isModule) appId = appId.removeSuffix("-module")
        if (appId.isEmpty()) return null
        val ext = tail.groupValues[2]
        if (isModule && ext != "zip") return null
        if (!isModule && ext != "apk") return null
        val kind = if (isModule) AssetKind.MODULE else AssetKind.APK
        return AssetInfo(
            name = name,
            downloadUrl = url,
            sizeBytes = size,
            appId = appId,
            version = version,
            arch = tail.groupValues[1],
            kind = kind,
        )
    }

    fun parseAsset(name: String, url: String, size: Long): AssetInfo? {
        if (!isSafeAssetName(name)) return null
        if (url.isNotEmpty() && !isSafeHttpsUrl(url)) return null
        val m = assetRegex.matchEntire(name) ?: return parseFallbackAsset(name, url, size)
        val appId = m.groupValues[1]
        val isModule = m.groupValues[2].isNotEmpty()
        val version = m.groupValues[3]
        val arch = m.groupValues[4]
        val ext = m.groupValues[5]
        if (isModule && ext != "zip") return null
        if (!isModule && ext != "apk") return null
        val kind = if (isModule) AssetKind.MODULE else AssetKind.APK
        return AssetInfo(
            name = name,
            downloadUrl = url,
            sizeBytes = size,
            appId = appId,
            version = version,
            arch = arch,
            kind = kind,
        )
    }

    private data class ParsedBody(
        val notes: List<ReleaseNote>,
        val patches: List<PatchInfo>,
        val cli: List<String>,
    )

    private fun parseBody(body: String): ParsedBody {
        val notes = ArrayList<ReleaseNote>()
        val patches = ArrayList<PatchInfo>()
        val clis = ArrayList<String>()
        val lines = body.lines().map { it.trimEnd() }
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.isEmpty()) {
                i++
                continue
            }
            val patchMatch = patchLineRegex.matchEntire(line)
            if (patchMatch != null) {
                val full = patchMatch.groupValues[1].trim()
                var url: String? = null
                val next = lines.getOrNull(i + 1)?.trim() ?: ""
                val linkMatch = changelogLineRegex.matchEntire(next)
                if (linkMatch != null) {
                    url = linkMatch.groupValues[1].takeIf { isSafeHttpsUrl(it) }
                    i++
                }
                patches += patchBundle(full, url)
                i++
                continue
            }
            val cliMatch = cliLineRegex.matchEntire(line)
            if (cliMatch != null) {
                clis += cliMatch.groupValues[1].trim()
                i++
                continue
            }
            val skipped = line.startsWith("Install ") ||
                line.startsWith("Use ") ||
                line.startsWith("[") ||
                line.startsWith("Patches") ||
                line.startsWith("CLI")
            if (!skipped) {
                val appMatch = appLineRegex.matchEntire(line)
                if (appMatch != null) {
                    val value = appMatch.groupValues[2].trim()
                    if (!value.startsWith("http")) {
                        notes += ReleaseNote(appMatch.groupValues[1].trim(), value)
                    }
                }
            }
            i++
        }
        return ParsedBody(notes, patches, clis)
    }

    fun buildApps(releases: List<ReleaseInfo>): List<AppInfo> {
        val found = LinkedHashMap<String, AppInfo>()
        for (release in releases) {
            val grouped = release.assets.groupBy { it.appId }
            for ((appId, assets) in grouped) {
                if (found.containsKey(appId)) continue
                val first = assets.firstOrNull() ?: continue
                val meta = metaFor(appId)
                val sourceMeta = release.meta[appId]
                val displayName = sourceMeta?.name?.takeIf { it.isNotBlank() } ?: meta.name
                val displayBrand = sourceMeta?.brand?.takeIf { it.isNotBlank() } ?: meta.brand
                val groupKey = normalizeGroup(sourceMeta?.group?.takeIf { it.isNotBlank() } ?: groupKeyFor(appId))
                val providedPkg = release.packages[appId]?.takeIf { it.isNotBlank() }
                val stockPkg = meta.packageName ?: providedPkg
                // The repository publishes the package name of the patched APK, for example
                // app.morphe.android.youtube or anddea.youtube. Trust it over guessed names.
                val apkPkg = when {
                    providedPkg != null && providedPkg != stockPkg -> providedPkg
                    meta.apkPackage != null -> meta.apkPackage
                    else -> apkPackageFor(appId)
                }
                val variants = assets
                    .map { AppVariant(it.kind, it.arch, it) }
                    .sortedWith(
                        compareBy(
                            { if (it.kind == AssetKind.APK) 0 else 1 },
                            { archOrder.indexOf(it.arch).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } },
                        ),
                    )
                found[appId] = AppInfo(
                    appId = appId,
                    name = displayName,
                    brand = displayBrand,
                    packageName = stockPkg,
                    apkPackage = apkPkg,
                    version = first.version,
                    releaseTag = release.tag,
                    publishedAt = release.publishedAt,
                    variants = variants,
                    notes = release.notes,
                    patches = release.appPatches[appId]?.takeIf { it.isNotEmpty() } ?: release.patches,
                    cli = release.cli,
                    releaseHtmlUrl = release.htmlUrl,
                    appliedPatches = release.appliedPatches[appId].orEmpty(),
                    repo = release.repo,
                    groupKey = groupKey,
                    variantLabel = sourceMeta?.variant.orEmpty(),
                )
            }
        }
        return sortApps(found.values)
    }

    fun sortApps(apps: Collection<AppInfo>): List<AppInfo> = apps.sortedWith(
        compareBy<AppInfo> { it.experimental }
            .thenByDescending { releaseInstant(it.publishedAt) }
            .thenBy { appOrder.indexOf(it.appId).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } }
            .thenBy { it.name },
    )

    // Merge apps from several repositories. If both have the same app, the higher version wins.
    fun mergeApps(sources: Map<String, List<AppInfo>>, order: List<String>): List<AppInfo> {
        val merged = LinkedHashMap<String, AppInfo>()
        for (repo in order) {
            for (app in sources[repo].orEmpty()) {
                val old = merged[app.appId]
                if (old == null || isUpdateAvailable(old.version, app.version)) merged[app.appId] = app
            }
        }
        return sortApps(merged.values)
    }

    // Apps that the main j-hc repository has go first, the rest are marked as other apps.
    fun priorityApps(apps: List<AppInfo>, mainIds: Set<String>): List<AppInfo> {
        val (main, other) = apps.partition { it.groupKey in mainIds }
        val mainSorted = main.sortedWith(
            compareBy<AppInfo> { it.experimental }
                .thenBy { mainRank(it.groupKey) }
                .thenByDescending { releaseInstant(it.publishedAt) }
                .thenBy { it.name },
        )
        return mainSorted + sortApps(other)
    }

    private fun mainRank(group: String): Int = when (group) {
        "youtube" -> 0
        "youtubemusic" -> 1
        "reddit" -> 2
        "googlephotos" -> 3
        "twitter" -> 4
        else -> Int.MAX_VALUE
    }

    private val knownBrands = setOf("morphe", "piko", "devanced", "revanced", "rushi")

    private fun appIdParts(appId: String): List<String> =
        appId.split("-").filter { it.isNotEmpty() && !it.equals("experimental", ignoreCase = true) }

    private fun groupKeyFor(appId: String): String {
        val parts = appIdParts(appId)
        if (parts.size > 1 && parts.last().lowercase() in knownBrands) {
            return parts.dropLast(1).joinToString("-")
        }
        return parts.joinToString("-").ifEmpty { appId }
    }

    private fun normalizeGroup(key: String): String = when (key.lowercase().replace("-", "").replace("_", "")) {
        "music", "youtubemusic" -> "youtubemusic"
        "photos", "googlephotos" -> "googlephotos"
        else -> key.lowercase()
    }

    fun appHistory(releases: List<ReleaseInfo>, appId: String): List<AppVersion> {
        val history = ArrayList<AppVersion>()
        for (release in releases) {
            val assets = release.assets.filter { it.appId == appId }
            if (assets.isEmpty()) continue
            val variants = assets
                .map { AppVariant(it.kind, it.arch, it) }
                .sortedWith(
                    compareBy(
                        { if (it.kind == AssetKind.APK) 0 else 1 },
                        { archOrder.indexOf(it.arch).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } },
                    ),
                )
            history += AppVersion(
                version = assets.first().version,
                releaseTag = release.tag,
                publishedAt = release.publishedAt,
                releaseHtmlUrl = release.htmlUrl,
                variants = variants,
                patches = release.appPatches[appId]?.takeIf { it.isNotEmpty() } ?: release.patches,
                appliedPatches = release.appliedPatches[appId].orEmpty(),
            )
        }
        return history
    }

    fun metaFor(appId: String): AppMeta {
        knownApps[appId]?.let { return it }
        val parts = appIdParts(appId)
        val brandKey = parts.lastOrNull().orEmpty()
        val brand = when (brandKey.lowercase()) {
            "morphe" -> "Morphe"
            "piko" -> "Piko"
            "devanced" -> "DeVanced"
            "revanced" -> "ReVanced"
            "rushi" -> "Rushi"
            else -> brandKey.replaceFirstChar { it.uppercase() }
        }
        val baseKey = if (parts.size > 1) parts.dropLast(1).joinToString("-") else appId
        return AppMeta(
            name = displayNames[baseKey.lowercase()] ?: displayNames[baseKey.substringBefore("-").lowercase()] ?: defaultName(baseKey),
            brand = brand,
            packageName = packageNameFor(appId),
            apkPackage = apkPackageFor(appId),
        )
    }

    private fun defaultName(key: String): String =
        key.split("-", "_", " ")
            .filter { it.isNotEmpty() }
            .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
            .ifEmpty { key.replaceFirstChar { it.uppercase() } }

    fun packageNameFor(appId: String): String? {
        knownApps[appId]?.packageName?.let { return it }
        return lookupPrefix(packageByPrefix, appIdParts(appId).joinToString("-"))
    }

    fun apkPackageFor(appId: String): String? {
        knownApps[appId]?.apkPackage?.let { return it }
        return lookupPrefix(renamedApkPackages, appIdParts(appId).joinToString("-"))
    }

    // Longest prefix first, so youtube-music-... does not match the youtube entry.
    private fun lookupPrefix(map: Map<String, String>, appId: String): String? {
        val lower = appId.lowercase()
        val key = map.keys.sortedByDescending { it.length }
            .firstOrNull { prefix -> lower == prefix || lower.startsWith("$prefix-") }
            ?: return null
        return map[key]
    }

    fun officialSignatures(packageName: String): Set<String> =
        officialSignatures[packageName] ?: emptySet()

    fun installedVersion(app: AppInfo, installed: Map<String, InstalledApp>): String? =
        installed[app.appId]?.version

    fun hasUpdate(app: AppInfo, installed: Map<String, InstalledApp>): Boolean {
        val current = installed[app.appId]?.version ?: return false
        return isUpdateAvailable(current, app.version)
    }

    fun isUpdateAvailable(installed: String?, latest: String): Boolean {
        if (installed.isNullOrBlank()) return false
        return compareVersions(installed, latest) < 0
    }

    fun compareVersions(a: String, b: String): Int {
        val pa = versionParts(a)
        val pb = versionParts(b)
        val count = maxOf(pa.size, pb.size)
        for (i in 0 until count) {
            val x = pa.getOrNull(i) ?: return -1
            val y = pb.getOrNull(i) ?: return 1
            val xn = x.toLongOrNull()
            val yn = y.toLongOrNull()
            val cmp = if (xn != null && yn != null) {
                xn.compareTo(yn)
            } else {
                x.compareTo(y, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    private fun versionParts(v: String): List<String> =
        v.trim().trimStart('v', 'V')
            .split(Regex("[^A-Za-z0-9]+"))
            .filter { it.isNotEmpty() }
}
