package com.signaldroid.data.delivery

import com.signaldroid.data.settings.AppSettings
import com.signaldroid.domain.model.TradeSignal
import com.signaldroid.domain.risk.RiskCalculator

/**
 * Fans a signal out to the configured destinations and records the outcome.
 * - WhatsApp via CallMeBot when autoWhatsApp is enabled and configured.
 * - MT5 bridge when autoExecute is enabled and configured.
 * Returns a human-readable status string.
 */
class SignalDispatcher(
    private val settings: AppSettings,
    private val whatsapp: WhatsAppSender,
    private val bridge: Mt5BridgeClient
) {

    data class Outcome(val status: String, val wa: Boolean, val mt5: Boolean)

    fun dispatch(signal: TradeSignal, balance: Double, riskPct: Double): Outcome {
        var wa = false
        var mt5 = false
        val parts = mutableListOf<String>()

        if (settings.autoWhatsApp && whatsapp.isConfigured()) {
            whatsapp.send(signal).onSuccess {
                wa = true
                parts.add("WA: terkirim")
            }.onFailure { e ->
                parts.add("WA: gagal (${e.message})")
            }
        } else if (settings.autoWhatsApp) {
            parts.add("WA: tidak dikonfigurasi")
        }

        if (settings.autoExecute && bridge.isConfigured()) {
            bridge.execute(signal).onSuccess {
                mt5 = true
                parts.add("MT5: terkirim")
            }.onFailure { e ->
                parts.add("MT5: gagal (${e.message})")
            }
        } else if (settings.autoExecute) {
            parts.add("MT5: tidak dikonfigurasi")
        }

        val status = when {
            parts.isEmpty() -> "Sinyal disimpan (delivery nonaktif)"
            else -> parts.joinToString(" | ")
        }
        return Outcome(status, wa, mt5)
    }

    /** Compute lot from account balance & risk before building the signal. */
    fun lotFor(signal: TradeSignal, balance: Double, riskPct: Double): Double =
        RiskCalculator.lotSize(balance, riskPct, signal.entry, signal.sl)
}
