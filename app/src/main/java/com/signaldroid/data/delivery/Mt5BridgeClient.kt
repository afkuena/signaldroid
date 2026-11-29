package com.signaldroid.data.delivery

import com.signaldroid.data.network.HttpClient
import com.signaldroid.domain.model.Direction
import com.signaldroid.domain.model.TradeSignal
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Sends a JSON order command to the MT5 HTTP bridge (Python server + Expert Advisor).
 * Payload contract is documented in bridge/README and mt5/SignalReceiverEA.mq5.
 */
class Mt5BridgeClient(
    private val baseUrl: String,
    private val token: String
) {

    private val json = Json { ignoreUnknownKeys = true }

    fun isConfigured(): Boolean = baseUrl.isNotBlank()

    fun execute(signal: TradeSignal): Result<String> = runCatching {
        if (!isConfigured()) throw IllegalStateException("MT5 bridge belum dikonfigurasi")

        val endpoint = baseUrl.trimEnd('/') + "/order"
        val payload = buildString {
            append("{")
            append("\"token\":\"${escape(token)}\",")
            append("\"symbol\":\"XAUUSD\",")
            append("\"action\":\"${if (signal.direction == Direction.BUY) "BUY" else "SELL"}\",")
            append("\"lot\":${signal.lot},")
            append("\"sl\":${signal.sl},")
            append("\"tp\":${signal.tp},")
            append("\"comment\":\"SignalDroid #${signal.id}\"")
            append("}")
        }

        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        val req = Request.Builder()
            .url(endpoint)
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string() ?: ""
            if (!resp.isSuccessful) throw RuntimeException("Bridge HTTP ${resp.code}: ${body.take(160)}")
            val ok = runCatching {
                json.parseToJsonElement(body).jsonObject["ok"]?.jsonPrimitive?.content
            }.getOrNull()
            if (ok == "false") throw RuntimeException("MT5 menolak order: $body")
            "Eksekusi terkirim ke MT5"
        }
    }

    /** Health check used by the Settings screen. */
    fun ping(): Result<String> = runCatching {
        if (!isConfigured()) throw IllegalStateException("URL bridge kosong")
        val endpoint = baseUrl.trimEnd('/') + "/health"
        val body = HttpClient.get(endpoint)
        val status = runCatching {
            json.parseToJsonElement(body).jsonObject["status"]?.jsonPrimitive?.content
        }.getOrNull()
        if (status != "ok") throw RuntimeException("Bridge membalas: ${body.take(120)}")
        "Bridge aktif"
    }

    private fun escape(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")
}
