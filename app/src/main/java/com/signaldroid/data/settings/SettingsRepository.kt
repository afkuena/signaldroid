package com.signaldroid.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "signaldroid_settings")

data class AppSettings(
    val twelveDataKey: String = "",
    val phoneNumber: String = "",
    val callMeBotKey: String = "",
    val mt5BridgeUrl: String = "",
    val mt5BridgeToken: String = "",
    val balance: Double = 1000.0,
    val riskPct: Double = 1.0,
    val minConfidence: Int = 60,
    val timeframe: String = "M15",
    val autoWhatsApp: Boolean = true,
    val autoExecute: Boolean = false,
    val backgroundScan: Boolean = false,
    val scanIntervalMinutes: Int = 15,
    val lastScanAt: Long = 0L
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val twelveDataKey = stringPreferencesKey("twelvedata_key")
        val phone = stringPreferencesKey("wa_phone")
        val callMeBotKey = stringPreferencesKey("callmebot_key")
        val bridgeUrl = stringPreferencesKey("mt5_bridge_url")
        val bridgeToken = stringPreferencesKey("mt5_bridge_token")
        val balance = doublePreferencesKey("balance")
        val riskPct = doublePreferencesKey("risk_pct")
        val minConfidence = intPreferencesKey("min_confidence")
        val timeframe = stringPreferencesKey("timeframe")
        val autoWhatsApp = booleanPreferencesKey("auto_whatsapp")
        val autoExecute = booleanPreferencesKey("auto_execute")
        val backgroundScan = booleanPreferencesKey("background_scan")
        val scanInterval = intPreferencesKey("scan_interval_min")
        val lastScanAt = longPreferencesKey("last_scan_at")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            twelveDataKey = p[Keys.twelveDataKey] ?: "",
            phoneNumber = p[Keys.phone] ?: "",
            callMeBotKey = p[Keys.callMeBotKey] ?: "",
            mt5BridgeUrl = p[Keys.bridgeUrl] ?: "",
            mt5BridgeToken = p[Keys.bridgeToken] ?: "",
            balance = p[Keys.balance] ?: 1000.0,
            riskPct = p[Keys.riskPct] ?: 1.0,
            minConfidence = p[Keys.minConfidence] ?: 60,
            timeframe = p[Keys.timeframe] ?: "M15",
            autoWhatsApp = p[Keys.autoWhatsApp] ?: true,
            autoExecute = p[Keys.autoExecute] ?: false,
            backgroundScan = p[Keys.backgroundScan] ?: false,
            scanIntervalMinutes = p[Keys.scanInterval] ?: 15,
            lastScanAt = p[Keys.lastScanAt] ?: 0L
        )
    }

    suspend fun update(block: (AppSettings) -> AppSettings) {
        val current = snapshot()
        val updated = block(current)
        context.dataStore.edit { p ->
            p[Keys.twelveDataKey] = updated.twelveDataKey
            p[Keys.phone] = updated.phoneNumber
            p[Keys.callMeBotKey] = updated.callMeBotKey
            p[Keys.bridgeUrl] = updated.mt5BridgeUrl
            p[Keys.bridgeToken] = updated.mt5BridgeToken
            p[Keys.balance] = updated.balance
            p[Keys.riskPct] = updated.riskPct
            p[Keys.minConfidence] = updated.minConfidence
            p[Keys.timeframe] = updated.timeframe
            p[Keys.autoWhatsApp] = updated.autoWhatsApp
            p[Keys.autoExecute] = updated.autoExecute
            p[Keys.backgroundScan] = updated.backgroundScan
            p[Keys.scanInterval] = updated.scanIntervalMinutes
            p[Keys.lastScanAt] = updated.lastScanAt
        }
    }

    suspend fun snapshot(): AppSettings = settings.first()

    suspend fun markScanned(time: Long) {
        update { it.copy(lastScanAt = time) }
    }
}
