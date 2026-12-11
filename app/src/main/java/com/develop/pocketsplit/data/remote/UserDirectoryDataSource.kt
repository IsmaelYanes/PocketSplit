package com.develop.pocketsplit.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.Locale

/**
 * Consulta el directorio de usuarios (`users/{uid}`) para saber si un correo
 * pertenece a una cuenta registrada en PocketSplit. No conoce Room ni la UI.
 */
class UserDirectoryDataSource(
    firestoreProvider: () -> FirebaseFirestore = { FirebaseFirestore.getInstance() }
) {
    private val firestore by lazy(firestoreProvider)
    private val users get() = firestore.collection("users")

    /**
     * `true` si algún perfil tiene ese correo. Se consulta siempre al servidor: con la caché
     * local una consulta sin resultados podría ser un falso "no registrado".
     * Lanza [IOException] si el servidor no responde a tiempo (p. ej. sin conexión).
     */
    suspend fun isRegistered(email: String): Boolean {
        val normalized = email.trim().lowercase(Locale.ROOT)
        return withTimeoutOrNull(QUERY_TIMEOUT_MS) {
            // emailLower lo guardan las cuentas actualizadas; "email" cubre perfiles antiguos.
            existsWhere("emailLower", normalized) || existsWhere("email", normalized)
        } ?: throw IOException("Firestore no respondió en $QUERY_TIMEOUT_MS ms")
    }

    private suspend fun existsWhere(field: String, value: String): Boolean =
        !users.whereEqualTo(field, value).limit(1).get(Source.SERVER).await().isEmpty

    private companion object {
        const val QUERY_TIMEOUT_MS = 10_000L
    }
}