package com.develop.pocketsplit.data.sync

/** Los repositorios avisan por aquí de que hay cambios locales pendientes de subir. */
fun interface SyncTrigger {
    fun requestSync()

    companion object {
        /** Sin efecto: para tests y para código que no sincroniza. */
        val None = SyncTrigger { }
    }
}