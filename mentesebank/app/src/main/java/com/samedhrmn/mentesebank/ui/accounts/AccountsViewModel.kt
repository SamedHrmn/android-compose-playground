package com.samedhrmn.mentesebank.ui.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.samedhrmn.mentesebank.data.BankRepository
import com.samedhrmn.mentesebank.model.OperationId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Shared by the accounts list and the account detail. */
class AccountsViewModel(private val repository: BankRepository) : ViewModel() {
    val overview = repository.overview

    /** A transfer whose outcome we never saw. It has to be settled before a new one can start. */
    val unresolved: StateFlow<OperationId?> = repository.unresolved
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun refresh() {
        viewModelScope.launch { repository.refresh() }
    }
}
