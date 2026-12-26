package com.samedhrmn.mentesebank.data

import com.samedhrmn.mentesebank.model.OperationId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Transfers that left the phone and whose outcome the phone has not seen yet.
 *
 * An id is written here *before* the request is sent. Saved instance state is not enough for this:
 * it is lost when the user swipes the app away, and that is a likely reaction to a frozen payment.
 */
class SubmittedTransfers(
    private val file: JsonFile<List<OperationId>>,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()
    private val state = MutableStateFlow<List<OperationId>?>(null)

    val unresolved: Flow<List<OperationId>> = state.onStart { current() }.filterNotNull()

    suspend fun current(): List<OperationId> = update { it }

    suspend operator fun contains(id: OperationId) = id in current()

    suspend fun add(id: OperationId) {
        update { if (id in it) it else it + id }
    }

    suspend fun remove(id: OperationId) {
        update { it - id }
    }

    private suspend fun update(change: (List<OperationId>) -> List<OperationId>): List<OperationId> =
        withContext(NonCancellable + dispatcher) {
            mutex.withLock {
                val before = state.value ?: file.read().orEmpty()
                val after = change(before)
                if (after != before) file.write(after)
                state.value = after
                after
            }
        }
}
