package com.nanowallet.app.data

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.nanowallet.app.ai.Direction
import com.nanowallet.app.ai.TransactionParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean

data class ProcessingState(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val lastOrigin: Origin? = null,
    val lastError: String? = null,
    val skipped: Int = 0,
)

/** Single source of truth: on-device queue + transactions, and the parsing loop. */
class WalletRepository(context: Context) {
    private val dao = WalletDatabase.get(context).dao()
    private val prefs = context.getSharedPreferences("nanowallet", Context.MODE_PRIVATE)
    private val parser = TransactionParser()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    /** Set by MainActivity: Gemini Nano only runs while the app is in the foreground. */
    val inForeground = AtomicBoolean(false)

    private val _processing = MutableStateFlow(ProcessingState())
    val processing: StateFlow<ProcessingState> = _processing.asStateFlow()

    private val _strictPrivacy = MutableStateFlow(prefs.getBoolean(KEY_STRICT, false))
    val strictPrivacy: StateFlow<Boolean> = _strictPrivacy.asStateFlow()

    val transactions: Flow<List<TransactionEntity>> = dao.transactions()
    val pendingCount: Flow<Int> = dao.pendingCount()

    fun setStrictPrivacy(on: Boolean) {
        prefs.edit { putBoolean(KEY_STRICT, on) }
        _strictPrivacy.value = on
    }

    fun enqueueFromListener(n: PendingNotification) {
        scope.launch {
            dao.enqueue(n)
            if (inForeground.get()) processQueue()
        }
    }

    suspend fun enqueueAll(list: List<PendingNotification>) = list.forEach { dao.enqueue(it) }

    fun processQueueAsync() { scope.launch { processQueue() } }

    suspend fun processQueue() = mutex.withLock {
        val items = dao.pending()
        if (items.isEmpty()) return@withLock
        var state = ProcessingState(running = true, total = items.size)
        _processing.value = state
        for (n in items) {
            val outcome = parser.parse(n, _strictPrivacy.value)
            val p = outcome.parsed
            if (p != null) {
                dao.insert(
                    TransactionEntity(
                        type = if (p.direction == Direction.INCOME) TxType.INCOME else TxType.EXPENSE,
                        amount = p.amount.toDouble(),
                        currency = p.currency,
                        merchant = p.merchant.ifBlank { n.appLabel },
                        category = p.category.name,
                        account = p.account.ifBlank { n.appLabel },
                        bankApp = n.appLabel,
                        timestamp = n.postedAt,
                        origin = outcome.origin,
                        latencyMs = outcome.latencyMs,
                        simulated = n.simulated,
                    ),
                )
            } else {
                state = state.copy(skipped = state.skipped + 1)
            }
            dao.deletePending(n.id)
            state = state.copy(done = state.done + 1, lastOrigin = outcome.origin, lastError = outcome.error ?: state.lastError)
            _processing.value = state
        }
        _processing.value = state.copy(running = false)
        Log.i("NanoWallet.Repo", "Processed ${items.size} notifications, skipped ${state.skipped}")
    }

    /**
     * Manual cash entry ("−" / "+" buttons). Stored in the same table as auto-parsed pushes, so it flows
     * into every total, the donut, category breakdowns and the month insights aggregates. No model call:
     * the user typed it, so there is nothing to parse.
     */
    suspend fun addManual(
        type: TxType,
        amount: Double,
        currency: String,
        category: String,
        note: String,
        timestamp: Long,
    ): Long = dao.insert(
        TransactionEntity(
            type = type,
            amount = amount,
            currency = currency,
            merchant = note.trim(),
            category = category,
            account = CASH_ACCOUNT,
            bankApp = CASH_ACCOUNT,
            timestamp = timestamp,
            origin = Origin.MANUAL,
            latencyMs = 0,
            simulated = false,
        ),
    )

    suspend fun deleteTransaction(id: Long) = dao.deleteTransaction(id)

    suspend fun clearAll() {
        dao.clearTransactions(); dao.clearPending()
        _processing.value = ProcessingState()
    }

    companion object {
        const val CASH_ACCOUNT = "Cash"
        private const val KEY_STRICT = "strict_privacy"
    }
}
