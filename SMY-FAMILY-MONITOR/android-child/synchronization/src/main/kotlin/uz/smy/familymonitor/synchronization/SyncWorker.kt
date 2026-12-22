package uz.smy.familymonitor.synchronization

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Application shu interfeysni amalga oshiradi. */
interface SyncHost {
    val syncEngine: SyncEngine
    fun onSyncFinished(outcome: SyncOutcome)
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val host = applicationContext as SyncHost
        val outcome = host.syncEngine.sync()
        host.onSyncFinished(outcome)
        return when (outcome) {
            is SyncOutcome.Success -> Result.success()
            is SyncOutcome.Offline -> {
                // Tarmoq qaytishi bilan navbat 15 daqiqa kutmasdan yuboriladi
                if (SyncScheduler.ONLINE in tags) return Result.retry()
                SyncScheduler.syncWhenOnline(applicationContext)
                Result.success()
            }
            is SyncOutcome.Failed -> if (runAttemptCount < 4) Result.retry() else Result.failure()
            SyncOutcome.NotPaired, is SyncOutcome.Disconnected -> {
                SyncScheduler.stop(applicationContext)
                Result.success()
            }
        }
    }
}

object SyncScheduler {
    private const val PERIODIC = "periodic-sync"
    internal const val ONLINE = "sync-when-online"

    /** 15 daqiqa Android ruxsat bergan eng qisqa oraliq; tizim uni kechiktirishi mumkin. Qayta yoqilganda WorkManager o'zi tiklaydi. */
    fun start(context: Context) {
        // Tarmoq sharti yo'q: internetsiz ham ma'lumot yig'ilib, navbatga tushadi
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun syncWhenOnline(context: Context) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            // Tarmoq bor, lekin server ishlamayotgan bo'lsa ketma-ket urinishlar telefonni charchatmasin
            .setInitialDelay(1, TimeUnit.MINUTES)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .addTag(ONLINE)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(ONLINE, ExistingWorkPolicy.KEEP, request)
    }

    fun stop(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
        WorkManager.getInstance(context).cancelUniqueWork(ONLINE)
    }
}
