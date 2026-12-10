package com.develop.pocketsplit.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.GroupSyncRepository
import com.develop.pocketsplit.data.repository.SyncRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import java.io.IOException

/** Sube los cambios pendientes. WorkManager solo lo ejecuta con red y lo reintenta si falla. */
class SyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ownerId = FirebaseOwnerProvider().current()
        if (ownerId.isEmpty()) return Result.success() // sin cuenta no hay nada que subir

        val database = PocketSplitDatabase.getInstance(applicationContext)
        val sync = SyncRepository(database)
        val groupSync = GroupSyncRepository(database)
        return try {
            sync.pushPending(ownerId)
            groupSync.pushPending(ownerId)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) Result.failure()
            else Result.retry()
        } catch (e: IOException) {
            Result.retry()
        } catch (e: Exception) {
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    private companion object {
        const val MAX_ATTEMPTS = 5
    }
}