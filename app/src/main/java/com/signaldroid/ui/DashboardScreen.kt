package com.signaldroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signaldroid.domain.model.Direction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsState()
    val scroll = rememberScrollState()
    val s = state.settings
    val last = state.signals.firstOrNull()

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("SignalDroid • XAUUSD", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Prediksi otomatis berbasis indikator teknikal.",
            style = MaterialTheme.typography.bodyMedium,
            color = NeutralGray
        )

        // Direction hero card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val dir = state.lastDirection ?: last?.direction
                val conf = if (state.lastConfidence > 0) state.lastConfidence else last?.confidence ?: 0
                Text(
                    text = when (dir) {
                        Direction.BUY -> "BUY"
                        Direction.SELL -> "SELL"
                        Direction.NEUTRAL -> "NEUTRAL"
                        null -> "—"
                    },
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = dir?.let { directionColor(it) } ?: NeutralGray
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (conf > 0) "Confidence $conf%" else "Belum ada sinyal",
                    style = MaterialTheme.typography.titleMedium,
                    color = NeutralGray
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { vm.runScanNow() },
                    enabled = !state.scanning,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    if (state.scanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.height(0.dp))
                    } else {
                        Text("Analisis Sekarang", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (state.lastMessage.isNotBlank()) {
            Text(
                state.lastMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.error != null) SellRed else NeutralGray,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Last signal details
        if (last != null) {
            SectionCard("Sinyal Terakhir") {
                LabeledValue("Arah", last.direction.name, directionColor(last.direction))
                LabeledValue("Entry", fmt(last.entry))
                LabeledValue("Stop Loss", fmt(last.sl), SellRed)
                LabeledValue("Take Profit", fmt(last.tp), BuyGreen)
                LabeledValue("Lot", last.lot.toString())
                LabeledValue("Timeframe", last.source)
                LabeledValue("Waktu", timeFmt(last.createdAt))
                LabeledValue("Status", last.deliveryStatus)
            }
        }

        SectionCard("Konfigurasi Aktif") {
            LabeledValue("Balance", "$ %.2f".format(s.balance))
            LabeledValue("Risk / Trade", "${s.riskPct}%")
            LabeledValue("Threshold Conf", "${s.minConfidence}%")
            LabeledValue("Timeframe", s.timeframe)
            LabeledValue("WhatsApp", if (s.autoWhatsApp) "Aktif" else "Nonaktif",
                if (s.autoWhatsApp) BuyGreen else NeutralGray)
            LabeledValue("Auto MT5", if (s.autoExecute) "Aktif" else "Nonaktif",
                if (s.autoExecute) BuyGreen else NeutralGray)
        }

        Text(
            "⚠️ Peringatan: sinyal ini dihasilkan algoritma teknikal, bukan nasihat investasi. " +
                "Selalu uji di akun demo dan gunakan manajemen risiko.",
            style = MaterialTheme.typography.bodySmall,
            color = NeutralGray
        )
        Spacer(Modifier.height(24.dp))
    }
}

private fun fmt(v: Double) = "%.2f".format(v)

fun timeFmt(epochMillis: Long): String {
    val f = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID"))
    return f.format(Date(epochMillis))
}
