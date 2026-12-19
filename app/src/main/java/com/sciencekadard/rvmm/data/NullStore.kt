package com.sciencekadard.rvmm.data

import org.json.JSONArray
import org.json.JSONObject

// NullStore (nullcpy/rvb) publishes one GitHub release per numbered build plus the
// "stable" and "beta" archive releases. The public site reads its catalog from
// nullcpy/nullcpy.github.io/data.json. This object turns that catalog into the
// release shape that ReleaseParser already reads.
object NullStore {
    const val REPO = "nullcpy/rvb"
    const val DATA_URL = "https://raw.githubusercontent.com/nullcpy/nullcpy.github.io/main/data.json"

    private val unsafeTitle = Regex("[^A-Za-z0-9 ._()+@-]")
    private val extraSpaces = Regex("\\s+")

    private class Bucket(val tag: String) {
        var publishedAt: String = ""
        var htmlUrl: String = ""
        var patchSource: String = ""
        var changelogUrl: String = ""
        val assets = LinkedHashMap<String, JSONObject>()
        val packages = LinkedHashMap<String, String>()
        val notes = LinkedHashMap<String, String>()
        val patches = LinkedHashMap<String, List<String>>()
        val meta = LinkedHashMap<String, JSONObject>()
        val appPatches = LinkedHashMap<String, MutableList<JSONObject>>()
        val appIds = HashSet<String>()
    }

    private fun refOf(obj: JSONObject, name: String): Int =
        if (obj.has(name) && !obj.isNull(name)) obj.optInt(name, -1) else -1

    private fun resolveSet(table: JSONArray?, ref: Int, inline: JSONArray?): List<String> {
        val arr = if (ref >= 0 && table != null && ref < table.length()) table.optJSONArray(ref) else inline
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            arr.optString(i).trim().takeIf { it.isNotEmpty() }
        }
    }

    private fun JSONObject.stringOrNull(name: String): String? =
        if (isNull(name)) null else optString(name).takeIf { it.isNotBlank() }

    private fun variantKey(variant: String?, subVariant: String?): String =
        "${variant ?: "null"}|${subVariant ?: "null"}"

    private fun releaseTitle(tag: String): String = when (tag) {
        "stable" -> "Stable builds"
        "beta" -> "Beta builds"
        else -> "Build No. $tag"
    }

    fun toReleasesJson(dataJson: String): String {
        val root = runCatching { JSONObject(dataJson) }.getOrNull() ?: return "[]"
        val apps = root.optJSONArray("apps") ?: return "[]"
        val patchSetsTable = root.optJSONArray("patchSets")
        val changelogSetsTable = root.optJSONArray("changelogSets")
        val patchSourceSetsTable = root.optJSONArray("patchSourceSets")
        val buckets = LinkedHashMap<String, Bucket>()

        for (i in 0 until apps.length()) {
            val app = apps.optJSONObject(i) ?: continue
            val appKey = app.optString("appKey")
            val appName = app.optString("appName").ifBlank { appKey }
            val brands = app.optJSONArray("brands") ?: continue
            for (j in 0 until brands.length()) {
                val brand = brands.optJSONObject(j) ?: continue
                val brandName = brand.optString("brandName").ifBlank { brand.optString("brandKey") }
                val rawTitle = "$appName ($brandName)".replace(unsafeTitle, " ").replace(extraSpaces, " ").trim()
                val noteTitle = rawTitle.ifBlank { appName.replace(unsafeTitle, " ").replace(extraSpaces, " ").trim() }

                val variantPackages = HashMap<String, String>()
                brand.optJSONArray("variants")?.let { variants ->
                    for (v in 0 until variants.length()) {
                        val item = variants.optJSONObject(v) ?: continue
                        val pkg = item.optString("packageName")
                        if (pkg.isNotBlank()) {
                            variantPackages[variantKey(item.stringOrNull("variant"), item.stringOrNull("subVariant"))] = pkg
                        }
                    }
                }

                val builds = brand.optJSONArray("builds") ?: continue
                for (b in 0 until builds.length()) {
                    val build = builds.optJSONObject(b) ?: continue
                    val tag = if (build.optBoolean("isArchive", false)) {
                        build.optString("releaseId")
                    } else {
                        build.optString("build")
                    }
                    if (tag.isBlank()) continue
                    val bucket = buckets.getOrPut(tag) { Bucket(tag) }

                    val publishedAt = build.optString("publishedAt")
                    if (publishedAt > bucket.publishedAt) bucket.publishedAt = publishedAt
                    val url = build.optString("releaseUrl")
                    if (bucket.htmlUrl.isBlank() && url.isNotBlank()) bucket.htmlUrl = url
                    if (bucket.patchSource.isBlank()) {
                        bucket.patchSource = resolveSet(
                            patchSourceSetsTable,
                            refOf(build, "patchSourceRef"),
                            build.optJSONArray("patchSources"),
                        ).firstOrNull().orEmpty()
                    }
                    if (bucket.changelogUrl.isBlank()) {
                        bucket.changelogUrl = resolveSet(
                            changelogSetsTable,
                            refOf(build, "changelogRef"),
                            build.optJSONArray("changelogs"),
                        ).firstOrNull().orEmpty()
                    }

                    val packageName = variantPackages[
                        variantKey(build.stringOrNull("variant"), build.stringOrNull("subVariant")),
                    ] ?: variantPackages["null|null"]
                    val variantLabel = listOfNotNull(
                        build.stringOrNull("variant"),
                        build.stringOrNull("subVariant"),
                    ).joinToString(" · ")
                    val buildPatchSource = resolveSet(
                        patchSourceSetsTable,
                        refOf(build, "patchSourceRef"),
                        build.optJSONArray("patchSources"),
                    ).firstOrNull().orEmpty()
                    val buildChangelog = resolveSet(
                        changelogSetsTable,
                        refOf(build, "changelogRef"),
                        build.optJSONArray("changelogs"),
                    ).firstOrNull().orEmpty()
                    val version = build.optString("version")
                    val assets = build.optJSONArray("assets") ?: continue
                    for (a in 0 until assets.length()) {
                        val asset = assets.optJSONObject(a) ?: continue
                        val name = asset.optString("name")
                        if (name.isBlank()) continue
                        if (!bucket.assets.containsKey(name)) {
                            val json = JSONObject()
                            json.put("name", name)
                            json.put("browser_download_url", asset.optString("browser_download_url"))
                            json.put("size", asset.optLong("size", 0L))
                            json.put("id", 0L)
                            json.put("digest", "")
                            bucket.assets[name] = json
                        }
                        val appId = ReleaseParser.parseAsset(
                            name,
                            asset.optString("browser_download_url"),
                            asset.optLong("size", 0L),
                        )?.appId ?: continue
                        bucket.appIds += appId
                        if (!bucket.meta.containsKey(appId)) {
                            val meta = JSONObject()
                            meta.put("name", appName)
                            meta.put("brand", brandName)
                            meta.put("group", appKey.ifBlank { appName })
                            meta.put("variant", variantLabel)
                            bucket.meta[appId] = meta
                        }
                        val patchRef = refOf(asset, "patchSetRef").let { if (it >= 0) it else refOf(build, "patchSetRef") }
                        val patchNames = resolveSet(patchSetsTable, patchRef, build.optJSONArray("patchSets"))
                        if (patchNames.isNotEmpty()) bucket.patches.putIfAbsent(appId, patchNames)
                        if (buildPatchSource.isNotBlank() || buildChangelog.isNotBlank()) {
                            val list = bucket.appPatches.getOrPut(appId) { ArrayList() }
                            val exists = list.any {
                                it.optString("source") == buildPatchSource && it.optString("changelog") == buildChangelog
                            }
                            if (!exists) {
                                val item = JSONObject()
                                item.put("source", buildPatchSource)
                                item.put("changelog", buildChangelog)
                                list += item
                            }
                        }
                        if (!packageName.isNullOrBlank()) bucket.packages.putIfAbsent(appId, packageName)
                        if (noteTitle.isNotBlank() && version.isNotBlank()) {
                            bucket.notes.putIfAbsent(appId, "$noteTitle: $version")
                        }
                    }
                }
            }
        }

        val out = JSONArray()
        for (bucket in buckets.values) {
            val release = JSONObject()
            release.put("tag_name", bucket.tag)
            release.put("name", releaseTitle(bucket.tag))
            release.put("published_at", bucket.publishedAt)
            release.put(
                "html_url",
                bucket.htmlUrl.ifBlank { "https://github.com/nullcpy/rvb/releases/tag/${bucket.tag}" },
            )
            val body = buildString {
                append(bucket.notes.values.joinToString("\n"))
                if (bucket.patchSource.isNotBlank() && bucket.appIds.size <= 1) {
                    if (isNotEmpty()) append("\n")
                    append("Patches: ").append(bucket.patchSource)
                    if (bucket.changelogUrl.isNotBlank()) append("\n[Changelog](").append(bucket.changelogUrl).append(")")
                }
            }
            release.put("body", body)
            release.put("assets", JSONArray(bucket.assets.values.toList()))
            release.put("rvmm_packages", JSONObject(bucket.packages))
            val patchesJson = JSONObject()
            for ((appId, names) in bucket.patches) patchesJson.put(appId, JSONArray(names))
            release.put("rvmm_patches", patchesJson)
            release.put("rvmm_meta", JSONObject(bucket.meta))
            val appPatchesJson = JSONObject()
            for ((appId, list) in bucket.appPatches) appPatchesJson.put(appId, JSONArray(list))
            release.put("rvmm_apppatches", appPatchesJson)
            out.put(release)
        }
        return out.toString()
    }
}
