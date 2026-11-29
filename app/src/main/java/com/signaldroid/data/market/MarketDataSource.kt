package com.signaldroid.data.market

import com.signaldroid.data.network.HttpClient
import com.signaldroid.domain.model.Candle
import com.signaldroid.domain.model.Timeframe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

interface MarketDataSource {
    fun fetchCandles(timeframe: Timeframe, outputSize: Int): List<Candle>
    fun currentPrice(): Double
}

/** Twelve Data — primary source when the user supplies an API key. */
class TwelveDataSource(private val apiKey: String) : MarketDataSource {

    private val json = Json { ignoreUnknownKeys = true }

    override fun fetchCandles(timeframe: Timeframe, outputSize: Int): List<Candle> {
        val interval = when (timeframe) {
            Timeframe.M5 -> "5min"
            Timeframe.M15 -> "15min"
            Timeframe.H1 -> "1h"
            Timeframe.H4 -> "4h"
        }
        val url = "https://api.twelvedata.com/time_series" +
            "?symbol=XAU/USD&interval=$interval&outputsize=$outputSize" +
            "&timezone=UTC&order=ASC&format=JSON&apikey=$apiKey"

        val body = HttpClient.get(url)
        val root = json.parseToJsonElement(body).jsonObject

        // Error payloads come back with a "status":"error" or "code" field
        val status = root["status"]?.jsonPrimitive?.content
        if (status == "error" || root.containsKey("code")) {
            val msg = root["message"]?.jsonPrimitive?.content ?: "Twelve Data error"
            throw RuntimeException(msg)
        }

        val values = root["values"]?.jsonArray ?: throw RuntimeException("No values in response")
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        return values.mapNotNull { el ->
            val o = el.jsonObject
            val close = o["close"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
            Candle().apply {
                time = fmt.parse(o["datetime"]!!.jsonPrimitive.content) ?: Date()
                open = o["open"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: close
                high = o["high"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: close
                low = o["low"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: close
                this.close = close
                volume = o["volume"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
            }
        }
    }

    override fun currentPrice(): Double {
        val candles = fetchCandles(Timeframe.M15, 1)
        return candles.lastOrNull()?.close ?: throw RuntimeException("No price")
    }
}

/**
 * Yahoo Finance chart endpoint — free fallback that needs no key.
 * Uses GC=F (COMEX gold futures) which tracks XAU/USD closely.
 */
class YahooGoldSource : MarketDataSource {

    private val json = Json { ignoreUnknownKeys = true }

    override fun fetchCandles(timeframe: Timeframe, outputSize: Int): List<Candle> {
        val (interval, range) = when (timeframe) {
            Timeframe.M5 -> "5m" to "5d"
            Timeframe.M15 -> "15m" to "1mo"
            Timeframe.H1 -> "1h" to "3mo"
            Timeframe.H4 -> "1h" to "6mo"
        }
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/GC%3DF" +
            "?interval=$interval&range=$range&includePrePost=false"

        val body = HttpClient.get(url, mapOf("User-Agent" to "Mozilla/5.0 (SignalDroid)"))
        val root = json.parseToJsonElement(body).jsonObject
        val chart = root["chart"]?.jsonObject ?: throw RuntimeException("Bad chart payload")
        val error = chart["error"]
        if (error != null && error.toString() != "null") throw RuntimeException("Yahoo error: $error")

        val result = chart["result"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: throw RuntimeException("Empty result")
        val timestamps = result["timestamp"]?.jsonArray ?: throw RuntimeException("No timestamps")
        val quote = result["indicators"]!!.jsonObject["quote"]!!.jsonArray.first().jsonObject

        val opens = quote["open"]?.jsonArray
        val highs = quote["high"]?.jsonArray
        val lows = quote["low"]?.jsonArray
        val closes = quote["close"]?.jsonArray
        val volumes = quote["volume"]?.jsonArray

        val out = mutableListOf<Candle>()
        for (i in timestamps.indices) {
            val close = closes?.getOrNull(i)?.jsonPrimitive?.content?.toDoubleOrNull() ?: continue
            if (close == 0.0) continue
            val c = Candle()
            c.time = Date(timestamps[i].jsonPrimitive.content.toLong() * 1000)
            c.open = opens?.getOrNull(i)?.jsonPrimitive?.content?.toDoubleOrNull() ?: close
            c.high = highs?.getOrNull(i)?.jsonPrimitive?.content?.toDoubleOrNull() ?: close
            c.low = lows?.getOrNull(i)?.jsonPrimitive?.content?.toDoubleOrNull() ?: close
            c.close = close
            c.volume = volumes?.getOrNull(i)?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
            out.add(c)
        }
        if (out.isEmpty()) throw RuntimeException("No candles parsed")
        return out.takeLast(outputSize)
    }

    override fun currentPrice(): Double {
        val candles = fetchCandles(Timeframe.M5, 5)
        return candles.lastOrNull()?.close ?: throw RuntimeException("No price")
    }
}

/** Resolves the best available source for the given settings. */
class MarketDataRepository(
    private val twelveDataKey: String
) {
    private val primary: MarketDataSource? = if (twelveDataKey.isNotBlank()) TwelveDataSource(twelveDataKey) else null
    private val fallback: MarketDataSource = YahooGoldSource()

    fun fetchCandles(timeframe: Timeframe, outputSize: Int = 300): List<Candle> {
        if (primary != null) {
            try {
                return primary.fetchCandles(timeframe, outputSize)
            } catch (e: Exception) {
                // fall through to Yahoo
            }
        }
        return fallback.fetchCandles(timeframe, outputSize)
    }

    fun currentPrice(): Double {
        if (primary != null) {
            try { return primary.currentPrice() } catch (e: Exception) { /* fallback */ }
        }
        return fallback.currentPrice()
    }
}
