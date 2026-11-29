package com.signaldroid.work

import com.signaldroid.data.delivery.Mt5BridgeClient
import com.signaldroid.data.delivery.SignalDispatcher
import com.signaldroid.data.delivery.WhatsAppSender
import com.signaldroid.data.market.MarketDataRepository
import com.signaldroid.data.settings.AppSettings
import com.signaldroid.data.signal.SignalStore
import com.signaldroid.domain.engine.PredictionEngine
import com.signaldroid.domain.model.Direction
import com.signaldroid.domain.model.TradeSignal
import com.signaldroid.domain.model.Timeframe

/**
 * One scan cycle: fetch candles → predict → if confidence/direction clears the
 * bar, persist a signal and dispatch it to the configured destinations.
 */
class SignalScanner {

    data class Result(
        val ok: Boolean,
        val message: String,
        val signalId: Long?,
        val direction: Direction?,
        val confidence: Int
    )

    suspend fun scan(settings: AppSettings, store: SignalStore): Result {
        val tf = settings.timeframe.let {
            runCatching { Timeframe.valueOf(it) }.getOrDefault(Timeframe.M15)
        }

        val market = MarketDataRepository(settings.twelveDataKey)
        val candles = try {
            market.fetchCandles(tf, 300)
        } catch (e: Exception) {
            return Result(false, "Gagal ambil data: ${e.message}", null, null, 0)
        }
        if (candles.size < 60) {
            return Result(false, "Data kurang (${candles.size} candle). Butuh ≥ 60.", null, null, 0)
        }

        val prediction = PredictionEngine.analyze("XAUUSD", candles)
            ?: return Result(false, "Analisis gagal.", null, null, 0)

        if (prediction.direction == Direction.NEUTRAL) {
            return Result(true, "Netral — tidak ada setup (${prediction.confidence}%).", null, null, prediction.confidence)
        }
        if (prediction.confidence < settings.minConfidence) {
            return Result(
                true,
                "Conf ${prediction.confidence}% di bawah threshold ${settings.minConfidence}% — diabaikan.",
                null, prediction.direction, prediction.confidence
            )
        }

        val lot = com.signaldroid.domain.risk.RiskCalculator.lotSize(
            settings.balance, settings.riskPct, prediction.lastPrice, prediction.sl
        )

        val signal = TradeSignal(
            id = 0, // assigned by store
            symbol = "XAUUSD",
            direction = prediction.direction,
            entry = prediction.lastPrice,
            sl = prediction.sl,
            tp = prediction.tp,
            confidence = prediction.confidence,
            riskPct = settings.riskPct,
            lot = lot,
            createdAt = System.currentTimeMillis(),
            source = tf.label,
            notes = prediction.indicators.joinToString(", ") { "${it.name}:${it.signal}" }
        )

        val stored = store.add(signal)

        val wa = WhatsAppSender(settings.phoneNumber, settings.callMeBotKey)
        val bridge = Mt5BridgeClient(settings.mt5BridgeUrl, settings.mt5BridgeToken)
        val dispatcher = SignalDispatcher(settings, wa, bridge)
        val outcome = dispatcher.dispatch(stored, settings.balance, settings.riskPct)
        store.updateStatus(stored.id, outcome.status)

        return Result(true, outcome.status, stored.id, prediction.direction, prediction.confidence)
    }
}
