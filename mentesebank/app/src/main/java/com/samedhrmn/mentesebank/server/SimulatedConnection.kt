package com.samedhrmn.mentesebank.server

import com.samedhrmn.mentesebank.model.Clock
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.model.TransferOrder
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

/** What happens to the next confirmation. Chosen from the demo menu, used once. */
enum class NetworkScenario {
    NORMAL,

    /** The bank needs [SimulatedConnection.SLOW_PROCESSING_MS] to finish. Time to fold the phone. */
    SLOW,

    /** The bank receives the order and the money moves, but the answer is lost on the way back. */
    ANSWER_LOST,

    /** The order never reaches the bank. */
    REQUEST_LOST,

    /** The bank receives the order and declines it. */
    DECLINED,
}

/** The unreliable road between the app and [FakeBankServer]. The server itself never misbehaves. */
class SimulatedConnection(
    private val server: FakeBankServer,
    private val clock: Clock,
    private val latencyMs: Long = 450,
) : BankApi {

    val scenario = MutableStateFlow(NetworkScenario.NORMAL)

    private var offlineUntil = 0L

    override suspend fun overview() = online { server.overview() }

    override suspend fun start(id: OperationId, order: TransferOrder) = online { server.start(id, order) }

    override suspend fun resendCode(id: OperationId) = online { server.resendCode(id) }

    override suspend fun status(id: OperationId) = online { server.status(id) }

    override suspend fun confirm(id: OperationId, code: String): ConfirmResult = online {
        val current = scenario.value
        scenario.value = NetworkScenario.NORMAL
        when (current) {
            NetworkScenario.NORMAL -> server.confirm(id, code, processingMs = latencyMs * 2)
            NetworkScenario.SLOW -> server.confirm(id, code, processingMs = SLOW_PROCESSING_MS)
            NetworkScenario.DECLINED -> server.confirm(id, code, processingMs = latencyMs * 2, decline = true)
            NetworkScenario.ANSWER_LOST -> {
                server.confirm(id, code)
                goOffline()
            }
            NetworkScenario.REQUEST_LOST -> goOffline()
        }
    }

    private fun goOffline(): Nothing {
        offlineUntil = clock.now() + OUTAGE_MS
        throw ConnectionLostException()
    }

    private suspend fun <T> online(call: suspend () -> T): T {
        delay(latencyMs)
        if (clock.now() < offlineUntil) throw ConnectionLostException()
        return call()
    }

    companion object {
        const val OUTAGE_MS = 6_000L
        const val SLOW_PROCESSING_MS = 8_000L
    }
}
