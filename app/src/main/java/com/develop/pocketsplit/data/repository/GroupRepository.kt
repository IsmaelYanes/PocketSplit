package com.develop.pocketsplit.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import androidx.room.InvalidationTracker
import androidx.room.withTransaction
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.sync.FirebaseOwnerProvider
import com.develop.pocketsplit.data.sync.OwnerProvider
import com.develop.pocketsplit.data.sync.SyncTrigger
import com.develop.pocketsplit.domain.AllocationError
import com.develop.pocketsplit.domain.AllocationResult
import com.develop.pocketsplit.domain.BalanceCalculationError
import com.develop.pocketsplit.domain.GroupBalanceCalculator
import com.develop.pocketsplit.domain.GroupBalanceResult
import com.develop.pocketsplit.domain.GroupExpenseAllocator
import com.develop.pocketsplit.domain.GroupOverview
import com.develop.pocketsplit.domain.SplitShareInput
import com.develop.pocketsplit.model.ExpenseShare
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.GroupParticipant
import com.develop.pocketsplit.model.Settlement
import com.develop.pocketsplit.model.SharedExpense
import com.develop.pocketsplit.model.SyncState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale

sealed interface CreateGroupResult {
    data class Created(val finance: Finance) : CreateGroupResult
    object InvalidName : CreateGroupResult
    object DuplicateParticipant : CreateGroupResult
    object TooFewParticipants : CreateGroupResult
    object NotLoggedIn : CreateGroupResult
    data class StorageError(val cause: SQLiteException) : CreateGroupResult
}

sealed interface AddParticipantResult {
    data class Added(val participant: GroupParticipant) : AddParticipantResult
    object InvalidName : AddParticipantResult
    object InvalidGroup : AddParticipantResult
    object DuplicateParticipant : AddParticipantResult
    data class StorageError(val cause: SQLiteException) : AddParticipantResult
}

sealed interface RemoveParticipantResult {
    object Removed : RemoveParticipantResult
    object Deactivated : RemoveParticipantResult
    object NotFound : RemoveParticipantResult
    data class StorageError(val cause: SQLiteException) : RemoveParticipantResult
}

sealed interface RenameParticipantResult {
    data class Renamed(val participant: GroupParticipant) : RenameParticipantResult
    object InvalidName : RenameParticipantResult
    object DuplicateParticipant : RenameParticipantResult
    object NotFound : RenameParticipantResult
    data class StorageError(val cause: SQLiteException) : RenameParticipantResult
}

sealed interface DeleteGroupResult {
    object Deleted : DeleteGroupResult
    object NotFound : DeleteGroupResult
    data class StorageError(val cause: SQLiteException) : DeleteGroupResult
}

sealed interface CreateExpenseResult {
    data class Created(val expense: SharedExpense) : CreateExpenseResult
    object InvalidGroup : CreateExpenseResult
    object InvalidPayer : CreateExpenseResult
    object InvalidAmount : CreateExpenseResult
    object InvalidDescription : CreateExpenseResult
    object InvalidDate : CreateExpenseResult
    object InvalidSplit : CreateExpenseResult
    object Overflow : CreateExpenseResult
    data class StorageError(val cause: SQLiteException) : CreateExpenseResult
}

sealed interface EditExpenseResult {
    data class Updated(val expense: SharedExpense) : EditExpenseResult
    object NotFound : EditExpenseResult
    object InvalidPayer : EditExpenseResult
    object InvalidAmount : EditExpenseResult
    object InvalidDescription : EditExpenseResult
    object InvalidDate : EditExpenseResult
    object InvalidSplit : EditExpenseResult
    object Overflow : EditExpenseResult
    data class StorageError(val cause: SQLiteException) : EditExpenseResult
}

sealed interface LoadExpenseForEditResult {
    data class Available(
        val expense: SharedExpense,
        val shares: List<ExpenseShare>
    ) : LoadExpenseForEditResult

    object NotFound : LoadExpenseForEditResult
    data class StorageError(val cause: SQLiteException) : LoadExpenseForEditResult
}

sealed interface DeleteExpenseResult {
    object Deleted : DeleteExpenseResult
    object NotFound : DeleteExpenseResult
    data class StorageError(val cause: SQLiteException) : DeleteExpenseResult
}

sealed interface RecordSettlementResult {
    data class Recorded(val settlement: Settlement) : RecordSettlementResult
    object InvalidParticipants : RecordSettlementResult
    object InvalidAmount : RecordSettlementResult
    data class StorageError(val cause: SQLiteException) : RecordSettlementResult
}

sealed interface VoidSettlementResult {
    object Voided : VoidSettlementResult
    object NotFound : VoidSettlementResult
    data class StorageError(val cause: SQLiteException) : VoidSettlementResult
}

sealed interface GroupOverviewResult {
    data class Available(val overview: GroupOverview) : GroupOverviewResult
    object NotFound : GroupOverviewResult
    data class CalculationError(val error: BalanceCalculationError) : GroupOverviewResult
    data class StorageError(val cause: SQLiteException) : GroupOverviewResult
}

class GroupRepository(
    private val database: PocketSplitDatabase,
    private val owner: OwnerProvider = FirebaseOwnerProvider(),
    private val syncTrigger: SyncTrigger = SyncTrigger.None
) {

    private val financeDao = database.financeDao()
    private val participantDao = database.groupParticipantDao()
    private val expenseDao = database.groupExpenseDao()
    private val settlementDao = database.settlementDao()

    fun observeParticipants(groupId: String): Flow<List<GroupParticipant>> =
        participantDao.observeByFinanceId(groupId)

    fun observeExpenses(groupId: String): Flow<List<SharedExpense>> =
        expenseDao.observeByFinanceId(groupId)

    suspend fun createGroup(
        name: String,
        participantNames: List<String>,
        creatorParticipantIndex: Int = 0
    ): CreateGroupResult {
        val trimmedName = name.trim()
        val names = participantNames.map(String::trim)
        if (trimmedName.isEmpty() || names.any(String::isEmpty)) {
            return CreateGroupResult.InvalidName
        }

        val nameKeys = names.map(::nameKey)
        if (nameKeys.toSet().size != nameKeys.size) {
            return CreateGroupResult.DuplicateParticipant
        }
        if (names.size < 2) return CreateGroupResult.TooFewParticipants

        val me = owner.current()
        if (me.isEmpty()) return CreateGroupResult.NotLoggedIn
        val finance = Finance(
            name = trimmedName,
            isGroup = true,
            ownerId = me,
            groupOwnerId = me
        )
        return try {
            database.withTransaction {
                financeDao.insert(finance)
                names.zip(nameKeys).forEachIndexed { index, (participantName, key) ->
                    participantDao.insert(
                        GroupParticipant(
                            financeId = finance.id,
                            name = participantName,
                            nameKey = key,
                            linkedUid = if (index == creatorParticipantIndex && me.isNotEmpty()) me else null
                        )
                    )
                }
            }
            syncTrigger.requestSync()
            CreateGroupResult.Created(finance)
        } catch (exception: SQLiteException) {
            CreateGroupResult.StorageError(exception)
        }
    }

    suspend fun addParticipant(groupId: String, name: String): AddParticipantResult {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return AddParticipantResult.InvalidName
        val key = nameKey(trimmedName)

        return try {
            database.withTransaction {
                val finance = financeDao.getById(groupId)
                if (finance?.isGroup != true) {
                    return@withTransaction AddParticipantResult.InvalidGroup
                }
                if (participantDao.getByNameKey(groupId, key) != null) {
                    return@withTransaction AddParticipantResult.DuplicateParticipant
                }

                val participant = GroupParticipant(
                    financeId = groupId,
                    name = trimmedName,
                    nameKey = key
                )
                participantDao.insert(participant)
                AddParticipantResult.Added(participant)
            }.also { if (it is AddParticipantResult.Added) syncTrigger.requestSync() }
        } catch (exception: SQLiteConstraintException) {
            val duplicateExists = try {
                participantDao.getByNameKey(groupId, key) != null
            } catch (queryException: SQLiteException) {
                return AddParticipantResult.StorageError(queryException)
            }
            if (duplicateExists) {
                AddParticipantResult.DuplicateParticipant
            } else {
                AddParticipantResult.StorageError(exception)
            }
        } catch (exception: SQLiteException) {
            AddParticipantResult.StorageError(exception)
        }
    }

    suspend fun removeOrDeactivateParticipant(
        groupId: String,
        participantId: String
    ): RemoveParticipantResult =
        try {
            database.withTransaction {
                val finance = financeDao.getById(groupId)
                if (finance?.isGroup != true) {
                    return@withTransaction RemoveParticipantResult.NotFound
                }
                val participant = participantDao.getById(groupId, participantId)
                    ?: return@withTransaction RemoveParticipantResult.NotFound

                val now = System.currentTimeMillis()
                if (participantDao.hasHistory(participantId)) {
                    participantDao.update(
                        participant.copy(
                            isActive = false,
                            updatedAt = now,
                            syncState = SyncState.PENDING
                        )
                    )
                    RemoveParticipantResult.Deactivated
                } else {
                    // Borrado lógico: se borra en Firestore en la siguiente subida. El sufijo
                    // libera el nombre para el índice único (financeId, nameKey).
                    participantDao.update(
                        participant.copy(
                            deleted = true,
                            nameKey = "${participant.nameKey}#del#${participant.id}",
                            updatedAt = now,
                            syncState = SyncState.PENDING
                        )
                    )
                    RemoveParticipantResult.Removed
                }
            }.also {
                if (it is RemoveParticipantResult.Removed ||
                    it is RemoveParticipantResult.Deactivated
                ) syncTrigger.requestSync()
            }
        } catch (exception: SQLiteException) {
            RemoveParticipantResult.StorageError(exception)
        }

    suspend fun renameParticipant(
        groupId: String,
        participantId: String,
        newName: String
    ): RenameParticipantResult {
        val trimmedName = newName.trim()
        if (trimmedName.isEmpty()) return RenameParticipantResult.InvalidName
        val key = nameKey(trimmedName)

        return try {
            database.withTransaction {
                val finance = financeDao.getById(groupId)
                if (finance?.isGroup != true) {
                    return@withTransaction RenameParticipantResult.NotFound
                }
                val participant = participantDao.getById(groupId, participantId)
                    ?: return@withTransaction RenameParticipantResult.NotFound

                if (participant.name == trimmedName) {
                    return@withTransaction RenameParticipantResult.Renamed(participant)
                }
                // Otro participante con el mismo nombre (se permite cambiar solo mayúsculas).
                val other = participantDao.getByNameKey(groupId, key)
                if (other != null && other.id != participantId) {
                    return@withTransaction RenameParticipantResult.DuplicateParticipant
                }

                val updated = participant.copy(
                    name = trimmedName,
                    nameKey = key,
                    updatedAt = System.currentTimeMillis(),
                    syncState = SyncState.PENDING
                )
                participantDao.update(updated)
                RenameParticipantResult.Renamed(updated)
            }.also { if (it is RenameParticipantResult.Renamed) syncTrigger.requestSync() }
        } catch (exception: SQLiteConstraintException) {
            RenameParticipantResult.DuplicateParticipant
        } catch (exception: SQLiteException) {
            RenameParticipantResult.StorageError(exception)
        }
    }

    suspend fun deleteGroup(groupId: String): DeleteGroupResult =
        try {
            database.withTransaction {
                val finance = financeDao.getById(groupId)
                if (finance?.isGroup != true) {
                    return@withTransaction DeleteGroupResult.NotFound
                }
                if (finance.ownerId.isEmpty()) {
                    financeDao.deleteById(groupId) // nunca asociado a una cuenta: nada que sincronizar
                } else {
                    financeDao.markDeleted(groupId, System.currentTimeMillis())
                }
                DeleteGroupResult.Deleted
            }.also { if (it is DeleteGroupResult.Deleted) syncTrigger.requestSync() }
        } catch (exception: SQLiteException) {
            DeleteGroupResult.StorageError(exception)
        }

    suspend fun createExpense(
        groupId: String,
        expense: SharedExpense,
        inputs: List<SplitShareInput>
    ): CreateExpenseResult {
        val description = expense.description.trim()
        if (description.isEmpty()) return CreateExpenseResult.InvalidDescription
        if (!isValidDate(expense.date)) return CreateExpenseResult.InvalidDate
        if (expense.amountCents <= 0) return CreateExpenseResult.InvalidAmount

        return try {
            database.withTransaction {
                val finance = financeDao.getById(groupId)
                if (finance?.isGroup != true) {
                    return@withTransaction CreateExpenseResult.InvalidGroup
                }

                val payer = participantDao.getById(groupId, expense.payerId)
                if (payer?.isActive != true) {
                    return@withTransaction CreateExpenseResult.InvalidPayer
                }

                val beneficiaries = if (inputs.isEmpty()) {
                    emptyList()
                } else {
                    participantDao.getByIds(groupId, inputs.map { it.participantId })
                }
                if (beneficiaries.size != inputs.size || beneficiaries.any { !it.isActive }) {
                    return@withTransaction CreateExpenseResult.InvalidSplit
                }

                val savedExpense = expense.copy(
                    financeId = groupId,
                    description = description,
                    syncState = SyncState.PENDING,
                    deleted = false
                )
                when (
                    val allocation = GroupExpenseAllocator.allocate(
                        savedExpense.amountCents,
                        savedExpense.payerId,
                        savedExpense.splitMethod,
                        inputs
                    )
                ) {
                    is AllocationResult.Failure ->
                        createExpenseFailure(allocation.error)

                    is AllocationResult.Success -> {
                        val shares = allocation.amountsCents.toExpenseShares(savedExpense, inputs)
                        expenseDao.insert(savedExpense)
                        expenseDao.insertShares(shares)
                        CreateExpenseResult.Created(savedExpense)
                    }
                }
            }.also { if (it is CreateExpenseResult.Created) syncTrigger.requestSync() }
        } catch (exception: SQLiteException) {
            CreateExpenseResult.StorageError(exception)
        }
    }

    suspend fun editExpense(
        expenseId: String,
        updatedExpense: SharedExpense,
        inputs: List<SplitShareInput>
    ): EditExpenseResult {
        val description = updatedExpense.description.trim()
        if (description.isEmpty()) return EditExpenseResult.InvalidDescription
        if (!isValidDate(updatedExpense.date)) return EditExpenseResult.InvalidDate
        if (updatedExpense.amountCents <= 0) return EditExpenseResult.InvalidAmount

        return try {
            database.withTransaction {
                val original = expenseDao.getById(expenseId)
                    ?: return@withTransaction EditExpenseResult.NotFound
                val finance = financeDao.getById(original.financeId)
                if (finance?.isGroup != true) {
                    return@withTransaction EditExpenseResult.NotFound
                }

                val payer = participantDao.getById(original.financeId, updatedExpense.payerId)
                if (payer == null ||
                    (!payer.isActive && updatedExpense.payerId != original.payerId)
                ) {
                    return@withTransaction EditExpenseResult.InvalidPayer
                }

                val originalShares = expenseDao.getSharesByExpenseId(expenseId)
                val originalParticipantIds = originalShares.mapTo(hashSetOf()) { it.participantId }
                val beneficiaryIds = inputs.map { it.participantId }
                val participants = if (beneficiaryIds.isEmpty()) {
                    emptyList()
                } else {
                    participantDao.getByIds(original.financeId, beneficiaryIds)
                }
                if (participants.size != beneficiaryIds.size ||
                    participants.any {
                        !it.isActive && it.id !in originalParticipantIds
                    }
                ) {
                    return@withTransaction EditExpenseResult.InvalidSplit
                }

                val savedExpense = updatedExpense.copy(
                    id = original.id,
                    financeId = original.financeId,
                    payerId = payer.id,
                    description = description,
                    createdAt = original.createdAt,
                    updatedAt = System.currentTimeMillis(),
                    syncState = SyncState.PENDING,
                    deleted = false
                )
                when (
                    val allocation = GroupExpenseAllocator.allocate(
                        savedExpense.amountCents,
                        savedExpense.payerId,
                        savedExpense.splitMethod,
                        inputs
                    )
                ) {
                    is AllocationResult.Failure ->
                        editExpenseFailure(allocation.error)

                    is AllocationResult.Success -> {
                        val shares = allocation.amountsCents.toExpenseShares(savedExpense, inputs)
                        expenseDao.update(savedExpense)
                        expenseDao.deleteSharesByExpenseId(expenseId)
                        expenseDao.insertShares(shares)
                        EditExpenseResult.Updated(savedExpense)
                    }
                }
            }.also { if (it is EditExpenseResult.Updated) syncTrigger.requestSync() }
        } catch (exception: SQLiteException) {
            EditExpenseResult.StorageError(exception)
        }
    }

    suspend fun loadExpenseForEditing(
        groupId: String,
        expenseId: String
    ): LoadExpenseForEditResult =
        try {
            database.withTransaction {
                val finance = financeDao.getById(groupId)
                if (finance?.isGroup != true) {
                    return@withTransaction LoadExpenseForEditResult.NotFound
                }
                val expense = expenseDao.getById(expenseId)
                    ?: return@withTransaction LoadExpenseForEditResult.NotFound
                if (expense.financeId != groupId) {
                    return@withTransaction LoadExpenseForEditResult.NotFound
                }
                LoadExpenseForEditResult.Available(
                    expense = expense,
                    shares = expenseDao.getSharesByExpenseId(expenseId)
                )
            }
        } catch (exception: SQLiteException) {
            LoadExpenseForEditResult.StorageError(exception)
        }

    suspend fun deleteExpense(expenseId: String): DeleteExpenseResult =
        try {
            database.withTransaction {
                if (expenseDao.getById(expenseId) == null) {
                    return@withTransaction DeleteExpenseResult.NotFound
                }
                expenseDao.markDeleted(expenseId, System.currentTimeMillis())
                // El reparto de un gasto borrado no hace falta: libera también a los participantes.
                expenseDao.deleteSharesByExpenseId(expenseId)
                DeleteExpenseResult.Deleted
            }.also { if (it is DeleteExpenseResult.Deleted) syncTrigger.requestSync() }
        } catch (exception: SQLiteException) {
            DeleteExpenseResult.StorageError(exception)
        }

    suspend fun recordSettlement(
        groupId: String,
        fromId: String,
        toId: String,
        amountCents: Long
    ): RecordSettlementResult {
        if (amountCents <= 0) return RecordSettlementResult.InvalidAmount
        if (fromId == toId) return RecordSettlementResult.InvalidParticipants

        return try {
            database.withTransaction {
                val finance = financeDao.getById(groupId)
                if (finance?.isGroup != true) {
                    return@withTransaction RecordSettlementResult.InvalidParticipants
                }
                val fromParticipant = participantDao.getById(groupId, fromId)
                val toParticipant = participantDao.getById(groupId, toId)
                if (fromParticipant == null || toParticipant == null) {
                    return@withTransaction RecordSettlementResult.InvalidParticipants
                }

                val settlement = Settlement(
                    financeId = groupId,
                    fromParticipantId = fromParticipant.id,
                    toParticipantId = toParticipant.id,
                    amountCents = amountCents
                )
                settlementDao.insert(settlement)
                RecordSettlementResult.Recorded(settlement)
            }.also { if (it is RecordSettlementResult.Recorded) syncTrigger.requestSync() }
        } catch (exception: SQLiteException) {
            RecordSettlementResult.StorageError(exception)
        }
    }

    suspend fun voidSettlement(settlementId: String): VoidSettlementResult =
        try {
            database.withTransaction {
                val settlement = settlementDao.getById(settlementId)
                    ?: return@withTransaction VoidSettlementResult.NotFound
                if (settlement.voidedAt == null) {
                    val now = System.currentTimeMillis()
                    settlementDao.update(
                        settlement.copy(
                            voidedAt = now,
                            updatedAt = now,
                            syncState = SyncState.PENDING
                        )
                    )
                }
                VoidSettlementResult.Voided
            }.also { if (it is VoidSettlementResult.Voided) syncTrigger.requestSync() }
        } catch (exception: SQLiteException) {
            VoidSettlementResult.StorageError(exception)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeOverview(groupId: String): Flow<GroupOverviewResult> =
        callbackFlow {
            val observer = object : InvalidationTracker.Observer(
                "finances",
                "group_participants",
                "shared_expenses",
                "expense_shares",
                "settlements"
            ) {
                override fun onInvalidated(tables: Set<String>) {
                    if (trySend(Unit).isFailure) close()
                }
            }
            database.invalidationTracker.addObserver(observer)
            if (trySend(Unit).isFailure) close()
            awaitClose { database.invalidationTracker.removeObserver(observer) }
        }.buffer(Channel.CONFLATED).map {
            database.withTransaction {
                val finance = financeDao.getById(groupId)
                if (finance?.isGroup != true) {
                    return@withTransaction GroupOverviewResult.NotFound
                }

                val participants = participantDao.getByFinanceId(groupId)
                val expenses = expenseDao.getByFinanceId(groupId)
                val shares = expenseDao.getSharesByFinanceId(groupId)
                val settlements = settlementDao.getByFinanceId(groupId)
                when (
                    val result = GroupBalanceCalculator.calculate(
                        groupId = groupId,
                        participants = participants,
                        expenses = expenses,
                        shares = shares,
                        settlements = settlements
                    )
                ) {
                    is GroupBalanceResult.Failure ->
                        GroupOverviewResult.CalculationError(result.error)

                    is GroupBalanceResult.Success ->
                        GroupOverviewResult.Available(
                            GroupOverview(
                                finance = finance,
                                participants = participants,
                                expenses = expenses,
                                settlements = settlements,
                                balancesCents = result.balance.balancesCents,
                                suggestions = result.balance.suggestions
                            )
                        )
                }
            }
        }.catch { exception ->
            if (exception is SQLiteException) {
                emit(GroupOverviewResult.StorageError(exception))
            } else {
                throw exception
            }
        }

    private fun nameKey(name: String): String = name.lowercase(Locale.ROOT)

    private fun isValidDate(date: String): Boolean =
        try {
            LocalDate.parse(date)
            true
        } catch (_: DateTimeParseException) {
            false
        }

    private fun Map<String, Long>.toExpenseShares(
        expense: SharedExpense,
        inputs: List<SplitShareInput>
    ): List<ExpenseShare> {
        val inputValues = inputs.associate { it.participantId to it.value }
        return map { (participantId, amountCents) ->
            ExpenseShare(
                expenseId = expense.id,
                participantId = participantId,
                amountCents = amountCents,
                inputValue = inputValues[participantId],
                isBeneficiary = inputValues.containsKey(participantId)
            )
        }
    }

    private fun createExpenseFailure(error: AllocationError): CreateExpenseResult =
        when (error) {
            AllocationError.INVALID_PAYER -> CreateExpenseResult.InvalidPayer
            AllocationError.INVALID_TOTAL -> CreateExpenseResult.InvalidAmount
            AllocationError.OVERFLOW -> CreateExpenseResult.Overflow
            else -> CreateExpenseResult.InvalidSplit
        }

    private fun editExpenseFailure(error: AllocationError): EditExpenseResult =
        when (error) {
            AllocationError.INVALID_PAYER -> EditExpenseResult.InvalidPayer
            AllocationError.INVALID_TOTAL -> EditExpenseResult.InvalidAmount
            AllocationError.OVERFLOW -> EditExpenseResult.Overflow
            else -> EditExpenseResult.InvalidSplit
        }
}
