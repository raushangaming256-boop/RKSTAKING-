package com.example.sms

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class AutoSmsWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            AutoSmsManager.dispatchDueReminders(applicationContext)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
