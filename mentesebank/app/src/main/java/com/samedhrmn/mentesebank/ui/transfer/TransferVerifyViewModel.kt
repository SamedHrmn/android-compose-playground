package com.samedhrmn.mentesebank.ui.transfer

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.samedhrmn.mentesebank.data.BankRepository
import com.samedhrmn.mentesebank.data.Outcome
import com.samedhrmn.mentesebank.model.Clock
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.model.RejectReason
import com.samedhrmn.mentesebank.model.Transfer
import com.samedhrmn.mentesebank.model.TransferOrder
import com.samedhrmn.mentesebank.model.TransferStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val CODE_LENGTH = 6

sealed interface CodeNotice {
    data class WrongCode(val attemptsLeft: Int) : CodeNotice
    data object NeverArrived : CodeNotice
    data object CouldNotResend : CodeNotice
}

sealed interface VerifyStage {
    /** Asking the bank where this transfer stands. Nothing can be sent from here. */
    data object Checking : VerifyStage
    data class EnterCode(val expiresAt: Long, val notice: CodeNotice? = null) : VerifyStage
    data object Sending : VerifyStage

    /** Sent, but no answer. The money may or may not have moved, and the screen says exactly that. */
    data class Unknown(val isChecking: Boolean) : VerifyStage
    data class Completed(val reference: String, val at: Long) : VerifyStage

    /** A null [reason] means that the bank has no record of the transfer. */
    data class Failed(val reason: RejectReason?) : VerifyStage
}

/** Whole seconds until [expiresAt], rounded up so that the clock never shows 0:00 while the code works. */
fun secondsLeft(expiresAt: Long, now: Long): Int = ((expiresAt - now).coerceAtLeast(0) + 999).div(1000).toInt()

class TransferVerifyViewModel(
    val id: OperationId,
    private val repository: BankRepository,
    private val clock: Clock,
) : ViewModel() {

    /**
     * Plain memory on purpose. The ViewModel carries it across a fold, but it is never written to
     * saved state, so a one-time code does not end up on disk. After process death it is typed again.
     */
    val code = TextFieldState()

    var stage by mutableStateOf<VerifyStage>(VerifyStage.Checking)
        private set
    var order by mutableStateOf<TransferOrder?>(null)
        private set

    val overview = repository.overview

    private var work: Job? = null

    init {
        // A new ViewModel can mean a new process. Ask first; sending is only possible after the answer.
        work = viewModelScope.launch {
            repository.refresh()
            follow(repository.check(id))
        }
    }

    fun submit() {
        val current = stage as? VerifyStage.EnterCode ?: return
        if (code.text.length != CODE_LENGTH || clock.now() >= current.expiresAt) return
        val typed = code.text.toString()
        stage = VerifyStage.Sending
        run { follow(repository.submit(id, typed)) }
    }

    fun checkNow() {
        if (stage !is VerifyStage.Unknown) return
        stage = VerifyStage.Unknown(isChecking = true)
        run { follow(repository.check(id)) }
    }

    fun resendCode() {
        val current = stage as? VerifyStage.EnterCode ?: return
        stage = VerifyStage.Checking
        run {
            when (val outcome = repository.resendCode(id)) {
                Outcome.Unreachable -> stage = current.copy(notice = CodeNotice.CouldNotResend)
                else -> {
                    code.clearText()
                    follow(outcome)
                }
            }
        }
    }

    private fun run(block: suspend () -> Unit) {
        work?.cancel()
        work = viewModelScope.launch { block() }
    }

    /** Shows [first] and keeps asking until the bank gives an answer that will not change by itself. */
    private suspend fun follow(first: Outcome) {
        var outcome = first
        var unanswered = 0
        while (true) {
            stage = outcome.toStage()
            when {
                outcome is Outcome.Unreachable -> {
                    if (++unanswered > AUTOMATIC_CHECKS) return
                    delay(RETRY_MS)
                    stage = VerifyStage.Unknown(isChecking = true)
                }
                stage is VerifyStage.Sending -> {
                    unanswered = 0
                    delay(POLL_MS)
                }
                else -> return
            }
            outcome = repository.check(id)
        }
    }

    private fun Outcome.toStage(): VerifyStage = when (this) {
        is Outcome.Known -> {
            order = transfer.order
            when (val status = transfer.status) {
                is TransferStatus.AwaitingCode -> VerifyStage.EnterCode(
                    expiresAt = status.codeExpiresAt,
                    notice = CodeNotice.NeverArrived.takeIf { neverArrived },
                )
                TransferStatus.Processing -> VerifyStage.Sending
                is TransferStatus.Completed -> VerifyStage.Completed(status.reference, status.at)
                is TransferStatus.Rejected -> VerifyStage.Failed(status.reason)
            }
        }
        is Outcome.WrongCode -> {
            code.clearText()
            transfer.awaiting(CodeNotice.WrongCode(attemptsLeft))
        }
        is Outcome.CodeExpired -> transfer.awaiting(notice = null)
        Outcome.NoSuchTransfer -> VerifyStage.Failed(reason = null)
        Outcome.Unreachable -> VerifyStage.Unknown(isChecking = false)
    }

    private fun Transfer.awaiting(notice: CodeNotice?): VerifyStage {
        this@TransferVerifyViewModel.order = order
        val expiresAt = (status as? TransferStatus.AwaitingCode)?.codeExpiresAt ?: clock.now()
        return VerifyStage.EnterCode(expiresAt, notice)
    }

    companion object {
        const val AUTOMATIC_CHECKS = 5
        const val RETRY_MS = 2_500L
        const val POLL_MS = 500L
    }
}
