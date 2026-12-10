package com.develop.pocketsplit.data.sync

import android.content.Context
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.remote.FinanceRemoteDataSource
import com.develop.pocketsplit.data.remote.GroupRemoteDataSource

/** Elimina todos los datos de un usuario, en la nube y en este dispositivo. */
class UserDataCleaner(
    context: Context,
    private val database: PocketSplitDatabase = PocketSplitDatabase.getInstance(context),
    private val remote: FinanceRemoteDataSource = FinanceRemoteDataSource(),
    private val groupRemote: GroupRemoteDataSource = GroupRemoteDataSource()
) {
    private val appContext = context.applicationContext

    suspend fun deleteAll(ownerId: String) {
        // Evita que una subida en curso recree documentos mientras se borran.
        SyncScheduler.cancel(appContext)
        try {
            remote.deleteAllUserData(ownerId)
            // Borra los grupos de los que es propietario y abandona los demás.
            groupRemote.removeUserFromAllGroups(ownerId)
        } catch (e: Exception) {
            // La cuenta sigue existiendo: se retoma la sincronización normal.
            SyncScheduler.requestSync(appContext)
            throw e
        }
        // Solo si la nube quedó limpia se borra lo local (incluidos cambios sin subir).
        database.financeDao().deleteByOwner(ownerId)
    }
}