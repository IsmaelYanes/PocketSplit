package com.develop.pocketsplit.data.sync

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Identifica al propietario de los datos locales: el uid de Firebase, o "" si no hay
 * sesión (modo invitado). Permite probar los repositorios sin depender de Firebase.
 */
interface OwnerProvider {
    fun current(): String
    fun observe(): Flow<String>
}

class FirebaseOwnerProvider(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : OwnerProvider {

    override fun current(): String = auth.currentUser?.uid.orEmpty()

    override fun observe(): Flow<String> = callbackFlow {
        // Firebase invoca el listener al registrarlo, así que emite el estado actual.
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid.orEmpty()) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()
}