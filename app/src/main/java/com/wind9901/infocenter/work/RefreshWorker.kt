package com.wind9901.infocenter.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.wind9901.infocenter.data.Repository
import com.wind9901.infocenter.data.SettingsStore
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** 背景定時更新（App 不在前景時）。Boox 需要把本 App 從「凍結」清單移除才會執行。 */
class RefreshWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val s = SettingsStore.load(applicationContext)
        val now = LocalTime.now(ZoneId.of("Asia/Tokyo"))
        if (s.isNight(now.hour * 60 + now.minute)) return Result.success()
        Repository.refresh(applicationContext)
        return Result.success()
    }

    companion object {
        private const val NAME = "periodic-refresh"

        fun schedule(ctx: Context) {
            val s = SettingsStore.load(ctx)
            val minutes = s.refreshMinutes.coerceAtLeast(15).toLong()
            val req = PeriodicWorkRequestBuilder<RefreshWorker>(minutes, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
