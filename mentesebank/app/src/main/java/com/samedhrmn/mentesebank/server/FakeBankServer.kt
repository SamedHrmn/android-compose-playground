package com.samedhrmn.mentesebank.server

import com.samedhrmn.mentesebank.data.JsonFile
import com.samedhrmn.mentesebank.model.Account
import com.samedhrmn.mentesebank.model.Clock
import com.samedhrmn.mentesebank.model.Money
import com.samedhrmn.mentesebank.model.Movement
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.model.Overview
import com.samedhrmn.mentesebank.model.RejectReason
import com.samedhrmn.mentesebank.model.Transfer
import com.samedhrmn.mentesebank.model.TransferOrder
import com.samedhrmn.mentesebank.model.TransferStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlin.random.Random

/**
 * Stands in for the bank's backend, inside the app's own process.
 *
 * In a real system the "at most once" rule lives on the server, next to the ledger, because a client
 * can be killed, duplicated or tampered with. This class plays that part. It keeps its ledger in a
 * file and derives progress from timestamps, so it carries on "running" while the app is dead, the
 * way a real server would.
 */
class FakeBankServer(
    private val file: JsonFile<Ledger>,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val newCode: () -> String = { Random.nextInt(100_000, 1_000_000).toString() },
) {
    @Serializable
    data class Ledger(
        val accounts: List<Account>,
        val movements: List<Movement>,
        val operations: Map<String, Operation> = emptyMap(),
    )

    enum class Phase { AWAITING_CODE, PROCESSING, COMPLETED, REJECTED }

    @Serializable
    data class Operation(
        val order: TransferOrder,
        val code: String,
        val codeExpiresAt: Long,
        val attemptsLeft: Int = MAX_ATTEMPTS,
        val phase: Phase = Phase.AWAITING_CODE,
        val settlesAt: Long = 0,
        val declineOnSettle: Boolean = false,
        val rejectReason: RejectReason? = null,
    )

    data class Sms(val id: OperationId, val code: String)

    private val mutex = Mutex()
    private var cached: Ledger? = null

    private val _lastSms = MutableStateFlow<Sms?>(null)

    /** The phone's "inbox". Shown on screen because no real SMS is sent. */
    val lastSms: StateFlow<Sms?> = _lastSms.asStateFlow()

    suspend fun overview(): Overview = transaction { ledger ->
        ledger to Overview(
            accounts = ledger.accounts,
            movements = ledger.movements.sortedByDescending { it.at },
            recipients = DemoData.recipients,
        )
    }

    suspend fun start(id: OperationId, order: TransferOrder): StartResult = transaction { ledger ->
        val existing = ledger.operations[id.value]
        when {
            existing != null -> {
                // Same id, same content: a retry. Same id, other content: a client bug worth hearing about.
                require(existing.order == order) { "Operation id reused for a different order" }
                announce(id, existing)
                ledger to StartResult.Started(existing.toTransfer(id))
            }

            order.amount <= Money.Zero || !ledger.canPay(order) ->
                ledger to StartResult.Refused(RejectReason.INSUFFICIENT_FUNDS)

            else -> {
                val operation = Operation(order, newCode(), clock.now() + CODE_LIFETIME_MS)
                announce(id, operation)
                ledger.with(id, operation) to StartResult.Started(operation.toTransfer(id))
            }
        }
    }

    suspend fun confirm(
        id: OperationId,
        code: String,
        processingMs: Long = 0,
        decline: Boolean = false,
    ): ConfirmResult = transaction { ledger ->
        val operation = ledger.operations[id.value]
        when {
            operation == null -> ledger to ConfirmResult.NoSuchTransfer

            // The heart of the demo: a transfer that is already moving or done is reported, not repeated.
            operation.phase != Phase.AWAITING_CODE ->
                ledger to ConfirmResult.Known(operation.toTransfer(id))

            clock.now() >= operation.codeExpiresAt ->
                ledger to ConfirmResult.CodeExpired(operation.toTransfer(id))

            code != operation.code -> {
                val left = operation.attemptsLeft - 1
                if (left > 0) {
                    val next = operation.copy(attemptsLeft = left)
                    ledger.with(id, next) to ConfirmResult.WrongCode(left, next.toTransfer(id))
                } else {
                    val next = operation.copy(
                        attemptsLeft = 0,
                        phase = Phase.REJECTED,
                        rejectReason = RejectReason.TOO_MANY_WRONG_CODES,
                    )
                    ledger.with(id, next) to ConfirmResult.Known(next.toTransfer(id))
                }
            }

            else -> {
                val accepted = operation.copy(
                    phase = Phase.PROCESSING,
                    settlesAt = clock.now() + processingMs,
                    declineOnSettle = decline,
                )
                val next = ledger.with(id, accepted).settled(clock.now())
                next to ConfirmResult.Known(next.operations.getValue(id.value).toTransfer(id))
            }
        }
    }

    suspend fun resendCode(id: OperationId): Transfer? = transaction { ledger ->
        val operation = ledger.operations[id.value]
        if (operation == null || operation.phase != Phase.AWAITING_CODE) {
            ledger to operation?.toTransfer(id)
        } else {
            // Wrong attempts are not forgiven, otherwise "resend" would allow endless guessing.
            val next = operation.copy(code = newCode(), codeExpiresAt = clock.now() + CODE_LIFETIME_MS)
            announce(id, next)
            ledger.with(id, next) to next.toTransfer(id)
        }
    }

    suspend fun status(id: OperationId): Transfer? = transaction { ledger ->
        val operation = ledger.operations[id.value]
        if (operation?.phase == Phase.AWAITING_CODE) announce(id, operation)
        ledger to operation?.toTransfer(id)
    }

    /** Reads, changes and stores the ledger as one step that a leaving client cannot interrupt. */
    private suspend fun <R> transaction(block: (Ledger) -> Pair<Ledger, R>): R =
        withContext(NonCancellable + dispatcher) {
            mutex.withLock {
                val stored = cached ?: file.read()
                val (next, result) = block((stored ?: DemoData.ledger(clock.now())).settled(clock.now()))
                if (next != stored) file.write(next)
                cached = next
                result
            }
        }

    private fun announce(id: OperationId, operation: Operation) {
        _lastSms.value = Sms(id, operation.code)
    }

    private fun Ledger.with(id: OperationId, operation: Operation) =
        copy(operations = operations + (id.value to operation))

    private fun Ledger.canPay(order: TransferOrder) =
        accounts.any { it.id == order.fromAccountId && it.balance >= order.amount }

    /** Finishes every accepted transfer whose time has come. This is the only place money moves. */
    private fun Ledger.settled(now: Long): Ledger = operations.entries
        .filter { (_, operation) -> operation.phase == Phase.PROCESSING && operation.settlesAt <= now }
        .fold(this) { ledger, (id, operation) -> ledger.settle(id, operation) }

    private fun Ledger.settle(id: String, operation: Operation): Ledger {
        val order = operation.order
        val reason = when {
            operation.declineOnSettle -> RejectReason.DECLINED_BY_BANK
            !canPay(order) -> RejectReason.INSUFFICIENT_FUNDS
            else -> null
        }
        if (reason != null) {
            val rejected = operation.copy(phase = Phase.REJECTED, rejectReason = reason)
            return copy(operations = operations + (id to rejected))
        }
        return copy(
            accounts = accounts.map {
                if (it.id == order.fromAccountId) it.copy(balance = it.balance - order.amount) else it
            },
            movements = movements + Movement(
                id = id,
                accountId = order.fromAccountId,
                title = DemoData.recipients.first { it.id == order.recipientId }.name,
                note = order.note,
                amount = -order.amount,
                at = operation.settlesAt,
            ),
            operations = operations + (id to operation.copy(phase = Phase.COMPLETED)),
        )
    }

    private fun Operation.toTransfer(id: OperationId) = Transfer(
        id = id,
        order = order,
        status = when (phase) {
            Phase.AWAITING_CODE -> TransferStatus.AwaitingCode(codeExpiresAt)
            Phase.PROCESSING -> TransferStatus.Processing
            Phase.COMPLETED -> TransferStatus.Completed(
                reference = "MB-" + id.value.take(8).uppercase(),
                at = settlesAt,
            )
            Phase.REJECTED -> TransferStatus.Rejected(rejectReason ?: RejectReason.DECLINED_BY_BANK)
        },
    )

    companion object {
        const val CODE_LIFETIME_MS = 120_000L
        const val MAX_ATTEMPTS = 3
    }
}
