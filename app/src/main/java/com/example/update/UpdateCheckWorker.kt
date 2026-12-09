package com.example.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.ui.camera.CameraPreferences
import java.util.concurrent.TimeUnit

/** Controlla in background (anche con l'app chiusa) se c'è una nuova release. */
class UpdateCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): ListenableWorker.Result {
        if (!CameraPreferences.isAutoUpdateCheckEnabled(applicationContext)) {
            return ListenableWorker.Result.success()
        }
        val check = GitHubUpdateManager.checkForUpdates().getOrNull()
        if (check is UpdateCheckResult.Available) {
            UpdateNotifier.notifyIfNew(applicationContext, check.release)
        }
        return ListenableWorker.Result.success()
    }
}

object UpdateScheduler {
    private const val UNIQUE_NAME = "app_update_check"

    /** Da chiamare una volta in CameraApplication.onCreate(). Ogni 12 ore, solo con rete. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
