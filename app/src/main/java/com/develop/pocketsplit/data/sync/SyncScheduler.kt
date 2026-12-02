package com.develop.pocketsplit.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object SyncScheduler {

    private const val UNIQUE_NAME = "pocketsplit_sync"

    /**
     * Encola una subida. KEEP evita acumular trabajos: si ya hay uno esperando red o
     * ejecutándose, éste recogerá también lo nuevo (pushPending vuelve a consultar).
     */
    fun requestSync(context: Context) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.KEEP, request)
    }

    fun trigger(context: Context): SyncTrigger {
        val appContext = context.applicationContext
        return SyncTrigger { requestSync(appContext) }
    }

    /** Cancela la subida pendiente (p. ej. al borrar la cuenta). */
    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
    }
}