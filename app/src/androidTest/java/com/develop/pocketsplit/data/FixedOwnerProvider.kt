package com.develop.pocketsplit.data

import com.develop.pocketsplit.data.sync.OwnerProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Propietario fijo para los tests: no depende de Firebase Auth. */
class FixedOwnerProvider(private val ownerId: String = "") : OwnerProvider {
    override fun current(): String = ownerId
    override fun observe(): Flow<String> = flowOf(ownerId)
}