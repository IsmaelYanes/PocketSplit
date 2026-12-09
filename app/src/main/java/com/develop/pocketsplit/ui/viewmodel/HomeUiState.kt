package com.develop.pocketsplit.ui.viewmodel

import com.develop.pocketsplit.model.Finance

data class HomeUiState(
    val finances: List<Finance> = emptyList(),
    val isLoading: Boolean = true,
    val isCreatingFinance: Boolean = false,
    val financeCreationError: String? = null,
    val financeCreationSucceeded: Boolean = false,
    val isCreatingGroup: Boolean = false,
    val groupCreationError: String? = null,
    val groupCreationSucceeded: Boolean = false,
    val isRefreshing: Boolean = false,
    val refreshFailed: Boolean = false,
    /** Cambios locales aún no subidos a la nube. */
    val pendingChanges: Int = 0
)