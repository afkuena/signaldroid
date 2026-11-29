package com.signaldroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signaldroid.data.settings.AppSettings

@Composable
fun SettingsScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsState()
    val s = state.settings
    val scroll = rememberScrollState()

    // Local edit buffers seeded from persisted settings
    var td by remember(s.twelveDataKey) { mutableStateOf(s.twelveDataKey) }
    var phone by remember(s.phoneNumber) { mutableStateOf(s.phoneNumber) }
    var cmb by remember(s.callMeBotKey) { mutableStateOf(s.callMeBotKey) }
    var bridge by remember(s.mt5BridgeUrl) { mutableStateOf(s.mt5BridgeUrl) }
    var token by remember(s.mt5BridgeToken) { mutableStateOf(s.mt5BridgeToken) }
    var balance by remember(s.balance) { mutableStateOf(s.balance.toString()) }
    var risk by remember(s.riskPct) { mutableStateOf(s.riskPct.toString()) }
    var minConf by remember(s.minConfidence) { mutableStateOf(s.minConfidence.toString()) }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Pengaturan", style = MaterialTheme.typography.headlineSmall)

        SectionCard("Sumber Data") {
            SettingsField("Twelve Data API Key", td, { td = it },
                hint = "Kosongkan untuk memakai Yahoo Finance (gratis)")
            OutlinedButton(
                onClick = { vm.saveSettings { it.copy(twelveDataKey = td.trim()) } },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Simpan API Key") }
        }

        SectionCard("WhatsApp (CallMeBot)") {
            SettingsField("Nomor WhatsApp", phone, { phone = it }, keyboard = KeyboardType.Phone,
                hint = "+6281234567890")
            SettingsField("CallMeBot API Key", cmb, { cmb = it }, password = true,
                hint = "Key dari aktivasi bot CallMeBot")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Kirim otomatis", Modifier.weight(1f))
                Switch(checked = s.autoWhatsApp, onCheckedChange = { v ->
                    vm.saveSettings { it.copy(autoWhatsApp = v) }
                })
            }
            OutlinedButton(
                onClick = { vm.saveSettings { it.copy(phoneNumber = phone.trim(), callMeBotKey = cmb.trim()) } },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Simpan WhatsApp") }
        }

        SectionCard("MetaTrader 5 Bridge") {
            SettingsField("URL Bridge", bridge, { bridge = it },
                hint = "http://192.168.1.10:8787")
            SettingsField("Token (opsional)", token, { token = it }, password = true,
                hint = "Sama dengan token di bridge server")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Auto-eksekusi", Modifier.weight(1f))
                Switch(checked = s.autoExecute, onCheckedChange = { v ->
                    vm.saveSettings { it.copy(autoExecute = v) }
                })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { vm.saveSettings { it.copy(mt5BridgeUrl = bridge.trim(), mt5BridgeToken = token.trim()) } },
                    modifier = Modifier.weight(1f)
                ) { Text("Simpan") }
                OutlinedButton(onClick = { vm.testBridge() }, modifier = Modifier.weight(1f)) {
                    Text("Tes Koneksi")
                }
            }
            if (state.bridgeStatus.isNotBlank()) {
                Text(state.bridgeStatus, style = MaterialTheme.typography.bodySmall,
                    color = if (state.bridgeStatus.startsWith("Gagal")) SellRed else BuyGreen)
            }
        }

        SectionCard("Manajemen Risiko") {
            SettingsField("Balance Akun ($)", balance, { balance = it }, keyboard = KeyboardType.Decimal)
            SettingsField("Risk per Trade (%)", risk, { risk = it }, keyboard = KeyboardType.Decimal)
            SettingsField("Threshold Confidence (%)", minConf, { minConf = it }, keyboard = KeyboardType.Number)
            OutlinedButton(
                onClick = {
                    vm.saveSettings {
                        it.copy(
                            balance = balance.toDoubleOrNull() ?: it.balance,
                            riskPct = (risk.toDoubleOrNull() ?: it.riskPct).coerceIn(0.1, 10.0),
                            minConfidence = (minConf.toIntOrNull() ?: it.minConfidence).coerceIn(30, 95)
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Simpan Risiko") }
        }

        SectionCard("Timeframe") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("M5", "M15", "H1", "H4").forEach { tf ->
                    FilterChip(
                        selected = s.timeframe == tf,
                        onClick = { vm.saveSettings { it.copy(timeframe = tf) } },
                        label = { Text(tf) }
                    )
                }
            }
        }

        SectionCard("Scan Otomatis (Latar Belakang)") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Aktifkan scan berkala", Modifier.weight(1f))
                Switch(checked = s.backgroundScan, onCheckedChange = { v ->
                    vm.saveSettings { it.copy(backgroundScan = v) }
                    vm.toggleBackgroundScan(v, s.scanIntervalMinutes)
                })
            }
            Text(
                "Pemindaian berjalan di latar belakang via WorkManager. Minimum 15 menit.",
                style = MaterialTheme.typography.bodySmall,
                color = NeutralGray
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 60).forEach { mins ->
                    FilterChip(
                        selected = s.scanIntervalMinutes == mins,
                        onClick = {
                            vm.saveSettings { it.copy(scanIntervalMinutes = mins) }
                            if (s.backgroundScan) vm.toggleBackgroundScan(true, mins)
                        },
                        label = { Text("${mins}m") }
                    )
                }
            }
            if (!s.backgroundScan) {
                Text("Scan latar belakang nonaktif.", style = MaterialTheme.typography.bodySmall,
                    color = NeutralGray, fontSize = 11.sp)
            }
        }

        SectionCard("Info") {
            Text("SignalDroid 1.0", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Data: Twelve Data / Yahoo Finance. WhatsApp: CallMeBot. Eksekusi: MT5 HTTP Bridge.",
                style = MaterialTheme.typography.bodySmall,
                color = NeutralGray
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    hint: String = "",
    keyboard: KeyboardType = KeyboardType.Text,
    password: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { if (hint.isNotBlank()) Text(hint, color = NeutralGray) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    )
}
