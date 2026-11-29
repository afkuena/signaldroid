package com.signaldroid.data.network

import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Shared, lazily-initialised client. Created only after the user enables a network feature. */
object HttpClient {
    private var instance: OkHttpClient? = null

    fun get(url: String, headers: Map<String, String> = emptyMap()): String {
        val client = instance ?: OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build().also { instance = it }

        val req = Request.Builder()
            .url(url)
            .apply { headers.forEach { (k, v) -> addHeader(k, v) } }
            .build()

        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string() ?: ""
            if (!resp.isSuccessful) throw RuntimeException("HTTP ${resp.code}: ${resp.message}")
            return body
        }
    }
}
