package com.hfutplus.companion.data.campuscard

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hfutplus.companion.HFUTPlusApplication
import java.util.concurrent.TimeUnit

class CampusCardSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? HFUTPlusApplication ?: return Result.success()
        val repository = app.container.campusCardRepository
        if (!repository.isConfigured) return Result.success()
        repository.refresh()
        return Result.success()
    }
}

object CampusCardSyncScheduler {
    private const val PERIODIC_WORK = "campus-card-sync"
    private const val ONE_SHOT_WORK = "campus-card-sync-now"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<CampusCardSyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun syncNow(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            ONE_SHOT_WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<CampusCardSyncWorker>().build(),
        )
    }
}
