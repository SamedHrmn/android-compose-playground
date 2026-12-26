package com.samedhrmn.mentesebank

import android.app.Application
import android.content.Context
import com.samedhrmn.mentesebank.data.BankRepository
import com.samedhrmn.mentesebank.data.JsonFile
import com.samedhrmn.mentesebank.data.SubmittedTransfers
import com.samedhrmn.mentesebank.model.Clock
import com.samedhrmn.mentesebank.server.FakeBankServer
import com.samedhrmn.mentesebank.server.SimulatedConnection
import kotlinx.serialization.builtins.ListSerializer
import com.samedhrmn.mentesebank.model.OperationId
import java.io.File

class MentesebankApp : Application() {
    /** Replaced by instrumented tests, before the activity starts, to begin from a clean ledger. */
    var container: AppContainer by lazyVar { AppContainer(this) }
}

/** Hand-written wiring. One module and a handful of objects do not need a DI framework. */
class AppContainer(
    context: Context,
    directory: File = context.filesDir,
    val clock: Clock = Clock(System::currentTimeMillis),
) {
    val server = FakeBankServer(
        file = JsonFile(File(directory, "fake-server/ledger.json"), FakeBankServer.Ledger.serializer()),
        clock = clock,
    )
    val connection = SimulatedConnection(server, clock)
    val repository = BankRepository(
        api = connection,
        submitted = SubmittedTransfers(
            JsonFile(File(directory, "submitted-transfers.json"), ListSerializer(OperationId.serializer())),
        ),
    )
}

private fun <T : Any> lazyVar(create: () -> T) = object : kotlin.properties.ReadWriteProperty<Any?, T> {
    private var value: T? = null
    override fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>) =
        value ?: create().also { value = it }

    override fun setValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>, value: T) {
        this.value = value
    }
}
