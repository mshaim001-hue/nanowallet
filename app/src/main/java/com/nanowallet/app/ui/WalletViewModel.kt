package com.nanowallet.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nanowallet.app.NanoWalletApp
import com.nanowallet.app.ai.HybridModels
import com.nanowallet.app.ai.Insights
import com.nanowallet.app.ai.InsightsAnalyzer
import com.nanowallet.app.ai.NanoState
import com.nanowallet.app.ai.OnDeviceModelManager
import com.nanowallet.app.data.TransactionEntity
import com.nanowallet.app.data.TxType
import com.nanowallet.app.demo.DemoNotifications
import com.nanowallet.app.notif.BankNotificationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WalletViewModel(app: Application) : AndroidViewModel(app) {
    val repo = NanoWalletApp.repository(app)
    private val analyzer = InsightsAnalyzer()
    private val nano = OnDeviceModelManager(runCatching { HybridModels.parser.onDeviceExtension }.getOrNull())

    val transactions = repo.transactions.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val pendingCount = repo.pendingCount.stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    val processing = repo.processing
    val strictPrivacy = repo.strictPrivacy
    val nanoState: StateFlow<NanoState> = nano.state

    private val _range = MutableStateFlow(PeriodRange())
    val range = _range.asStateFlow()

    private val _listenerEnabled = MutableStateFlow(false)
    val listenerEnabled = _listenerEnabled.asStateFlow()

    private val _insights = MutableStateFlow<Insights?>(null)
    val insights = _insights.asStateFlow()
    private val _analyzing = MutableStateFlow(false)
    val analyzing = _analyzing.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    init {
        viewModelScope.launch { nano.refreshAndDownloadIfNeeded() }
    }

    fun onResume() {
        _listenerEnabled.value = BankNotificationListener.isEnabled(getApplication())
        repo.processQueueAsync() // parse what was collected while the app was closed
        viewModelScope.launch { nano.refreshAndDownloadIfNeeded() }
    }

    fun setMode(mode: PeriodMode) { if (_range.value.mode != mode) { _range.value = PeriodRange(mode); _insights.value = null } }
    fun stepPeriod(delta: Int) {
        val next = _range.value.step(delta)
        if (next != _range.value) { _range.value = next; _insights.value = null }
    }
    fun setStrictPrivacy(on: Boolean) = repo.setStrictPrivacy(on)
    fun dismissMessage() { _message.value = null }

    fun simulate() = viewModelScope.launch {
        val ctx = getApplication<Application>()
        if (DemoNotifications.canPostReal(ctx)) {
            _message.value = "Posting ${DemoNotifications.samples.size} demo bank pushes; the listener picks them up"
            DemoNotifications.postReal(ctx)
        } else {
            _message.value = "Queued ${DemoNotifications.samples.size} demo pushes (grant notification access to post real ones)"
            repo.enqueueAll(DemoNotifications.asPending())
            repo.processQueue()
        }
    }

    /** "−" / "+" buttons: a cash expense or income, stored next to the parsed bank pushes. */
    fun addManual(type: TxType, amount: Double, currency: String, category: String, note: String, timestamp: Long) =
        viewModelScope.launch {
            repo.addManual(type, amount, currency, category, note, timestamp)
            _insights.value = null // totals changed; old insights are stale
            // Jump to the period that contains the entry so the user sees it land on the donut.
            if (!_range.value.contains(timestamp)) _range.value = PeriodRange(_range.value.mode)
        }

    fun delete(tx: TransactionEntity) = viewModelScope.launch {
        repo.deleteTransaction(tx.id); _insights.value = null
        _message.value = "Deleted ${money(tx.amount, tx.currency)}"
    }

    fun clear() = viewModelScope.launch {
        repo.clearAll(); _insights.value = null
    }

    fun analyze() = viewModelScope.launch {
        val range = _range.value
        val summary = Summary.of(transactions.value, range)
        if (summary.count == 0) { _message.value = "No transactions in this period yet"; return@launch }
        _analyzing.value = true
        analyzer.analyze(summary, range.label().lowercase())
            .onSuccess { _insights.value = it }
            .onFailure { _message.value = "Analysis failed: ${it.message ?: it.javaClass.simpleName}" }
        _analyzing.value = false
    }
}
