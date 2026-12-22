package com.jesreina.tasasbcv.sync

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
import com.jesreina.tasasbcv.data.TasasRepository
import com.jesreina.tasasbcv.widget.WidgetUpdater
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class SyncRatesWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val result = TasasRepository.fetchLatest(applicationContext)
        WidgetUpdater.updateAll(applicationContext)
        return if (result.isSuccess) Result.success() else Result.retry()
    }
}

object SyncScheduler {
    private const val PERIODIC_WORK_NAME = "tasas_vex_periodic_30m"
    private const val IMMEDIATE_WORK_NAME = "tasas_vex_refresh_now"

    /**
     * Alinea el refresco periódico al minuto :01 y :31 (hora Venezuela VET),
     * justo 1 minuto después de que el bot empuja al Cloudflare Worker en :00 y :30.
     */
    fun scheduleHalfHourAligned(context: Context) {
        val vetZone = ZoneId.of("America/Caracas")
        val now = ZonedDateTime.now(vetZone)
        val targetMinute = if (now.minute < 1) 1 else if (now.minute < 31) 31 else 61
        val nextRun = if (targetMinute == 61) {
            now.plusHours(1).withMinute(1).withSecond(15).withNano(0)
        } else {
            now.withMinute(targetMinute).withSecond(15).withNano(0)
        }
        val initialDelayMinutes = Duration.between(now, nextRun).toMinutes().coerceAtLeast(1)

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<SyncRatesWorker>(30, TimeUnit.MINUTES)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerImmediateRefresh(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<SyncRatesWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
