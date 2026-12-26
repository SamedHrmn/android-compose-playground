package com.samedhrmn.mentesebank.server

import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.model.Overview
import com.samedhrmn.mentesebank.model.RejectReason
import com.samedhrmn.mentesebank.model.Transfer
import com.samedhrmn.mentesebank.model.TransferOrder
import java.io.IOException

/** No answer came back. It says nothing about whether the request arrived. */
class ConnectionLostException : IOException("Connection lost")

/** Everything the app may ask the bank. Each call can throw [ConnectionLostException]. */
interface BankApi {
    suspend fun overview(): Overview

    /** Registers the transfer and sends the SMS code. Moves no money. Safe to repeat with the same [id]. */
    suspend fun start(id: OperationId, order: TransferOrder): StartResult

    /** Moves the money, at most once per [id]. Repeating it returns the first result. */
    suspend fun confirm(id: OperationId, code: String): ConfirmResult

    /** Sends a fresh code for the same transfer. */
    suspend fun resendCode(id: OperationId): Transfer?

    suspend fun status(id: OperationId): Transfer?
}

sealed interface StartResult {
    data class Started(val transfer: Transfer) : StartResult
    data class Refused(val reason: RejectReason) : StartResult
}

sealed interface ConfirmResult {
    data class Known(val transfer: Transfer) : ConfirmResult
    data class WrongCode(val attemptsLeft: Int, val transfer: Transfer) : ConfirmResult
    data class CodeExpired(val transfer: Transfer) : ConfirmResult
    data object NoSuchTransfer : ConfirmResult
}
