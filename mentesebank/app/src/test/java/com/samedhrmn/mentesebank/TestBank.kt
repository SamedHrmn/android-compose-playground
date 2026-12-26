package com.samedhrmn.mentesebank

import com.samedhrmn.mentesebank.data.BankRepository
import com.samedhrmn.mentesebank.data.JsonFile
import com.samedhrmn.mentesebank.data.SubmittedTransfers
import com.samedhrmn.mentesebank.model.Clock
import com.samedhrmn.mentesebank.model.Money
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.model.TransferOrder
import com.samedhrmn.mentesebank.server.BankApi
import com.samedhrmn.mentesebank.server.ConfirmResult
import com.samedhrmn.mentesebank.server.DemoData
import com.samedhrmn.mentesebank.server.FakeBankServer
import com.samedhrmn.mentesebank.server.SimulatedConnection
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/**
 * The real server, connection and repository on virtual time. The files in [directory] play the
 * role of the disk: a second TestBank on the same directory is the app after its process died.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TestBank(private val scope: TestScope, directory: File, latencyMs: Long = 100) {
    val clock = Clock { scope.currentTime }
    private val dispatcher = StandardTestDispatcher(scope.testScheduler)

    val server = FakeBankServer(
        file = JsonFile(File(directory, "ledger.json"), FakeBankServer.Ledger.serializer()),
        clock = clock,
        dispatcher = dispatcher,
        newCode = { CODE },
    )
    val connection = SimulatedConnection(server, clock, latencyMs)
    val calls = mutableListOf<String>()
    private val api = object : BankApi by connection {
        override suspend fun confirm(id: OperationId, code: String): ConfirmResult {
            calls += "confirm"
            return connection.confirm(id, code)
        }

        override suspend fun status(id: OperationId) = connection.status(id).also { calls += "status" }
    }
    val submitted = SubmittedTransfers(
        JsonFile(File(directory, "submitted.json"), ListSerializer(OperationId.serializer())),
        dispatcher,
    )
    val repository = BankRepository(api, submitted)

    suspend fun balance(): Money = server.overview().account(DemoData.EVERYDAY)!!.balance

    /** How many times the money really left the account. */
    suspend fun payments(): Int = server.overview().movementsOf(DemoData.EVERYDAY).count { !it.id.startsWith("seed") }

    companion object {
        const val CODE = "246810"
        const val WRONG_CODE = "111111"
        val order = TransferOrder(DemoData.EVERYDAY, "defne", Money(1_250_50), "Kira")
    }
}
