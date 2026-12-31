package com.git.note.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.git.note.data.git.GitSyncManager
import com.git.note.data.git.GitSyncPhase
import java.util.concurrent.TimeUnit
import org.koin.core.context.GlobalContext

/**
 * Periodic background sync.
 *
 * A no-op unless a remote is configured and nothing is waiting on the user: a stopped merge or an
 * unrelated-history decision is the user's call, and retrying those every 15 minutes would only
 * waste battery. Network/credential failures ask WorkManager to retry with exponential backoff.
 */
class SyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val sync = GlobalContext.get().get<GitSyncManager>()

        val before = sync.statusFlow.value
        if (!before.configured) return Result.success()
        if (before.phase == GitSyncPhase.CONFLICT ||
            before.phase == GitSyncPhase.UNRELATED_HISTORIES ||
            before.mergeInProgress
        ) {
            return Result.success()
        }

        val result = sync.sync()
        if (result.isFailure) return Result.retry()

        val after = sync.statusFlow.value
        return if (after.phase == GitSyncPhase.ERROR) Result.retry() else Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "git_note_git_sync"
    }
}

/**
 * Applies the configurable periodic sync policy to WorkManager.
 * Safe to call on every app start and whenever a schedule setting changes.
 */
class SyncScheduler(
    private val context: Context,
    private val preferences: SyncSchedulePreferences,
) {

    fun apply() = apply(preferences.settings.value)

    fun apply(settings: SyncScheduleSettings) {
        if (!settings.enabled) {
            cancel()
            return
        }
        val interval = settings.intervalMinutes
            .coerceAtLeast(SyncScheduleSettings.MIN_INTERVAL_MINUTES)
        val networkType = if (settings.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val request = PeriodicWorkRequestBuilder<SyncWorker>(
            interval,
            TimeUnit.MINUTES,
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(networkType)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        // UPDATE 让间隔 / 网络约束修改后立即替换已排队的周期任务
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            SyncWorker.UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(SyncWorker.UNIQUE_NAME)
    }
}
