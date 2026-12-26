package com.samedhrmn.mentesebank.data

import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.model.Overview
import com.samedhrmn.mentesebank.model.Transfer
import com.samedhrmn.mentesebank.model.TransferOrder
import com.samedhrmn.mentesebank.model.TransferStatus
import com.samedhrmn.mentesebank.server.BankApi
import com.samedhrmn.mentesebank.server.ConfirmResult
import com.samedhrmn.mentesebank.server.ConnectionLostException
import com.samedhrmn.mentesebank.server.StartResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The answer to "what happened to my transfer?", including the honest "I don't know". */
sealed interface Outcome {
    /** [neverArrived]: we sent it, yet the bank is still waiting for a code. No money has moved. */
    data class Known(val transfer: Transfer, val neverArrived: Boolean = false) : Outcome
    data class WrongCode(val attemptsLeft: Int, val transfer: Transfer) : Outcome
    data class CodeExpired(val transfer: Transfer) : Outcome
    data object NoSuchTransfer : Outcome
    data object Unreachable : Outcome
}

class BankRepository(
    private val api: BankApi,
    private val submitted: SubmittedTransfers,
) {
    private val _overview = MutableStateFlow<Overview?>(null)
    val overview: StateFlow<Overview?> = _overview.asStateFlow()

    val unresolved: Flow<List<OperationId>> = submitted.unresolved

    /** Keeps showing the last known data when the bank cannot be reached. */
    suspend fun refresh(): Boolean = try {
        _overview.value = api.overview()
        true
    } catch (_: ConnectionLostException) {
        false
    }

    /** Null when the bank could not be reached. Calling again with the same id is safe. */
    suspend fun start(id: OperationId, order: TransferOrder): StartResult? = try {
        api.start(id, order)
    } catch (_: ConnectionLostException) {
        null
    }

    /**
     * Sends the confirmation. If this id has been sent before, asks for its status first and only
     * sends again when the bank says it is still waiting.
     */
    suspend fun submit(id: OperationId, code: String): Outcome {
        if (id in submitted) {
            val earlier = check(id)
            val stillWaiting = earlier is Outcome.Known && earlier.transfer.status is TransferStatus.AwaitingCode
            if (!stillWaiting) return earlier
        }
        submitted.add(id)
        val outcome = try {
            when (val result = api.confirm(id, code)) {
                is ConfirmResult.Known -> Outcome.Known(result.transfer)
                is ConfirmResult.WrongCode -> Outcome.WrongCode(result.attemptsLeft, result.transfer)
                is ConfirmResult.CodeExpired -> Outcome.CodeExpired(result.transfer)
                ConfirmResult.NoSuchTransfer -> Outcome.NoSuchTransfer
            }
        } catch (_: ConnectionLostException) {
            Outcome.Unreachable
        }
        return outcome.alsoSettle(id)
    }

    /** Asks and never sends. */
    suspend fun check(id: OperationId): Outcome {
        val sentBefore = id in submitted
        val outcome = try {
            when (val transfer = api.status(id)) {
                null -> Outcome.NoSuchTransfer
                else -> Outcome.Known(
                    transfer = transfer,
                    neverArrived = sentBefore && transfer.status is TransferStatus.AwaitingCode,
                )
            }
        } catch (_: ConnectionLostException) {
            Outcome.Unreachable
        }
        return outcome.alsoSettle(id)
    }

    suspend fun resendCode(id: OperationId): Outcome = try {
        api.resendCode(id)?.let { Outcome.Known(it) } ?: Outcome.NoSuchTransfer
    } catch (_: ConnectionLostException) {
        Outcome.Unreachable
    }

    /** Forgets the id once the bank has given a definite answer. */
    private suspend fun Outcome.alsoSettle(id: OperationId): Outcome {
        val open = this is Outcome.Unreachable ||
            (this is Outcome.Known && transfer.status is TransferStatus.Processing)
        if (!open) submitted.remove(id)
        if (this is Outcome.Known && transfer.status is TransferStatus.Completed) refresh()
        return this
    }
}
