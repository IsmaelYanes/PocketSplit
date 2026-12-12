package com.develop.pocketsplit.ui.viewmodel

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.develop.pocketsplit.R
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.AddParticipantResult
import com.develop.pocketsplit.data.repository.CreateExpenseResult
import com.develop.pocketsplit.data.repository.DeleteGroupResult
import com.develop.pocketsplit.data.repository.DeleteExpenseResult
import com.develop.pocketsplit.data.repository.EditExpenseResult
import com.develop.pocketsplit.data.repository.FinanceRepository
import com.develop.pocketsplit.data.repository.GroupRepository
import com.develop.pocketsplit.data.repository.GroupOverviewResult
import com.develop.pocketsplit.data.repository.GroupSharingRepository
import com.develop.pocketsplit.data.repository.InviteResult
import com.develop.pocketsplit.data.repository.LoadExpenseForEditResult
import com.develop.pocketsplit.data.repository.RecordSettlementResult
import com.develop.pocketsplit.data.repository.RemoveParticipantResult
import com.develop.pocketsplit.data.repository.RenameParticipantResult
import com.develop.pocketsplit.data.repository.VoidSettlementResult
import com.develop.pocketsplit.data.sync.FirebaseOwnerProvider
import com.develop.pocketsplit.data.sync.SyncScheduler
import com.develop.pocketsplit.domain.BalanceCalculationError
import com.develop.pocketsplit.domain.GroupExpenseFormBuilder
import com.develop.pocketsplit.domain.GroupExpenseFormData
import com.develop.pocketsplit.domain.GroupExpenseFormError
import com.develop.pocketsplit.domain.GroupExpenseFormResult
import com.develop.pocketsplit.domain.GroupOverview
import com.develop.pocketsplit.domain.GroupSettlementDraft
import com.develop.pocketsplit.domain.GroupSettlementFormBuilder
import com.develop.pocketsplit.domain.GroupSettlementFormData
import com.develop.pocketsplit.domain.GroupSettlementFormError
import com.develop.pocketsplit.domain.GroupSettlementFormResult
import com.develop.pocketsplit.domain.SettlementSuggestion
import com.develop.pocketsplit.domain.SplitMethod
import com.develop.pocketsplit.model.ExpenseShare
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.GroupParticipant
import com.develop.pocketsplit.model.SharedExpense
import com.develop.pocketsplit.ui.navigation.Routes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GroupFinanceViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val groupId: String = checkNotNull(savedStateHandle[Routes.FINANCE_ID_ARG])
    private val database = PocketSplitDatabase.getInstance(application)
    private val syncTrigger = SyncScheduler.trigger(application)
    private val owner = FirebaseOwnerProvider()
    private val financeRepository = FinanceRepository(database)
    private val groupRepository = GroupRepository(database, owner, syncTrigger)
    private val sharingRepository = GroupSharingRepository(database, syncTrigger = syncTrigger)

    private val participantSnapshot: Flow<ParticipantSnapshot> =
        groupRepository.observeParticipants(groupId)
            .map { ParticipantSnapshot(participants = it, isLoaded = true) }
            .catch { error ->
                when (error) {
                    is SQLiteException -> emit(
                        ParticipantSnapshot(
                            isLoaded = true,
                            errorMessage = getApplication<Application>().getString(
                                R.string.group_participant_load_error
                            )
                        )
                    )

                    else -> throw error
                }
            }

    private val expenseSnapshot: Flow<ExpenseSnapshot> =
        groupRepository.observeExpenses(groupId)
            .map { ExpenseSnapshot(expenses = it, isLoaded = true) }
            .catch { error ->
                when (error) {
                    is SQLiteException -> emit(
                        ExpenseSnapshot(
                            isLoaded = true,
                            errorMessage = getApplication<Application>().getString(
                                R.string.group_expense_load_error
                            )
                        )
                    )

                    else -> throw error
                }
            }

    private val overviewSnapshot: Flow<OverviewSnapshot> =
        groupRepository.observeOverview(groupId)
            .map { result ->
                when (result) {
                    is GroupOverviewResult.Available ->
                        OverviewSnapshot(overview = result.overview, isLoaded = true)

                    GroupOverviewResult.NotFound ->
                        OverviewSnapshot(
                            isLoaded = true,
                            errorMessage = getApplication<Application>().getString(
                                R.string.group_participant_invalid_group
                            )
                        )

                    is GroupOverviewResult.CalculationError ->
                        OverviewSnapshot(
                            isLoaded = true,
                            errorMessage = getApplication<Application>().getString(
                                when (result.error) {
                                    BalanceCalculationError.INVALID_DATA ->
                                        R.string.group_overview_invalid_data
                                    BalanceCalculationError.OVERFLOW ->
                                        R.string.group_overview_overflow
                                }
                            )
                        )

                    is GroupOverviewResult.StorageError ->
                        OverviewSnapshot(
                            isLoaded = true,
                            errorMessage = getApplication<Application>().getString(
                                R.string.group_overview_load_error
                            )
                        )
                }
            }
            .catch { error ->
                when (error) {
                    is SQLiteException -> emit(
                        OverviewSnapshot(
                            isLoaded = true,
                            errorMessage = getApplication<Application>().getString(
                                R.string.group_overview_load_error
                            )
                        )
                    )

                    else -> throw error
                }
            }

    private val groupDataState: Flow<GroupFinanceDataState> =
        combine(
            financeRepository.observeFinance(groupId),
            participantSnapshot,
            expenseSnapshot,
            overviewSnapshot
        ) { finance, participants, expenses, overview ->
            GroupFinanceDataState(
                isLoading = !participants.isLoaded ||
                        !expenses.isLoaded ||
                        !overview.isLoaded,
                finance = finance,
                participants = participants.participants,
                expenses = expenses.expenses,
                overview = overview.overview,
                overviewErrorMessage = overview.errorMessage,
                errorMessage = participants.errorMessage ?: expenses.errorMessage
            )
        }.catch { error ->
            when (error) {
                is SQLiteException -> emit(
                    GroupFinanceDataState(
                        isLoading = false,
                        errorMessage = getApplication<Application>().getString(
                            R.string.group_participant_load_error
                        )
                    )
                )

                else -> throw error
            }
        }

    private val participantOperation = MutableStateFlow(ParticipantOperationState())
    private val expenseEditor = MutableStateFlow(GroupExpenseEditorUiState())
    private val expenseFeedback = MutableStateFlow(GroupExpenseFeedbackState())
    private val settlementEditor = MutableStateFlow(GroupSettlementEditorUiState())
    private val settlementFeedback = MutableStateFlow(GroupSettlementFeedbackState())
    private val groupDeletion = MutableStateFlow(GroupDeletionUiState())
    private val sharingState = MutableStateFlow(GroupSharingUiState())

    private val baseUiState = combine(
        groupDataState,
        participantOperation,
        expenseEditor,
        expenseFeedback
    ) { groupData, operation, editor, feedback ->
        GroupFinanceUiState(
            isLoading = groupData.isLoading,
            finance = groupData.finance,
            participants = groupData.participants,
            expenses = groupData.expenses,
            loadErrorMessage = groupData.errorMessage,
            overview = groupData.overview,
            overviewErrorMessage = groupData.overviewErrorMessage,
            isSavingParticipant = operation.isSaving,
            participantErrorMessage = operation.errorMessage,
            participantMessage = operation.message,
            shouldDismissAddDialog = operation.shouldDismissAddDialog,
            expenseEditor = editor,
            expenseFeedback = feedback
        )
    }

    val uiState: StateFlow<GroupFinanceUiState> = combine(
        baseUiState,
        settlementEditor,
        settlementFeedback,
        groupDeletion,
        sharingState
    ) { state, editor, feedback, deletion, sharing ->
        state.copy(
            settlementEditor = editor,
            settlementFeedback = feedback,
            groupDeletion = deletion,
            sharing = sharing,
            currentUid = owner.current()
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        GroupFinanceUiState()
    )

    fun addParticipant(name: String) {
        if (participantOperation.value.isSaving) return
        participantOperation.value = ParticipantOperationState(isSaving = true)

        viewModelScope.launch {
            participantOperation.value = when (
                val result = groupRepository.addParticipant(groupId, name)
            ) {
                is AddParticipantResult.Added -> ParticipantOperationState(
                    message = getApplication<Application>().getString(
                        R.string.group_participant_added,
                        result.participant.name
                    ),
                    shouldDismissAddDialog = true
                )

                AddParticipantResult.InvalidName -> ParticipantOperationState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.group_participant_name_required
                    )
                )

                AddParticipantResult.InvalidGroup -> ParticipantOperationState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.group_participant_invalid_group
                    )
                )

                AddParticipantResult.DuplicateParticipant -> ParticipantOperationState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.group_participant_duplicate
                    )
                )

                is AddParticipantResult.StorageError -> ParticipantOperationState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.group_participant_save_error
                    )
                )
            }
        }
    }

    fun removeParticipant(participantId: String) {
        if (participantOperation.value.isSaving) return
        participantOperation.value = ParticipantOperationState(isSaving = true)

        viewModelScope.launch {
            participantOperation.value = when (
                groupRepository.removeOrDeactivateParticipant(groupId, participantId)
            ) {
                RemoveParticipantResult.Removed -> ParticipantOperationState(
                    message = getApplication<Application>().getString(
                        R.string.group_participant_removed
                    )
                )

                RemoveParticipantResult.Deactivated -> ParticipantOperationState(
                    message = getApplication<Application>().getString(
                        R.string.group_participant_deactivated
                    )
                )

                RemoveParticipantResult.NotFound -> ParticipantOperationState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.group_participant_not_found
                    )
                )

                is RemoveParticipantResult.StorageError -> ParticipantOperationState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.group_participant_remove_error
                    )
                )
            }
        }
    }

    fun renameParticipant(participantId: String, name: String) {
        if (participantOperation.value.isSaving) return
        participantOperation.value = ParticipantOperationState(isSaving = true)

        viewModelScope.launch {
            val app = getApplication<Application>()
            participantOperation.value = when (
                groupRepository.renameParticipant(groupId, participantId, name)
            ) {
                is RenameParticipantResult.Renamed -> ParticipantOperationState(
                    message = app.getString(R.string.group_participant_renamed),
                    shouldDismissAddDialog = true
                )

                RenameParticipantResult.InvalidName -> ParticipantOperationState(
                    errorMessage = app.getString(R.string.group_participant_name_required)
                )

                RenameParticipantResult.DuplicateParticipant -> ParticipantOperationState(
                    errorMessage = app.getString(R.string.group_participant_duplicate)
                )

                RenameParticipantResult.NotFound -> ParticipantOperationState(
                    errorMessage = app.getString(R.string.group_participant_not_found)
                )

                is RenameParticipantResult.StorageError -> ParticipantOperationState(
                    errorMessage = app.getString(R.string.group_participant_rename_error)
                )
            }
        }
    }

    fun clearParticipantFeedback() {
        if (!participantOperation.value.isSaving) {
            participantOperation.value = participantOperation.value.copy(
                errorMessage = null,
                message = null
            )
        }
    }

    fun consumeAddParticipantSuccess() {
        participantOperation.value = participantOperation.value.copy(
            shouldDismissAddDialog = false
        )
    }

    fun resetParticipantOperation() {
        if (!participantOperation.value.isSaving) {
            participantOperation.value = ParticipantOperationState()
        }
    }

    fun startNewExpense() {
        expenseFeedback.value = GroupExpenseFeedbackState()
        expenseEditor.value = GroupExpenseEditorUiState(isOpen = true)
    }

    fun loadExpenseForEditing(expenseId: String) {
        if (expenseEditor.value.isSaving) return
        expenseFeedback.value = GroupExpenseFeedbackState()
        expenseEditor.value = GroupExpenseEditorUiState(
            isOpen = true,
            isLoading = true
        )

        viewModelScope.launch {
            expenseEditor.value = when (
                val result = groupRepository.loadExpenseForEditing(groupId, expenseId)
            ) {
                is LoadExpenseForEditResult.Available -> {
                    val ambiguousPayer = result.expense.payerId.takeIf { payerId ->
                        result.expense.splitMethod == SplitMethod.EQUAL &&
                                result.shares.any {
                                    it.participantId == payerId && it.isBeneficiary == null
                                }
                    }
                    GroupExpenseEditorUiState(
                        isOpen = true,
                        expense = result.expense,
                        shares = result.shares,
                        legacyAmbiguousPayerId = ambiguousPayer
                    )
                }

                LoadExpenseForEditResult.NotFound -> GroupExpenseEditorUiState(
                    isOpen = true,
                    loadFailed = true,
                    errorMessage = getApplication<Application>().getString(
                        R.string.group_expense_not_found
                    )
                )

                is LoadExpenseForEditResult.StorageError -> GroupExpenseEditorUiState(
                    isOpen = true,
                    loadFailed = true,
                    errorMessage = getApplication<Application>().getString(
                        R.string.group_expense_load_error
                    )
                )
            }
        }
    }

    fun saveExpense(formData: GroupExpenseFormData) {
        val editor = expenseEditor.value
        if (!editor.isOpen || editor.isLoading || editor.isSaving) return

        when (
            val draft = GroupExpenseFormBuilder.build(
                formData.copy(existingExpense = editor.expense)
            )
        ) {
            is GroupExpenseFormResult.Invalid -> {
                expenseEditor.value = editor.copy(
                    errorMessage = expenseFormErrorMessage(draft.error)
                )
            }

            is GroupExpenseFormResult.Valid -> {
                expenseEditor.value = editor.copy(
                    isSaving = true,
                    errorMessage = null
                )
                viewModelScope.launch {
                    val result = editor.expense?.let {
                        groupRepository.editExpense(it.id, draft.expense, draft.inputs)
                    } ?: groupRepository.createExpense(groupId, draft.expense, draft.inputs)

                    when (result) {
                        is CreateExpenseResult.Created,
                        is EditExpenseResult.Updated -> {
                            expenseFeedback.value = GroupExpenseFeedbackState(
                                message = getApplication<Application>().getString(
                                    if (editor.expense == null) {
                                        R.string.group_expense_created
                                    } else {
                                        R.string.group_expense_updated
                                    }
                                )
                            )
                            expenseEditor.value = GroupExpenseEditorUiState(
                                shouldDismiss = true
                            )
                        }

                        else -> {
                            expenseEditor.value = editor.copy(
                                errorMessage = expenseResultErrorMessage(result)
                            )
                        }
                    }
                }
            }
        }
    }

    fun dismissExpenseEditor() {
        if (!expenseEditor.value.isSaving) {
            expenseEditor.value = GroupExpenseEditorUiState()
        }
    }

    fun consumeExpenseEditorDismiss() {
        if (expenseEditor.value.shouldDismiss) {
            expenseEditor.value = GroupExpenseEditorUiState()
        }
    }

    fun clearExpenseEditorError() {
        if (!expenseEditor.value.isSaving) {
            expenseEditor.value = expenseEditor.value.copy(errorMessage = null)
        }
    }

    fun deleteExpense(expenseId: String) {
        if (expenseFeedback.value.isDeleting) return
        expenseFeedback.value = GroupExpenseFeedbackState(isDeleting = true)

        viewModelScope.launch {
            expenseFeedback.value = when (groupRepository.deleteExpense(expenseId)) {
                DeleteExpenseResult.Deleted -> GroupExpenseFeedbackState(
                    message = getApplication<Application>().getString(
                        R.string.group_expense_deleted
                    )
                )

                DeleteExpenseResult.NotFound -> GroupExpenseFeedbackState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.group_expense_not_found
                    )
                )

                is DeleteExpenseResult.StorageError -> GroupExpenseFeedbackState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.group_expense_delete_error
                    )
                )
            }
        }
    }

    fun clearExpenseFeedback() {
        if (!expenseFeedback.value.isDeleting) {
            expenseFeedback.value = GroupExpenseFeedbackState()
        }
    }

    fun startNewSettlement(suggestion: SettlementSuggestion? = null) {
        val participants = uiState.value.participants
        val fromId = suggestion?.fromParticipantId
            ?: participants.firstOrNull()?.id.orEmpty()
        val toId = suggestion?.toParticipantId
            ?: participants.firstOrNull { it.id != fromId }?.id.orEmpty()
        settlementFeedback.value = GroupSettlementFeedbackState()
        settlementEditor.value = GroupSettlementEditorUiState(
            isOpen = true,
            fromParticipantId = fromId,
            toParticipantId = toId,
            amountText = suggestion?.amountCents?.let(::formatCentsInput).orEmpty()
        )
    }

    fun prepareSettlement(formData: GroupSettlementFormData) {
        val editor = settlementEditor.value
        if (!editor.isOpen || editor.isSaving) return

        when (val result = GroupSettlementFormBuilder.build(formData)) {
            is GroupSettlementFormResult.Invalid ->
                settlementEditor.value = editor.copy(
                    errorMessage = settlementFormErrorMessage(result.error)
                )

            is GroupSettlementFormResult.Valid ->
                settlementEditor.value = editor.copy(
                    pendingConfirmation = result.draft,
                    errorMessage = null
                )
        }
    }

    fun cancelSettlementConfirmation() {
        val editor = settlementEditor.value
        if (!editor.isSaving) {
            settlementEditor.value = editor.copy(
                pendingConfirmation = null,
                errorMessage = null
            )
        }
    }

    fun confirmSettlement() {
        val editor = settlementEditor.value
        val draft = editor.pendingConfirmation ?: return
        if (!editor.isOpen || editor.isSaving) return

        settlementEditor.value = editor.copy(isSaving = true, errorMessage = null)
        viewModelScope.launch {
            when (
                val result = groupRepository.recordSettlement(
                    groupId = groupId,
                    fromId = draft.fromParticipantId,
                    toId = draft.toParticipantId,
                    amountCents = draft.amountCents
                )
            ) {
                is RecordSettlementResult.Recorded -> {
                    settlementFeedback.value = GroupSettlementFeedbackState(
                        message = getApplication<Application>().getString(
                            R.string.group_settlement_recorded
                        )
                    )
                    settlementEditor.value = GroupSettlementEditorUiState(
                        shouldDismiss = true
                    )
                }

                else -> settlementEditor.value = editor.copy(
                    pendingConfirmation = null,
                    errorMessage = settlementResultErrorMessage(result)
                )
            }
        }
    }

    fun dismissSettlementEditor() {
        if (!settlementEditor.value.isSaving) {
            settlementEditor.value = GroupSettlementEditorUiState()
        }
    }

    fun consumeSettlementEditorDismiss() {
        if (settlementEditor.value.shouldDismiss) {
            settlementEditor.value = GroupSettlementEditorUiState()
        }
    }

    fun clearSettlementEditorError() {
        if (!settlementEditor.value.isSaving) {
            settlementEditor.value = settlementEditor.value.copy(errorMessage = null)
        }
    }

    fun voidSettlement(settlementId: String) {
        if (settlementFeedback.value.isVoiding) return
        settlementFeedback.value = GroupSettlementFeedbackState(isVoiding = true)

        viewModelScope.launch {
            settlementFeedback.value = when (groupRepository.voidSettlement(settlementId)) {
                VoidSettlementResult.Voided -> GroupSettlementFeedbackState(
                    message = getApplication<Application>().getString(
                        R.string.group_settlement_voided
                    )
                )

                VoidSettlementResult.NotFound -> GroupSettlementFeedbackState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.group_settlement_not_found
                    )
                )

                is VoidSettlementResult.StorageError -> GroupSettlementFeedbackState(
                    errorMessage = getApplication<Application>().getString(
                        R.string.group_settlement_void_error
                    )
                )
            }
        }
    }

    fun clearSettlementFeedback() {
        if (!settlementFeedback.value.isVoiding) {
            settlementFeedback.value = GroupSettlementFeedbackState()
        }
    }

    fun deleteGroup(onDeleted: () -> Unit) {
        if (groupDeletion.value.isDeleting) return
        groupDeletion.value = GroupDeletionUiState(isDeleting = true)

        viewModelScope.launch {
            when (groupRepository.deleteGroup(groupId)) {
                DeleteGroupResult.Deleted -> {
                    groupDeletion.value = GroupDeletionUiState()
                    onDeleted()
                }

                DeleteGroupResult.NotFound -> groupDeletion.value =
                    GroupDeletionUiState(
                        errorMessage = getApplication<Application>().getString(
                            R.string.group_delete_not_found
                        )
                    )

                is DeleteGroupResult.StorageError -> groupDeletion.value =
                    GroupDeletionUiState(
                        errorMessage = getApplication<Application>().getString(
                            R.string.group_delete_error
                        )
                    )
            }
        }
    }

    fun clearGroupDeletionError() {
        if (!groupDeletion.value.isDeleting &&
            groupDeletion.value.errorMessage != null
        ) {
            groupDeletion.value = GroupDeletionUiState()
        }
    }

    // ------------------------------------------------- compartir el grupo

    /** Invita por correo a otro usuario registrado. El resultado se refleja en [sharingState]. */
    fun inviteByEmail(email: String) {
        if (sharingState.value.isInviting) return
        sharingState.update {
            it.copy(isInviting = true, inviteError = null, inviteMessage = null)
        }

        viewModelScope.launch {
            val app = getApplication<Application>()
            val result = sharingRepository.inviteByEmail(groupId, email)
            sharingState.update { current ->
                when (result) {
                    InviteResult.Sent -> current.copy(
                        isInviting = false,
                        inviteMessage = app.getString(
                            R.string.group_invite_sent,
                            email.trim().lowercase()
                        ),
                        shouldDismissInvite = true
                    )

                    else -> current.copy(
                        isInviting = false,
                        inviteError = app.getString(
                            when (result) {
                                InviteResult.InvalidEmail -> R.string.group_invite_invalid_email
                                InviteResult.SelfInvite -> R.string.group_invite_self
                                InviteResult.NotLoggedIn -> R.string.group_invite_not_logged_in
                                InviteResult.GroupNotFound -> R.string.group_invite_not_found
                                InviteResult.GroupNotSynced -> R.string.group_invite_not_synced
                                InviteResult.UserNotRegistered -> R.string.group_invite_user_not_registered
                                else -> R.string.group_invite_error
                            }
                        )
                    )
                }
            }
        }
    }

    fun clearInviteFeedback() {
        if (!sharingState.value.isInviting) {
            sharingState.update { it.copy(inviteError = null, inviteMessage = null) }
        }
    }

    fun consumeInviteDismiss() {
        sharingState.update { it.copy(shouldDismissInvite = false) }
    }

    fun resetInvite() {
        if (!sharingState.value.isInviting) {
            sharingState.update {
                it.copy(inviteError = null, inviteMessage = null, shouldDismissInvite = false)
            }
        }
    }

    /** "Yo soy este participante": vincula mi cuenta a uno de los participantes del grupo. */
    fun linkMeToParticipant(participantId: String) {
        if (sharingState.value.isLinkingIdentity) return
        sharingState.update { it.copy(isLinkingIdentity = true, identityError = null) }

        viewModelScope.launch {
            val error = try {
                sharingRepository.linkMeToParticipant(groupId, participantId)
                null
            } catch (e: CancellationException) {
                throw e
            } catch (_: SQLiteException) {
                getApplication<Application>().getString(R.string.group_identity_error)
            }
            sharingState.update { it.copy(isLinkingIdentity = false, identityError = error) }
        }
    }

    /** Nombre sugerido (el de la cuenta) al unirse con "No estoy en la lista". */
    fun suggestedJoinName(): String = sharingRepository.myDisplayName()

    fun clearIdentityError() {
        if (!sharingState.value.isLinkingIdentity) {
            sharingState.update { it.copy(identityError = null) }
        }
    }

    /** "No estoy en la lista": se crea un participante con el nombre elegido y se vincula a mi cuenta. */
    fun joinAsNewParticipant(name: String) {
        if (sharingState.value.isLinkingIdentity) return
        sharingState.update { it.copy(isLinkingIdentity = true, identityError = null) }

        viewModelScope.launch {
            val app = getApplication<Application>()
            val error = try {
                when (val result = groupRepository.addParticipant(groupId, name)) {
                    is AddParticipantResult.Added -> {
                        sharingRepository.linkMeToParticipant(groupId, result.participant.id)
                        null
                    }

                    AddParticipantResult.InvalidName ->
                        app.getString(R.string.group_participant_name_required)

                    AddParticipantResult.DuplicateParticipant ->
                        app.getString(R.string.group_participant_duplicate)

                    else -> app.getString(R.string.group_identity_error)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SQLiteException) {
                app.getString(R.string.group_identity_error)
            }
            sharingState.update { it.copy(isLinkingIdentity = false, identityError = error) }
        }
    }

    private fun expenseFormErrorMessage(error: GroupExpenseFormError): String {
        val messageId = when (error) {
            GroupExpenseFormError.INVALID_GROUP ->
                R.string.group_participant_invalid_group
            GroupExpenseFormError.INVALID_AMOUNT ->
                R.string.group_expense_amount_invalid
            GroupExpenseFormError.DESCRIPTION_REQUIRED ->
                R.string.group_expense_description_required
            GroupExpenseFormError.INVALID_DATE ->
                R.string.group_expense_date_invalid
            GroupExpenseFormError.PAYER_REQUIRED ->
                R.string.group_expense_payer_required
            GroupExpenseFormError.NO_BENEFICIARIES,
            GroupExpenseFormError.INVALID_BENEFICIARIES ->
                R.string.group_expense_beneficiaries_required
            GroupExpenseFormError.INVALID_SPLIT_VALUE ->
                R.string.group_expense_split_value_invalid
            GroupExpenseFormError.INVALID_SPLIT_TOTAL ->
                R.string.group_expense_split_total_invalid
            GroupExpenseFormError.LEGACY_BENEFICIARY_CONFIRMATION_REQUIRED ->
                R.string.group_expense_legacy_beneficiary_confirmation
        }
        return getApplication<Application>().getString(messageId)
    }

    private fun settlementFormErrorMessage(error: GroupSettlementFormError): String {
        val messageId = when (error) {
            GroupSettlementFormError.INVALID_GROUP ->
                R.string.group_participant_invalid_group
            GroupSettlementFormError.INVALID_PARTICIPANTS ->
                R.string.group_settlement_participants_invalid
            GroupSettlementFormError.INVALID_AMOUNT ->
                R.string.group_settlement_amount_invalid
        }
        return getApplication<Application>().getString(messageId)
    }

    private fun settlementResultErrorMessage(result: RecordSettlementResult): String {
        val messageId = when (result) {
            RecordSettlementResult.InvalidParticipants ->
                R.string.group_settlement_participants_invalid
            RecordSettlementResult.InvalidAmount ->
                R.string.group_settlement_amount_invalid
            is RecordSettlementResult.StorageError ->
                R.string.group_settlement_record_error
            is RecordSettlementResult.Recorded ->
                throw IllegalStateException("Recorded settlements have no error message")
        }
        return getApplication<Application>().getString(messageId)
    }

    private fun expenseResultErrorMessage(result: Any): String {
        val messageId = when (result) {
            CreateExpenseResult.InvalidGroup,
            EditExpenseResult.NotFound -> R.string.group_expense_not_found
            CreateExpenseResult.InvalidPayer,
            EditExpenseResult.InvalidPayer -> R.string.group_expense_payer_required
            CreateExpenseResult.InvalidAmount,
            EditExpenseResult.InvalidAmount -> R.string.group_expense_amount_invalid
            CreateExpenseResult.InvalidDescription,
            EditExpenseResult.InvalidDescription ->
                R.string.group_expense_description_required
            CreateExpenseResult.InvalidDate,
            EditExpenseResult.InvalidDate -> R.string.group_expense_date_invalid
            CreateExpenseResult.InvalidSplit,
            EditExpenseResult.InvalidSplit -> R.string.group_expense_split_total_invalid
            CreateExpenseResult.Overflow,
            EditExpenseResult.Overflow -> R.string.group_expense_overflow
            is CreateExpenseResult.StorageError,
            is EditExpenseResult.StorageError -> R.string.group_expense_save_error
            else -> throw IllegalStateException("Unexpected expense result: $result")
        }
        return getApplication<Application>().getString(messageId)
    }
}

data class GroupFinanceUiState(
    val isLoading: Boolean = true,
    val finance: Finance? = null,
    val participants: List<GroupParticipant> = emptyList(),
    val expenses: List<SharedExpense> = emptyList(),
    val loadErrorMessage: String? = null,
    val overview: GroupOverview? = null,
    val overviewErrorMessage: String? = null,
    val isSavingParticipant: Boolean = false,
    val participantErrorMessage: String? = null,
    val participantMessage: String? = null,
    val shouldDismissAddDialog: Boolean = false,
    val expenseEditor: GroupExpenseEditorUiState = GroupExpenseEditorUiState(),
    val expenseFeedback: GroupExpenseFeedbackState = GroupExpenseFeedbackState(),
    val settlementEditor: GroupSettlementEditorUiState = GroupSettlementEditorUiState(),
    val settlementFeedback: GroupSettlementFeedbackState = GroupSettlementFeedbackState(),
    val groupDeletion: GroupDeletionUiState = GroupDeletionUiState(),
    val sharing: GroupSharingUiState = GroupSharingUiState(),
    /** uid de la cuenta actual ("" = sin sesión). */
    val currentUid: String = ""
) {
    /** El grupo tiene más de un miembro con cuenta. */
    val isShared: Boolean get() = (finance?.memberCount ?: 1) > 1

    /**
     * La cuenta actual es la propietaria del grupo. Misma regla que usa la sincronización
     * para decidir entre borrar o salir; un grupo local sin dueño cuenta como propio.
     */
    val isOwner: Boolean get() = finance?.groupOwnerId.orEmpty().ifEmpty { currentUid } == currentUid

    /** Grupo compartido en el que la cuenta actual aún no ha dicho quién es. */
    val needsIdentity: Boolean
        get() = isShared &&
                currentUid.isNotEmpty() &&
                participants.isNotEmpty() &&
                participants.none { it.linkedUid == currentUid }
}

data class GroupExpenseEditorUiState(
    val isOpen: Boolean = false,
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
    val expense: SharedExpense? = null,
    val shares: List<ExpenseShare> = emptyList(),
    val legacyAmbiguousPayerId: String? = null,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val shouldDismiss: Boolean = false
)

data class GroupExpenseFeedbackState(
    val isDeleting: Boolean = false,
    val message: String? = null,
    val errorMessage: String? = null
)

data class GroupSettlementEditorUiState(
    val isOpen: Boolean = false,
    val fromParticipantId: String = "",
    val toParticipantId: String = "",
    val amountText: String = "",
    val isSaving: Boolean = false,
    val pendingConfirmation: GroupSettlementDraft? = null,
    val errorMessage: String? = null,
    val shouldDismiss: Boolean = false
)

data class GroupSettlementFeedbackState(
    val isVoiding: Boolean = false,
    val message: String? = null,
    val errorMessage: String? = null
)

data class GroupDeletionUiState(
    val isDeleting: Boolean = false,
    val errorMessage: String? = null
)

data class GroupSharingUiState(
    val isInviting: Boolean = false,
    val inviteError: String? = null,
    val inviteMessage: String? = null,
    val shouldDismissInvite: Boolean = false,
    val isLinkingIdentity: Boolean = false,
    val identityError: String? = null
)

private data class ParticipantSnapshot(
    val participants: List<GroupParticipant> = emptyList(),
    val isLoaded: Boolean = false,
    val errorMessage: String? = null
)

private data class GroupFinanceDataState(
    val isLoading: Boolean = true,
    val finance: Finance? = null,
    val participants: List<GroupParticipant> = emptyList(),
    val expenses: List<SharedExpense> = emptyList(),
    val overview: GroupOverview? = null,
    val overviewErrorMessage: String? = null,
    val errorMessage: String? = null
)

private data class ExpenseSnapshot(
    val expenses: List<SharedExpense> = emptyList(),
    val isLoaded: Boolean = false,
    val errorMessage: String? = null
)

private data class OverviewSnapshot(
    val overview: GroupOverview? = null,
    val isLoaded: Boolean = false,
    val errorMessage: String? = null
)

private data class ParticipantOperationState(
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val message: String? = null,
    val shouldDismissAddDialog: Boolean = false
)

private fun formatCentsInput(amountCents: Long): String =
    "${amountCents / 100}.${(amountCents % 100).toString().padStart(2, '0')}"