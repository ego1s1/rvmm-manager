package com.sciencekadard.rvmm.data

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed class DownloadState {
    data class Running(val downloaded: Long, val total: Long) : DownloadState() {
        val percent: Float
            get() = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    }

    data class Completed(val file: File, val url: String) : DownloadState()
    data class Failed(val error: String) : DownloadState()
}

class AppRepository(private val context: Context) {

    companion object {
        fun repoUrl(repo: String): String = "https://github.com/$repo"
    }

    val settingsStore = SettingsStore(context)
    val identities = ApkIdentities(context)

    private val api = GitHubApi()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client = HttpClients.base.newBuilder()
        .dns(DohDns)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private class ParsedReleasesEntry(
        val rawJson: String,
        val length: Int,
        val hash: Int,
        val releases: List<ReleaseInfo>,
    ) {
        fun matches(json: String): Boolean =
            rawJson === json || (length == json.length && hash == json.hashCode() && rawJson == json)
    }

    private val parsedReleasesCache = ConcurrentHashMap<String, ParsedReleasesEntry>()

    private val downloadJobs = ConcurrentHashMap<String, Job>()

    private val _downloads = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val downloads: StateFlow<Map<String, DownloadState>> = _downloads.asStateFlow()

    fun cachedReleases(repo: String): List<ReleaseInfo> {
        val json = settingsStore.cachedReleasesJson(repo) ?: run {
            parsedReleasesCache.remove(repo)
            return emptyList()
        }
        parsedReleasesCache[repo]?.takeIf { it.matches(json) }?.let { return it.releases }
        val parsed = runCatching { ReleaseParser.parseReleases(json) }.getOrElse { return emptyList() }
            .map { it.copy(repo = repo) }
        parsedReleasesCache[repo] = ParsedReleasesEntry(json, json.length, json.hashCode(), parsed)
        return parsed
    }

    fun clearReleaseCache(repo: String) {
        parsedReleasesCache.remove(repo)
        settingsStore.clearReleaseCache(repo)
    }

    suspend fun fetchReleases(repo: String, force: Boolean): Result<List<ReleaseInfo>> =
        withContext(Dispatchers.IO) {
            val etag = if (force) null else settingsStore.etag(repo)
            val fetched = if (repo.equals(SettingsStore.NULLSTORE_REPO, ignoreCase = true)) {
                api.fetchNullStore(etag)
            } else {
                api.fetch(repo, etag)
            }
            fetched.fold(
                onSuccess = { result ->
                    if (result.notModified) {
                        val cached = cachedReleases(repo)
                        settingsStore.setLastChecked(repo, System.currentTimeMillis())
                        Result.success(cached)
                    } else {
                        val tagged = result.releases.map { it.copy(repo = repo) }
                        settingsStore.setCachedReleasesJson(repo, result.rawJson)
                        parsedReleasesCache[repo] = ParsedReleasesEntry(
                            result.rawJson,
                            result.rawJson.length,
                            result.rawJson.hashCode(),
                            tagged,
                        )
                        settingsStore.setEtag(repo, result.etag)
                        settingsStore.setLastChecked(repo, System.currentTimeMillis())
                        Result.success(tagged)
                    }
                },
                onFailure = { error -> Result.failure(error) },
            )
        }

    suspend fun fetchAll(repos: List<String>, force: Boolean): Map<String, Result<List<ReleaseInfo>>> = coroutineScope {
        val requests = Semaphore(3)
        repos.map { repo -> async { repo to requests.withPermit { fetchReleases(repo, force) } } }
            .awaitAll().toMap()
    }

    fun cachedMicroG(): MicroGRelease? {
        val json = settingsStore.microgJson() ?: return null
        return runCatching { MicroG.parseLatest(json) }.getOrNull()
    }

    suspend fun fetchMicroG(): Result<MicroGRelease> =
        api.fetchMicroG(MicroG.REPO).fold(
            onSuccess = { result ->
                settingsStore.setMicrogJson(result.rawJson)
                Result.success(result.release)
            },
            onFailure = { error -> Result.failure(error) },
        )

    fun scanInstalled(apps: List<AppInfo>): InstalledScanner.ScanResult =
        InstalledScanner.scan(context, apps)

    private fun downloadDir(): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "downloads")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun startDownload(asset: AssetInfo) {
        if (downloadJobs[asset.key]?.isActive == true) return
        val job = scope.launch(start = CoroutineStart.LAZY) { runDownload(asset) }
        downloadJobs[asset.key] = job
        setState(asset.key, DownloadState.Running(0L, asset.sizeBytes))
        job.start()
    }

    fun discardDownload(assetName: String) {
        val completed = _downloads.value[assetName] as? DownloadState.Completed ?: return
        completed.file.delete()
        _downloads.update { it - assetName }
    }

    private fun setState(name: String, state: DownloadState) {
        _downloads.update { current -> current + (name to state) }
    }

    private suspend fun runDownload(asset: AssetInfo) {
        // Different repositories can publish identically named files.
        val sourceId = java.util.UUID.nameUUIDFromBytes(asset.key.toByteArray())
        val dir = File(downloadDir(), sourceId.toString())
        val target = File(dir, asset.name)
        val part = File(dir, "${asset.name}.${java.util.UUID.randomUUID()}.part")
        try {
            currentCoroutineContext().ensureActive()
            require(asset.name == File(asset.name).name && asset.name !in listOf(".", ".."))
            check(dir.isDirectory || dir.mkdirs()) { "Cannot create the download folder" }
            if (target.isFile && target.length() > 0 && (asset.sizeBytes <= 0L || target.length() == asset.sizeBytes)) {
                setState(asset.key, DownloadState.Completed(target, asset.downloadUrl))
                return
            }
            val request = Request.Builder()
                .url(asset.downloadUrl)
                .header("User-Agent", "RVMM-Manager")
                .build()
            // Some devices fail the first DNS lookup. Retry before showing an error.
            var attempt = 0
            var response: okhttp3.Response? = null
            while (attempt < 3 && response == null) {
                attempt++
                try {
                    response = client.newCall(request).execute()
                } catch (e: java.io.IOException) {
                    if (attempt >= 3) throw e
                    delay(1200L * attempt)
                }
            }
            response!!.use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Download failed (HTTP ${response.code})")
                }
                val body = response.body ?: throw IllegalStateException("Empty response")
                val total = if (body.contentLength() > 0L) body.contentLength() else asset.sizeBytes
                var downloaded = 0L
                var lastNotified = 0L
                var lastProgress = 0L
                body.byteStream().use { input ->
                    FileOutputStream(part).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = android.os.SystemClock.elapsedRealtime()
                            if (now - lastProgress >= 100L || downloaded == total) {
                                lastProgress = now
                                setState(asset.key, DownloadState.Running(downloaded, total))
                            }
                            if (now - lastNotified > 500L) {
                                lastNotified = now
                                if (settingsStore.get().notifyDownloads) {
                                    val percent = if (total > 0L) ((downloaded * 100L) / total).toInt() else 0
                                    Notifier.notifyDownloadProgress(context, asset.key, target.name, percent)
                                }
                            }
                        }
                    }
                }
                check(downloaded > 0L && (asset.sizeBytes <= 0L || downloaded == asset.sizeBytes)) {
                    "Incomplete download. Check your connection and retry."
                }
            }
            currentCoroutineContext().ensureActive()
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            setState(asset.key, DownloadState.Completed(target, asset.downloadUrl))
            if (settingsStore.get().notifyDownloads) {
                Notifier.notifyDownloadComplete(context, asset.key, target.name, true, null)
            }
        } catch (e: CancellationException) {
            part.delete()
            throw e
        } catch (e: Exception) {
            part.delete()
            currentCoroutineContext().ensureActive()
            val message = when (e) {
                is java.net.UnknownHostException ->
                    "No network connection. Check your internet connection and retry."
                is java.net.SocketTimeoutException ->
                    "The connection timed out. Check your internet connection and retry."
                else -> e.message ?: "Download failed"
            }
            setState(asset.key, DownloadState.Failed(message))
            if (settingsStore.get().notifyDownloads) {
                Notifier.notifyDownloadComplete(context, asset.key, target.name, false, message)
            }
        } finally {
            downloadJobs.remove(asset.key, currentCoroutineContext()[Job]!!)
        }
    }

    fun cancelDownload(assetName: String) {
        downloadJobs.remove(assetName)?.cancel()
        _downloads.update { it - assetName }
        Notifier.cancelDownload(context, assetName)
    }

    fun deleteDownloadedFiles() {
        downloadJobs.values.forEach { it.cancel() }
        downloadJobs.clear()
        downloadDir().listFiles()?.forEach { file ->
            if (file.isDirectory && runCatching { java.util.UUID.fromString(file.name) }.isSuccess) {
                file.listFiles()?.forEach { it.delete() }
            }
            file.delete()
        }
        _downloads.value = emptyMap()
    }
}
