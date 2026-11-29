package com.signaldroid.domain.model

import java.util.Date

enum class Timeframe(val minutes: Int, val label: String) {
    M5(5, "M5"), M15(15, "M15"), H1(60, "H1"), H4(240, "H4")
}

enum class Direction { BUY, SELL, NEUTRAL }

/**
 * A single computed technical indicator for the current candle, plus the
 * signal component it contributes to (positive = bullish, negative = bearish).
 */
data class IndicatorState(
    val name: String,
    val value: Double,
    val signal: Int, // -1 bearish, 0 neutral, +1 bullish
    val detail: String
)

data class Candle {
    var open = 0.0
    var high = 0.0
    var low = 0.0
    var close = 0.0
    var time: Date = Date()
    var volume = 0.0
}

data class PredictionResult(
    val symbol: String,
    val time: Long,
    val lastPrice: Double,
    val direction: Direction,
    val confidence: Int, // 0..100
    val projected: Double,
    val sl: Double,
    val tp: Double,
    val indicators: List<IndicatorState>
)

data class TradeSignal(
    val id: Long,
    val symbol: String,
    val direction: Direction,
    val entry: Double,
    val sl: Double,
    val tp: Double,
    val confidence: Int,
    val riskPct: Double,
    val lot: Double,
    val createdAt: Long,
    val source: String,
    val notes: String,
    var deliveryStatus: String = "PENDING"
)
