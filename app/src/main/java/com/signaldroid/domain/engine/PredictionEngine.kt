package com.signaldroid.domain.engine

import com.signaldroid.domain.indicators.Indicators
import com.signaldroid.domain.model.Candle
import com.signaldroid.domain.model.Direction
import com.signaldroid.domain.model.IndicatorState
import com.signaldroid.domain.model.PredictionResult
import kotlin.math.abs

/**
 * Rule-based confluence engine: each indicator votes -1/0/+1, votes are
 * weighted and normalised into a confidence score, then direction and
 * ATR-based SL/TP levels are produced.
 */
object PredictionEngine {

    private data class Vote(val state: IndicatorState, val weight: Double)

    fun analyze(symbol: String, candles: List<Candle>): PredictionResult? {
        if (candles.size < 60) return null
        val n = candles.size
        val closes = DoubleArray(n) { candles[it].close }
        val highs = DoubleArray(n) { candles[it].high }
        val lows = DoubleArray(n) { candles[it].low }
        val last = closes[n - 1]

        val ema20 = Indicators.ema(closes, 20)
        val ema50 = Indicators.ema(closes, 50)
        val rsi = Indicators.rsi(closes, 14)
        val macd = Indicators.macd(closes)
        val macdLine = macd[0]
        val macdSignal = macd[1]
        val stochK = Indicators.stochasticK(highs, lows, closes, 14)
        val stochD = Indicators.stochasticD(highs, lows, closes, 14)
        val atr = Indicators.atr(highs, lows, closes, 14)
        val sma20 = Indicators.sma(closes, 20)
        val sma50 = Indicators.sma(closes, 50)

        val votes = mutableListOf<Vote>()
        val d = 2

        // Trend — EMA stack
        val emaVote = when {
            ema20.isNaN() || ema50.isNaN() -> 0
            ema20 > ema50 && last > ema20 -> 1
            ema20 < ema50 && last < ema20 -> -1
            else -> 0
        }
        votes.add(Vote(IndicatorState("EMA 20/50", ema20, emaVote,
            String.format("EMA20 %.2f vs EMA50 %.2f", ema20, ema50)), 1.4))

        // Momentum — RSI
        val rsiVote = when {
            rsi.isNaN() -> 0
            rsi >= 70.0 -> -1 // overbought
            rsi <= 30.0 -> 1  // oversold
            rsi > 50.0 -> 1
            rsi < 50.0 -> -1
            else -> 0
        }
        votes.add(Vote(IndicatorState("RSI(14)", rsi, rsiVote,
            String.format("RSI %.1f", rsi)), 1.0))

        // Momentum — MACD histogram
        val hist = macdLine - macdSignal
        val macdVote = when {
            macdLine.isNaN() || macdSignal.isNaN() -> 0
            hist > 0 -> 1
            hist < 0 -> -1
            else -> 0
        }
        votes.add(Vote(IndicatorState("MACD", macdLine, macdVote,
            String.format("MACD %.2f | Sig %.2f", macdLine, macdSignal)), 1.2))

        // Stochastic crossover zones
        val stochVote = when {
            stochK.isNaN() || stochD.isNaN() -> 0
            stochK < 20 && stochK > stochD -> 1
            stochK > 80 && stochK < stochD -> -1
            stochK > stochD -> 1
            stochK < stochD -> -1
            else -> 0
        }
        votes.add(Vote(IndicatorState("Stoch %K/%D", stochK, stochVote,
            String.format("K %.1f | D %.1f", stochK, stochD)), 0.8))

        // Momentum — SMA slope proxy
        val trendVote = when {
            sma20.isNaN() || sma50.isNaN() -> 0
            sma20 > sma50 -> 1
            sma20 < sma50 -> -1
            else -> 0
        }
        votes.add(Vote(IndicatorState("SMA 20/50", sma20, trendVote,
            String.format("SMA20 %.2f vs SMA50 %.2f", sma20, sma50)), 1.0))

        var weightedScore = 0.0
        var totalWeight = 0.0
        for (v in votes) {
            weightedScore += v.state.signal * v.weight
            totalWeight += v.weight
        }
        val normalized = if (totalWeight == 0.0) 0.0 else weightedScore / totalWeight
        val direction = when {
            normalized >= 0.2 -> Direction.BUY
            normalized <= -0.2 -> Direction.SELL
            else -> Direction.NEUTRAL
        }
        val confidence = ((abs(normalized)) * 100).toInt().coerceIn(0, 100)

        // ATR-based risk levels (1.5x SL, 3x TP -> RR 1:2)
        val atrSafe = if (atr.isNaN() || atr <= 0.0) last * 0.002 else atr
        val sl: Double
        val tp: Double
        when (direction) {
            Direction.BUY -> {
                sl = last - atrSafe * 1.5
                tp = last + atrSafe * 3.0
            }
            Direction.SELL -> {
                sl = last + atrSafe * 1.5
                tp = last - atrSafe * 3.0
            }
            Direction.NEUTRAL -> {
                sl = last - atrSafe * 1.5
                tp = last + atrSafe * 3.0
            }
        }
        val projected = when (direction) {
            Direction.BUY -> last + atrSafe * 2.0
            Direction.SELL -> last - atrSafe * 2.0
            Direction.NEUTRAL -> last
        }

        return PredictionResult(
            symbol = symbol,
            time = candles[n - 1].time.time,
            lastPrice = last,
            direction = direction,
            confidence = confidence,
            projected = round(projected, d),
            sl = round(sl, d),
            tp = round(tp, d),
            indicators = votes.map { it.state }
        )
    }

    private fun round(value: Double, decimals: Int): Double {
        val factor = Math.pow(10.0, decimals.toDouble())
        return Math.round(value * factor) / factor
    }
}
