package com.samedhrmn.mentesebank.ui.transfer

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import com.samedhrmn.mentesebank.data.BankRepository
import com.samedhrmn.mentesebank.model.Money
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.model.TransferOrder
import com.samedhrmn.mentesebank.server.StartResult
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

enum class AmountError { MISSING, NOT_ENOUGH_MONEY }

enum class FormProblem { OFFLINE, REFUSED }

/**
 * Everything typed here lives in [SavedStateHandle], so it survives both a fold (the ViewModel stays
 * in memory) and the process being killed in the background (the handle is restored).
 */
@OptIn(SavedStateHandleSaveableApi::class)
class TransferFormViewModel(
    val accountId: String,
    private val repository: BankRepository,
    private val saved: SavedStateHandle,
) : ViewModel() {

    val amount = saved.saveable("amount", saver = TextFieldState.Saver) { TextFieldState() }
    val note = saved.saveable("note", saver = TextFieldState.Saver) { TextFieldState() }
    val recipientId = saved.getStateFlow<String?>(RECIPIENT, null)
    val showErrors = saved.getStateFlow(SHOW_ERRORS, false)

    val overview = repository.overview

    var isStarting by mutableStateOf(false)
        private set
    var problem by mutableStateOf<FormProblem?>(null)
        private set

    /** Set when the bank has registered the transfer; the screen navigates and calls [onOpened]. */
    var opened by mutableStateOf<OperationId?>(null)
        private set

    init {
        viewModelScope.launch { repository.refresh() }
    }

    fun selectRecipient(id: String) {
        saved[RECIPIENT] = id
    }

    fun amountError(): AmountError? {
        val value = Money.parse(amount.text.toString()) ?: return AmountError.MISSING
        val balance = overview.value?.account(accountId)?.balance
        return when {
            value <= Money.Zero -> AmountError.MISSING
            balance != null && value > balance -> AmountError.NOT_ENOUGH_MONEY
            else -> null
        }
    }

    fun proceed() {
        if (isStarting) return
        val recipient = recipientId.value
        val value = Money.parse(amount.text.toString())
        if (recipient == null || value == null || amountError() != null) {
            saved[SHOW_ERRORS] = true
            return
        }
        val order = TransferOrder(accountId, recipient, value, note.text.toString().trim())
        val id = operationFor(order)
        isStarting = true
        problem = null
        viewModelScope.launch {
            when (repository.start(id, order)) {
                is StartResult.Started -> opened = id
                is StartResult.Refused -> problem = FormProblem.REFUSED
                null -> problem = FormProblem.OFFLINE
            }
            isStarting = false
        }
    }

    fun onOpened() {
        opened = null
    }

    /**
     * An unchanged order keeps its id, so pressing the button again continues the same transfer.
     * A changed order is a different transfer and gets a new one. The id is saved before it is used.
     */
    private fun operationFor(order: TransferOrder): OperationId {
        val content = Json.encodeToString(order)
        val current = saved.get<String>(OPERATION_ID)
        if (current != null && saved.get<String>(OPERATION_ORDER) == content) return OperationId(current)
        return OperationId.new().also {
            saved[OPERATION_ID] = it.value
            saved[OPERATION_ORDER] = content
        }
    }

    private companion object {
        const val RECIPIENT = "recipient"
        const val SHOW_ERRORS = "showErrors"
        const val OPERATION_ID = "operationId"
        const val OPERATION_ORDER = "operationOrder"
    }
}
