package com.sciencekadard.rvmm.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sciencekadard.rvmm.RVMMApp
import java.util.concurrent.TimeUnit

object UpdateScheduler {
    private const val WORK_NAME = "rvmm_update_check"

    fun apply(context: Context, settings: AppSettings) {
        val wm = WorkManager.getInstance(context)
        if (!settings.notificationsEnabled || settings.autoCheckHours <= 0) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val hours = settings.autoCheckHours.coerceAtLeast(1).toLong()
        val request = PeriodicWorkRequestBuilder<UpdateWorker>(hours, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}

class UpdateWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = SettingsStore(applicationContext)
        val settings = store.get()
        if (!settings.notificationsEnabled || !settings.notifyNewRelease) return Result.success()
        val repository = (applicationContext as RVMMApp).repository
        val enabled = store.enabledRepos()
        val results = repository.fetchAll(enabled, force = false)
        val device = DeviceDetector.detect(applicationContext)
        val sources = results.mapValues { (repo, result) ->
            UpdateCatalog.apps(result.getOrNull() ?: repository.cachedReleases(repo), device)
        }
        val installed = repository.scanInstalled(sources.values.flatten().distinctBy { it.appId }).installed
        val groups = UpdateCatalog.resolve(sources, installed, device,
            repository.identities::cached, repository.identities::origin)
        results.forEach { (repo, result) ->
            val latest = result.getOrNull()?.firstOrNull { it.assets.isNotEmpty() } ?: return@forEach
            val previous = store.lastNotifiedTag(repo)
            if (previous != null && latest.tag != previous) {
                val updates = groups.filter { it.recommended?.repo == repo }.map { it.app.name }
                Notifier.notifyNewRelease(applicationContext, repo, latest, updates)
            }
            store.setLastNotifiedTag(repo, latest.tag)
        }
        return if (results.values.all { it.isFailure }) Result.retry() else Result.success()
    }
}
