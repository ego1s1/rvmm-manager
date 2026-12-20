package com.sciencekadard.rvmm.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class FetchResult(
    val releases: List<ReleaseInfo>,
    val etag: String?,
    val notModified: Boolean,
    val rawJson: String,
)

data class MicroGFetch(
    val release: MicroGRelease,
    val rawJson: String,
)

class GitHubApi {

    private val client = HttpClients.base.newBuilder()
        .dns(DohDns)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .build()

    private fun isValidRepoSlug(repo: String): Boolean {
        val parts = repo.split("/")
        if (parts.size != 2) return false
        val segment = Regex("^[A-Za-z0-9_.-]+$")
        return parts.all { it.isNotEmpty() && it != "." && it != ".." && segment.matches(it) }
    }

    suspend fun fetch(repo: String, etag: String?): Result<FetchResult> = withContext(Dispatchers.IO) {
        if (!isValidRepoSlug(repo)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid repository name."))
        }
        try {
            val url = "https://api.github.com/repos/$repo/releases?per_page=30"
            val builder = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "RVMM-Manager")
            if (!etag.isNullOrBlank()) builder.header("If-None-Match", etag)
            client.newCall(builder.build()).execute().use { response ->
                val code = response.code
                if (code == 304) {
                    return@withContext Result.success(
                        FetchResult(emptyList(), etag, notModified = true, rawJson = ""),
                    )
                }
                if (!response.isSuccessful) {
                    val message = when (code) {
                        403, 429 -> {
                            val remaining = response.header("X-RateLimit-Remaining")
                            if (remaining == "0") {
                                "GitHub API rate limit reached. Try again in a few minutes."
                            } else {
                                "GitHub API refused the request (HTTP $code)."
                            }
                        }
                        404 -> "No releases were found for $repo."
                        else -> "GitHub API error (HTTP $code)."
                    }
                    return@withContext Result.failure(IllegalStateException(message))
                }
                val body = response.body?.string().orEmpty()
                val releases = ReleaseParser.parseReleases(body)
                Result.success(
                    FetchResult(
                        releases = releases,
                        etag = response.header("ETag"),
                        notModified = false,
                        rawJson = body,
                    ),
                )
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Network error"))
        }
    }

    suspend fun fetchNullStore(etag: String?): Result<FetchResult> = withContext(Dispatchers.IO) {
        try {
            val builder = Request.Builder()
                .url(NullStore.DATA_URL)
                .header("User-Agent", "RVMM-Manager")
            if (!etag.isNullOrBlank()) builder.header("If-None-Match", etag)
            client.newCall(builder.build()).execute().use { response ->
                val code = response.code
                if (code == 304) {
                    return@withContext Result.success(
                        FetchResult(emptyList(), etag, notModified = true, rawJson = ""),
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("NullStore catalog error (HTTP $code)."),
                    )
                }
                val body = response.body?.string().orEmpty()
                val converted = NullStore.toReleasesJson(body)
                val releases = ReleaseParser.parseReleases(converted)
                Result.success(
                    FetchResult(
                        releases = releases,
                        etag = response.header("ETag"),
                        notModified = false,
                        rawJson = converted,
                    ),
                )
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Network error"))
        }
    }

    suspend fun fetchMicroG(repo: String): Result<MicroGFetch> = withContext(Dispatchers.IO) {
        if (!isValidRepoSlug(repo)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid repository name."))
        }
        try {
            val url = "https://api.github.com/repos/$repo/releases?per_page=10"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "RVMM-Manager")
                .build()
            client.newCall(request).execute().use { response ->
                val code = response.code
                if (!response.isSuccessful) {
                    val message = when (code) {
                        403, 429 -> {
                            val remaining = response.header("X-RateLimit-Remaining")
                            if (remaining == "0") {
                                "GitHub API rate limit reached. Try again in a few minutes."
                            } else {
                                "GitHub API refused the request (HTTP $code)."
                            }
                        }
                        404 -> "No MicroG releases were found for $repo."
                        else -> "GitHub API error (HTTP $code)."
                    }
                    return@withContext Result.failure(IllegalStateException(message))
                }
                val body = response.body?.string().orEmpty()
                val release = MicroG.parseLatest(body)
                if (release == null) {
                    Result.failure(IllegalStateException("No MicroG APK was found in the latest release."))
                } else {
                    Result.success(MicroGFetch(release, body))
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Network error"))
        }
    }
}
