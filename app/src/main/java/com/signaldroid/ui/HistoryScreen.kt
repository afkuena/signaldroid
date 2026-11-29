package com.signaldroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.signaldroid.domain.model.TradeSignal

@Composable
fun HistoryScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsState()

    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Riwayat Sinyal", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (state.signals.isNotEmpty()) {
                TextButton(onClick = { vm.clearSignals() }) { Text("Hapus") }
            }
        }

        if (state.signals.isEmpty()) {
            Text(
                "Belum ada sinyal. Jalankan analisis di tab Prediksi.",
                style = MaterialTheme.typography.bodyMedium,
                color = NeutralGray,
                modifier = Modifier.padding(top = 24.dp)
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 12.dp)) {
                items(state.signals) { sig -> SignalCard(sig) }
            }
        }
    }
}

@Composable
private fun SignalCard(sig: TradeSignal) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    sig.direction.name,
                    fontWeight = FontWeight.Bold,
                    color = directionColor(sig.direction),
                    style = MaterialTheme.typography.titleMedium
                )
                Text("${sig.confidence}% • ${sig.source}", color = NeutralGray, style = MaterialTheme.typography.bodySmall)
            }
            Text(
                "Entry ${"%.2f".format(sig.entry)}  •  SL ${"%.2f".format(sig.sl)}  •  TP ${"%.2f".format(sig.tp)}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                "Lot ${sig.lot}  •  Risk ${sig.riskPct}%  •  ${timeFmt(sig.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = NeutralGray,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                sig.deliveryStatus,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
