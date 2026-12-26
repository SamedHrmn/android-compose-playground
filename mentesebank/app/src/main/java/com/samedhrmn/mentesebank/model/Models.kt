package com.samedhrmn.mentesebank.model

import kotlinx.serialization.Serializable
import java.util.UUID

/** Epoch milliseconds. Injected everywhere so that tests own the time. */
fun interface Clock {
    fun now(): Long
}

/**
 * The one identity a transfer keeps for its whole life. It is created before the first request
 * leaves the phone, and every retry carries the same value, so the server can recognise it.
 */
@JvmInline
@Serializable
value class OperationId(val value: String) {
    companion object {
        fun new() = OperationId(UUID.randomUUID().toString())
    }
}

enum class AccountKind { EVERYDAY, SAVINGS, HOUSEHOLD }

@Serializable
data class Account(
    val id: String,
    val kind: AccountKind,
    val iban: String,
    val balance: Money,
)

enum class MovementKind { SHOPPING, FOOD, TRAVEL, HEALTH, LEISURE, HOME, SALARY, SAVINGS, TRANSFER }

@Serializable
data class Movement(
    val id: String,
    val accountId: String,
    val title: String,
    val note: String = "",
    /** Negative when money leaves the account. */
    val amount: Money,
    val at: Long,
    val kind: MovementKind = MovementKind.TRANSFER,
)

data class Recipient(val id: String, val name: String, val iban: String) {
    val initials: String get() = name.split(' ').take(2).joinToString("") { it.take(1) }
}

data class Overview(
    val accounts: List<Account>,
    val movements: List<Movement>,
    val recipients: List<Recipient>,
) {
    fun account(id: String) = accounts.firstOrNull { it.id == id }
    fun recipient(id: String?) = recipients.firstOrNull { it.id == id }
    fun movementsOf(accountId: String) = movements.filter { it.accountId == accountId }
}

@Serializable
data class TransferOrder(
    val fromAccountId: String,
    val recipientId: String,
    val amount: Money,
    val note: String,
)

enum class RejectReason { INSUFFICIENT_FUNDS, TOO_MANY_WRONG_CODES, DECLINED_BY_BANK }

/** What the bank knows about a transfer. "Unknown" is absent on purpose: only a client can be unsure. */
sealed interface TransferStatus {
    /** [codeExpiresAt] is a point in time, never a duration, so nothing on the phone can restart it. */
    data class AwaitingCode(val codeExpiresAt: Long) : TransferStatus
    data object Processing : TransferStatus
    data class Completed(val reference: String, val at: Long) : TransferStatus
    data class Rejected(val reason: RejectReason) : TransferStatus
}

data class Transfer(val id: OperationId, val order: TransferOrder, val status: TransferStatus)
