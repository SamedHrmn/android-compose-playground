package com.samedhrmn.mentesebank

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.samedhrmn.mentesebank.TestBank.Companion.CODE
import com.samedhrmn.mentesebank.TestBank.Companion.order
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.model.RejectReason
import com.samedhrmn.mentesebank.server.NetworkScenario
import com.samedhrmn.mentesebank.ui.transfer.CodeNotice
import com.samedhrmn.mentesebank.ui.transfer.TransferVerifyViewModel
import com.samedhrmn.mentesebank.ui.transfer.VerifyStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class TransferVerifyViewModelTest {
    @get:Rule
    val disk = TemporaryFolder()

    private val main = StandardTestDispatcher()
    private val id = OperationId("16fd2706-8baf-433b-82eb-8c7fada847da")

    @Before
    fun setUp() = Dispatchers.setMain(main)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `tapping send twice confirms once`() = runTest(main) {
        val bank = startedBank()
        val screen = screen(bank).withCode()

        screen.submit()
        screen.submit()
        advanceUntilIdle()

        assertTrue(screen.stage is VerifyStage.Completed)
        assertEquals(1, bank.calls.count { it == "confirm" })
        assertEquals(1, bank.payments())
    }

    @Test
    fun `lost answer shows unknown, then finds the result without sending again`() = runTest(main) {
        val bank = startedBank()
        val screen = screen(bank).withCode()
        bank.connection.scenario.value = NetworkScenario.ANSWER_LOST

        screen.submit()
        advanceTimeBy(1_000)
        assertTrue(screen.stage is VerifyStage.Unknown)
        advanceUntilIdle()

        assertTrue(screen.stage is VerifyStage.Completed)
        assertEquals(1, bank.calls.count { it == "confirm" })
        assertEquals(1, bank.payments())
    }

    @Test
    fun `lost request returns to the code with the same deadline and says no money moved`() = runTest(main) {
        val bank = startedBank()
        val screen = screen(bank).withCode()
        val deadline = (screen.stage as VerifyStage.EnterCode).expiresAt
        bank.connection.scenario.value = NetworkScenario.REQUEST_LOST

        screen.submit()
        advanceUntilIdle()

        assertEquals(VerifyStage.EnterCode(deadline, CodeNotice.NeverArrived), screen.stage)
        assertEquals(0, bank.payments())
    }

    @Test
    fun `new process continues a transfer that is still being processed`() = runTest(main) {
        val before = startedBank()
        before.connection.scenario.value = NetworkScenario.SLOW
        before.repository.submit(id, CODE)

        val after = TestBank(this, disk.root)
        val screen = TransferVerifyViewModel(id, after.repository, after.clock)
        assertEquals(VerifyStage.Checking, screen.stage)
        advanceTimeBy(1_000)
        assertEquals(VerifyStage.Sending, screen.stage)
        advanceUntilIdle()

        assertTrue(screen.stage is VerifyStage.Completed)
        assertTrue("confirm" !in after.calls)
        assertEquals(1, after.payments())
    }

    @Test
    fun `new process does not know the code`() = runTest(main) {
        screen(startedBank()).withCode()
        assertEquals("", screen(TestBank(this, disk.root)).code.text.toString())
    }

    @Test
    fun `declined transfer leaves the balance alone`() = runTest(main) {
        val bank = startedBank()
        val before = bank.balance()
        val screen = screen(bank).withCode()
        bank.connection.scenario.value = NetworkScenario.DECLINED

        screen.submit()
        advanceUntilIdle()

        assertEquals(VerifyStage.Failed(RejectReason.DECLINED_BY_BANK), screen.stage)
        assertEquals(before, bank.balance())
    }

    private suspend fun TestScope.startedBank() = TestBank(this, disk.root).also { it.repository.start(id, order) }

    private fun TestScope.screen(bank: TestBank) =
        TransferVerifyViewModel(id, bank.repository, bank.clock).also { advanceUntilIdle() }

    private fun TransferVerifyViewModel.withCode() = apply { code.setTextAndPlaceCursorAtEnd(CODE) }
}
