package com.samedhrmn.mentesebank

import com.samedhrmn.mentesebank.TestBank.Companion.CODE
import com.samedhrmn.mentesebank.TestBank.Companion.order
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.model.TransferStatus
import com.samedhrmn.mentesebank.server.ConfirmResult
import com.samedhrmn.mentesebank.server.FakeBankServer.Companion.CODE_LIFETIME_MS
import com.samedhrmn.mentesebank.ui.transfer.secondsLeft
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Behaviour 2: the deadline is a point in time, so nothing on the phone can restart it. */
@OptIn(ExperimentalCoroutinesApi::class)
class CodeExpiryTest {
    @get:Rule
    val disk = TemporaryFolder()

    private val id = OperationId("7c9e6679-7425-40de-944b-e07fc1f90ae7")

    @Test
    fun `seconds left depend only on the deadline and the clock`() {
        assertEquals(120, secondsLeft(expiresAt = 120_000, now = 0))
        assertEquals(120, secondsLeft(expiresAt = 120_000, now = 1))
        assertEquals(1, secondsLeft(expiresAt = 120_000, now = 119_999))
        assertEquals(0, secondsLeft(expiresAt = 120_000, now = 120_000))
        assertEquals(0, secondsLeft(expiresAt = 120_000, now = 500_000))
    }

    @Test
    fun `asking again, even from a new process, returns the original deadline`() = runTest {
        TestBank(this, disk.root).server.start(id, order)
        delay(45_000)
        val status = TestBank(this, disk.root).server.status(id)!!.status

        assertEquals(TransferStatus.AwaitingCode(CODE_LIFETIME_MS), status)
        assertEquals(75, secondsLeft((status as TransferStatus.AwaitingCode).codeExpiresAt, testScheduler.currentTime))
    }

    @Test
    fun `a right code is refused once it has expired`() = runTest {
        val bank = TestBank(this, disk.root)
        bank.server.start(id, order)
        delay(CODE_LIFETIME_MS)

        assertTrue(bank.server.confirm(id, CODE) is ConfirmResult.CodeExpired)
        assertEquals(0, bank.payments())

        bank.server.resendCode(id)
        assertTrue(bank.server.confirm(id, CODE) is ConfirmResult.Known)
        assertEquals(1, bank.payments())
    }
}
