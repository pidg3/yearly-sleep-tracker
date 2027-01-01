package com.pidg3.sleeptracker

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class SleepApp : Application() {
    override fun onCreate() {
        super.onCreate()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "sync-sleep",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.HOURS).build(),
        )
    }
}

/** Hourly refresh, so the widget is up to date without opening the app. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        try {
            val health = HealthSleep(applicationContext)
            if (health.isAvailable() &&
                health.grantedPermissions()
                    .containsAll(listOf(HealthSleep.READ_SLEEP, HealthSleep.READ_IN_BACKGROUND))
            ) {
                health.sync(SleepStore(applicationContext))
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.w("SleepSync", "Background sync failed; trying again next hour", e)
        }
        // Even with nothing new, the 7-day window moves on at midnight.
        SleepWidget.updateAll(applicationContext)
        return Result.success()
    }
}
