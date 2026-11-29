package com.signaldroid.data.delivery

import com.signaldroid.data.network.HttpClient
import com.signaldroid.domain.model.Direction
import com.signaldroid.domain.model.TradeSignal
import java.net.URLEncoder

/**
 * Sends formatted signal text to a personal WhatsApp number using CallMeBot.
 * The user activates CallMeBot once (text the bot) to obtain their API key.
 */
class WhatsAppSender(
    private val phone: String,
    private val apiKey: String
) {

    fun isConfigured(): Boolean = phone.isNotBlank() && apiKey.isNotBlank()

    fun send(signal: TradeSignal): Result<String> = runCatching {
        if (!isConfigured()) throw IllegalStateException("CallMeBot belum dikonfigurasi")

        val message = formatMessage(signal)
        val encodedText = URLEncoder.encode(message, "UTF-8")
        val phoneClean = phone.replace(" ", "").replace("-", "")
        val url = "https://api.callmebot.com/whatsapp.php?phone=$phoneClean" +
            "&text=$encodedText&apikey=$apiKey"

        val response = HttpClient.get(url)
        if (response.contains("invalid", ignoreCase = true) || response.contains("error", ignoreCase = true)) {
            throw RuntimeException("CallMeBot menolak: ${response.take(160).trim()}")
        }
        "Terkirim"
    }

    private fun formatMessage(s: TradeSignal): String {
        val arrow = if (s.direction == Direction.BUY) "🟢 BUY" else "🔴 SELL"
        return buildString {
            appendLine("📊 *SIGNAL XAUUSD* $arrow")
            appendLine("━━━━━━━━━━━━━━")
            appendLine("💰 Entry : ${fmt(s.entry)}")
            appendLine("🛑 SL    : ${fmt(s.sl)}")
            appendLine("🎯 TP    : ${fmt(s.tp)}")
            appendLine("📦 Lot   : ${s.lot}")
            appendLine("⚖️ Risk  : ${s.riskPct}%")
            appendLine("📈 Conf  : ${s.confidence}%")
            append("🕐 ${s.symbol} • ${s.source}")
        }
    }

    private fun fmt(v: Double) = String.format("%.2f", v)
}
