package com.signaldroid.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.signaldroid.data.settings.SettingsRepository
import com.signaldroid.data.signal.SignalStore

class ScanWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val settingsRepo = SettingsRepository(context.applicationContext)
            val settings = settingsRepo.snapshot()
            val store = SignalStore(context.applicationContext)
            val scanner = SignalScanner()
            val result = scanner.scan(settings, store)
            settingsRepo.markScanned(System.currentTimeMillis())

            if (result.ok) Result.success()
            else Result.retry() // transient data/network failure → retry
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
