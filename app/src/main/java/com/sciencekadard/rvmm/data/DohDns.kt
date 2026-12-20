package com.sciencekadard.rvmm.data

import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

// DNS over HTTPS fallback. When the phone cannot look up a host name
// (for example github.com), RVMM asks Cloudflare at 1.1.1.1 by IP address.
// The 1.1.1.1 address needs no name lookup, so this works when normal DNS fails.
object DohDns : Dns {

    private const val ENDPOINT = "https://1.1.1.1/dns-query"
    private const val CACHE_MS = 5 * 60 * 1000L
    private const val MAX_CACHE_ENTRIES = 64
    private val endpointUrl = ENDPOINT.toHttpUrl()

    private class Entry(val expiresAt: Long, val addresses: List<InetAddress>)

    private val cache = ConcurrentHashMap<String, Entry>()

    // Separate client with system DNS only, so the fallback never calls itself.
    private val client = HttpClients.base.newBuilder()
        .dns(Dns.SYSTEM)
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    override fun lookup(hostname: String): List<InetAddress> {
        try {
            val system = Dns.SYSTEM.lookup(hostname)
            if (system.isNotEmpty()) return system
        } catch (_: UnknownHostException) {
            // Fall through to DNS over HTTPS.
        }
        val resolved = resolve(hostname)
        if (resolved.isNotEmpty()) return resolved
        throw UnknownHostException("Unable to resolve host \"$hostname\"")
    }

    fun resolve(hostname: String): List<InetAddress> {
        val key = hostname.lowercase()
        val now = System.currentTimeMillis()
        cache[key]?.let { if (it.expiresAt > now) return it.addresses }
        val result = query(key, "A") + query(key, "AAAA")
        if (result.isNotEmpty()) {
            if (cache.size >= MAX_CACHE_ENTRIES) {
                cache.entries.removeIf { it.value.expiresAt <= now }
                if (cache.size >= MAX_CACHE_ENTRIES) cache.clear()
            }
            cache[key] = Entry(now + CACHE_MS, result)
        }
        return result
    }

    private fun query(hostname: String, type: String): List<InetAddress> {
        return try {
            val url = endpointUrl.newBuilder()
                .addQueryParameter("name", hostname)
                .addQueryParameter("type", type)
                .build()
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/dns-json")
                .header("User-Agent", "RVMM-Manager")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string().orEmpty()
                val answers = JSONObject(body).optJSONArray("Answer") ?: return emptyList()
                val want = if (type == "A") 1 else 28
                val list = ArrayList<InetAddress>()
                for (i in 0 until answers.length()) {
                    val item = answers.optJSONObject(i) ?: continue
                    if (item.optInt("type", -1) != want) continue
                    val data = item.optString("data").trim()
                    if (data.isEmpty()) continue
                    runCatching { InetAddress.getByName(data) }.getOrNull()?.let { list += it }
                }
                list
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
