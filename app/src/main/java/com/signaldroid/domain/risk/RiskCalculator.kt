package com.signaldroid.domain.risk

import kotlin.math.abs
import kotlin.math.max

/**
 * Position sizing for XAUUSD.
 * Contract: 1 standard lot = 100 oz. Price move of $1 per oz = $100 per lot.
 */
object RiskCalculator {

    private const val OUNCES_PER_LOT = 100.0
    private const val MIN_LOT = 0.01

    fun lotSize(balance: Double, riskPct: Double, entry: Double, sl: Double): Double {
        if (balance <= 0 || riskPct <= 0) return MIN_LOT
        val riskAmount = balance * riskPct / 100.0
        val stopDistance = abs(entry - sl)
        if (stopDistance <= 0.0) return MIN_LOT
        val lossPerLot = stopDistance * OUNCES_PER_LOT
        val lots = riskAmount / lossPerLot
        return roundToStep(max(lots, MIN_LOT))
    }

    fun potentialProfit(balance: Double, riskPct: Double): Double = balance * riskPct / 100.0

    /** Rounds down to 0.01 step to avoid over-risking. */
    private fun roundToStep(lots: Double): Double {
        val stepped = Math.floor(lots * 100.0) / 100.0
        return max(stepped, MIN_LOT)
    }
}
