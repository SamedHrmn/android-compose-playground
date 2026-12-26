package com.samedhrmn.mentesebank

import com.samedhrmn.mentesebank.TestBank.Companion.CODE
import com.samedhrmn.mentesebank.TestBank.Companion.WRONG_CODE
import com.samedhrmn.mentesebank.TestBank.Companion.order
import com.samedhrmn.mentesebank.data.Outcome
import com.samedhrmn.mentesebank.model.Money
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.model.RejectReason
import com.samedhrmn.mentesebank.model.TransferStatus
import com.samedhrmn.mentesebank.server.ConfirmResult
import com.samedhrmn.mentesebank.server.NetworkScenario
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Behaviour 3: the money is sent once, whatever happens to the phone or the connection. */
class NoDoublePaymentTest {
    @get:Rule
    val disk = TemporaryFolder()

    private val id = OperationId("0f8fad5b-d9cb-469f-a165-70867728950e")

    @Test
    fun `server gives the first result again when a confirmation is repeated`() = runTest {
        val bank = TestBank(this, disk.root)
        val before = bank.balance()
        bank.server.start(id, order)

        val first = bank.server.confirm(id, CODE)
        delay(60_000)
        val second = bank.server.confirm(id, CODE)

        assertTrue((first as ConfirmResult.Known).transfer.status is TransferStatus.Completed)
        assertEquals(first, second)
        assertEquals(before - order.amount, bank.balance())
        assertEquals(1, bank.payments())
    }

    @Test
    fun `server moves the money once for simultaneous confirmations`() = runTest {
        val bank = TestBank(this, disk.root)
        val before = bank.balance()
        bank.server.start(id, order)

        List(20) { async { bank.server.confirm(id, CODE, processingMs = 500) } }.awaitAll()
        delay(1_000)

        assertEquals(1, bank.payments())
        assertEquals(before - order.amount, bank.balance())
    }

    @Test
    fun `lost answer is reported as unknown and then resolved by asking, not by sending`() = runTest {
        val bank = TestBank(this, disk.root)
        bank.repository.start(id, order)
        bank.connection.scenario.value = NetworkScenario.ANSWER_LOST

        assertEquals(Outcome.Unreachable, bank.repository.submit(id, CODE))
        assertTrue(id in bank.submitted)
        delay(10_000)
        val outcome = bank.repository.submit(id, CODE)

        assertTrue((outcome as Outcome.Known).transfer.status is TransferStatus.Completed)
        assertEquals(listOf("confirm", "status"), bank.calls)
        assertEquals(1, bank.payments())
        assertFalse(id in bank.submitted)
    }

    @Test
    fun `lost request is recognised and can be sent again with the same id`() = runTest {
        val bank = TestBank(this, disk.root)
        bank.repository.start(id, order)
        bank.connection.scenario.value = NetworkScenario.REQUEST_LOST

        assertEquals(Outcome.Unreachable, bank.repository.submit(id, CODE))
        delay(10_000)
        val status = bank.repository.check(id) as Outcome.Known
        assertTrue(status.neverArrived)
        assertEquals(0, bank.payments())

        bank.repository.submit(id, CODE)
        delay(1_000)
        assertEquals(1, bank.payments())
    }

    @Test
    fun `id survives process death and the new process asks before it sends`() = runTest {
        val before = TestBank(this, disk.root)
        before.repository.start(id, order)
        before.connection.scenario.value = NetworkScenario.ANSWER_LOST
        before.repository.submit(id, CODE)

        val after = TestBank(this, disk.root)
        assertEquals(listOf(id), after.submitted.current())
        val outcome = after.repository.submit(id, CODE)

        assertTrue((outcome as Outcome.Known).transfer.status is TransferStatus.Completed)
        assertEquals(listOf("status"), after.calls)
        assertEquals(1, after.payments())
    }

    @Test
    fun `starting again with the same id keeps the same transfer`() = runTest {
        val bank = TestBank(this, disk.root)
        val first = bank.server.start(id, order)
        delay(30_000)
        assertEquals(first, bank.server.start(id, order))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `an id cannot be reused for a different order`() = runTest {
        val bank = TestBank(this, disk.root)
        bank.server.start(id, order)
        bank.server.start(id, order.copy(amount = Money(1)))
    }

    @Test
    fun `third wrong code cancels the transfer`() = runTest {
        val bank = TestBank(this, disk.root)
        bank.repository.start(id, order)

        assertEquals(2, (bank.repository.submit(id, WRONG_CODE) as Outcome.WrongCode).attemptsLeft)
        assertEquals(1, (bank.repository.submit(id, WRONG_CODE) as Outcome.WrongCode).attemptsLeft)
        val last = bank.repository.submit(id, WRONG_CODE) as Outcome.Known

        assertEquals(TransferStatus.Rejected(RejectReason.TOO_MANY_WRONG_CODES), last.transfer.status)
        bank.repository.submit(id, CODE)
        assertEquals(0, bank.payments())
    }
}
