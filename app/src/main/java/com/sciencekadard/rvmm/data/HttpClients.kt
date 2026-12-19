package com.sciencekadard.rvmm.data

import okhttp3.OkHttpClient

/**
 * Shared base [OkHttpClient] so specialized clients created via [OkHttpClient.newBuilder]
 * reuse a single [okhttp3.ConnectionPool], [okhttp3.Dispatcher], and TLS session cache.
 */
internal object HttpClients {
    val base: OkHttpClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        OkHttpClient.Builder().build()
    }
}
