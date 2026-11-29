package com.signaldroid.domain.indicators

/**
 * Lightweight technical-indicator math over an array of closes.
 * Indices use array order; the most recent close is the LAST element.
 * All functions return NaN when there is not enough data.
 */
object Indicators {

    fun sma(values: DoubleArray, period: Int): Double {
        if (values.size < period) return Double.NaN
        var sum = 0.0
        for (i in values.size - period until values.size) sum += values[i]
        return sum / period
    }

    fun ema(values: DoubleArray, period: Int): Double {
        if (values.size < period) return Double.NaN
        val k = 2.0 / (period + 1)
        var e = 0.0
        var started = false
        var seed = 0.0
        var n = 0
        for (v in values) {
            n++
            if (n <= period) {
                seed += v
                if (n == period) {
                    e = seed / period
                    started = true
                }
            } else {
                e = v * k + e * (1 - k)
            }
        }
        return if (started) e else Double.NaN
    }

    private fun emaSeries(values: DoubleArray, period: Int): DoubleArray {
        val out = DoubleArray(values.size) { Double.NaN }
        if (values.size < period) return out
        val k = 2.0 / (period + 1)
        var seed = 0.0
        for (i in 0 until period) seed += values[i]
        var e = seed / period
        out[period - 1] = e
        for (i in period until values.size) {
            e = values[i] * k + e * (1 - k)
            out[i] = e
        }
        return out
    }

    /** Returns [macdLine, signalLine] for the most recent candle. */
    fun macd(values: DoubleArray): DoubleArray {
        val fast = emaSeries(values, 12)
        val slow = emaSeries(values, 26)
        val macdLine = DoubleArray(values.size) { i ->
            if (!fast[i].isNaN() && !slow[i].isNaN()) fast[i] - slow[i] else Double.NaN
        }
        // EMA of the MACD line must run over its valid (non-NaN) tail only,
        // otherwise the NaN warm-up region poisons the whole signal line.
        val startIdx = macdLine.indexOfFirst { !it.isNaN() }
        if (startIdx < 0) return doubleArrayOf(Double.NaN, Double.NaN)
        val valid = macdLine.copyOfRange(startIdx, macdLine.size)
        val signalLine = emaSeries(valid, 9)
        return doubleArrayOf(macdLine.last(), signalLine.last())
    }

    private fun rmaSeries(values: DoubleArray, period: Int): DoubleArray {
        val out = DoubleArray(values.size) { Double.NaN }
        if (values.size < period) return out
        var tr = 0.0
        for (i in 0 until period) tr += values[i]
        var rma = tr / period
        out[period - 1] = rma
        for (i in period until values.size) {
            rma = ((period - 1) * rma + values[i]) / period
            out[i] = rma
        }
        return out
    }

    fun atr(highs: DoubleArray, lows: DoubleArray, closes: DoubleArray, period: Int = 14): Double {
        val n = closes.size
        if (n <= period) return Double.NaN
        val tr = DoubleArray(n)
        tr[0] = 0.0
        for (i in 1 until n) {
            val range = Math.max(highs[i] - lows[i], Math.max(Math.abs(highs[i] - closes[i - 1]), Math.abs(lows[i] - closes[i - 1])))
            tr[i] = range
        }
        val rma = rmaSeries(tr, period)
        return rma[n - 1]
    }

    fun rsi(values: DoubleArray, period: Int = 14): Double {
        val n = values.size
        if (n <= period) return Double.NaN
        var gain = 0.0
        var loss = 0.0
        for (i in 1..period) {
            val ch = values[i] - values[i - 1]
            if (ch >= 0) gain += ch else loss -= ch
        }
        var avgGain = gain / period
        var avgLoss = loss / period
        for (i in (period + 1) until n) {
            val ch = values[i] - values[i - 1]
            val g = if (ch > 0) ch else 0.0
            val l = if (ch < 0) -ch else 0.0
            avgGain = (avgGain * (period - 1) + g) / period
            avgLoss = (avgLoss * (period - 1) + l) / period
        }
        val rs = if (avgLoss == 0.0) Double.MAX_VALUE else avgGain / avgLoss
        return 100.0 - 100.0 / (1.0 + rs)
    }

    private fun stochSeries(highs: DoubleArray, lows: DoubleArray, closes: DoubleArray, period: Int): DoubleArray {
        val n = closes.size
        val out = DoubleArray(n) { Double.NaN }
        for (i in period - 1 until n) {
            var hh = -Double.MAX_VALUE
            var ll = Double.MAX_VALUE
            for (j in i - period + 1..i) {
                if (highs[j] > hh) hh = highs[j]
                if (lows[j] < ll) ll = lows[j]
            }
            out[i] = if (hh == ll) 50.0 else (closes[i] - ll) / (hh - ll) * 100.0
        }
        return out
    }

    fun stochasticK(highs: DoubleArray, lows: DoubleArray, closes: DoubleArray, period: Int = 14): Double {
        val n = closes.size
        if (n < period) return Double.NaN
        val s = stochSeries(highs, lows, closes, period)
        return s[n - 1]
    }

    fun stochasticD(highs: DoubleArray, lows: DoubleArray, closes: DoubleArray, period: Int = 14): Double {
        val n = closes.size
        if (n < period + 2) return Double.NaN
        val s = stochSeries(highs, lows, closes, period)
        var sum = 0.0
        for (i in n - 3 until n) sum += s[i]
        return sum / 3.0
    }
}
