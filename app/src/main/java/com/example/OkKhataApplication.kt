package com.example

import android.app.Application
import android.content.Context
import com.example.data.KhataDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Process-level pre-warmer: asynchronously primes SharedPreferences XML caches
 * and SQLite WAL journal on background I/O threads before Activity UI inflation.
 */
class OkKhataApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val appCtx = applicationContext
        appScope.launch {
            try {
                appCtx.getSharedPreferences("okkhata_settings", Context.MODE_PRIVATE)
                appCtx.getSharedPreferences("app_online_update_prefs", Context.MODE_PRIVATE)
                appCtx.getSharedPreferences("google_cloud_sync_prefs", Context.MODE_PRIVATE)
                KhataDatabase.getDatabase(appCtx).openHelper.writableDatabase
                com.example.data.FastLedgerCache.loadSnapshot(appCtx)
                com.example.sms.AutoSmsManager.schedulePeriodicWork(appCtx)
            } catch (_: Throwable) {
            }
        }
    }
}
