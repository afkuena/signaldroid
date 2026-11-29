package com.signaldroid.data.signal

import android.content.Context
import com.signaldroid.domain.model.Direction
import com.signaldroid.domain.model.TradeSignal
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicLong

@Serializable
private data class SignalDto(
    val id: Long,
    val symbol: String,
    val direction: String,
    val entry: Double,
    val sl: Double,
    val tp: Double,
    val confidence: Int,
    val riskPct: Double,
    val lot: Double,
    val createdAt: Long,
    val source: String,
    val notes: String,
    val deliveryStatus: String
)

/** Simple JSON-file persistence for signal history (capped at 200 entries). */
class SignalStore(context: Context) {

    private val file = File(context.filesDir, "signals.json")
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val mutex = Mutex()
    private val idGen = AtomicLong(System.currentTimeMillis())

    suspend fun loadAll(): List<TradeSignal> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!file.exists()) return@withLock emptyList()
            runCatching {
                json.decodeFromString<List<SignalDto>>(file.readText()).map { it.toModel() }
            }.getOrDefault(emptyList())
        }
    }

    suspend fun add(signal: TradeSignal): TradeSignal = withContext(Dispatchers.IO) {
        mutex.withLock {
            val withId = signal.copy(id = idGen.incrementAndGet())
            val existing = runCatching {
                if (file.exists()) json.decodeFromString<List<SignalDto>>(file.readText()) else emptyList()
            }.getOrDefault(emptyList())
            val updated = (listOf(withId.toDto()) + existing).take(200)
            file.writeText(json.encodeToString(updated))
            withId
        }
    }

    suspend fun updateStatus(id: Long, status: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!file.exists()) return@withLock
            val existing = runCatching {
                json.decodeFromString<List<SignalDto>>(file.readText())
            }.getOrDefault(emptyList())
            val updated = existing.map { if (it.id == id) it.copy(deliveryStatus = status) else it }
            file.writeText(json.encodeToString(updated))
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        mutex.withLock { if (file.exists()) file.delete() }
    }

    private fun TradeSignal.toDto() = SignalDto(
        id, symbol, direction.name, entry, sl, tp, confidence, riskPct, lot,
        createdAt, source, notes, deliveryStatus
    )

    private fun SignalDto.toModel() = TradeSignal(
        id = id,
        symbol = symbol,
        direction = runCatching { Direction.valueOf(direction) }.getOrDefault(Direction.NEUTRAL),
        entry = entry,
        sl = sl,
        tp = tp,
        confidence = confidence,
        riskPct = riskPct,
        lot = lot,
        createdAt = createdAt,
        source = source,
        notes = notes,
        deliveryStatus = deliveryStatus
    )
}
