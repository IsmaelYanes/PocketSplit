package com.develop.pocketsplit

import android.app.Application
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.SyncRepository
import com.develop.pocketsplit.data.sync.FirebaseOwnerProvider
import com.develop.pocketsplit.data.sync.SyncScheduler
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class PocketSplitApp : Application() {

    override fun onCreate() {
        super.onCreate()

        val sync = SyncRepository(PocketSplitDatabase.getInstance(this))
        val owner = FirebaseOwnerProvider()
        val process = ProcessLifecycleOwner.get()

        process.lifecycleScope.launch {
            // Se dispara al arrancar con sesión y al iniciar sesión; collectLatest cancela
            // la escucha anterior al cambiar de usuario o cerrar sesión.
            owner.observe().collectLatest { ownerId ->
                if (ownerId.isEmpty()) return@collectLatest

                sync.adoptLocalData(ownerId)
                SyncScheduler.requestSync(this@PocketSplitApp)

                // Solo se escucha el servidor con la app visible (ahorra batería y datos).
                process.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    sync.pullChanges(ownerId)
                }
            }
        }
    }
}