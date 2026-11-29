package com.nanowallet.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nanowallet.app.ai.Insights
import com.nanowallet.app.ai.NanoState
import com.nanowallet.app.data.Origin
import com.nanowallet.app.data.ProcessingState
import com.nanowallet.app.data.TransactionEntity
import com.nanowallet.app.data.TxType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun WalletScreen(vm: WalletViewModel, requestPostNotifications: () -> Unit) {
    val txs by vm.transactions.collectAsStateWithLifecycle()
    val range by vm.range.collectAsStateWithLifecycle()
    // null = main screen, EXPENSE / INCOME = manual cash entry screen.
    var entry by rememberSaveable { mutableStateOf<TxType?>(null) }
    val summary = remember(txs, range) { Summary.of(txs, range) }

    AnimatedContent(
        targetState = entry,
        transitionSpec = {
            if (targetState != null) {
                (slideInVertically(tween(220)) { it / 6 } + fadeIn(tween(220))) togetherWith fadeOut(tween(120))
            } else {
                fadeIn(tween(180)) togetherWith (slideOutVertically(tween(200)) { it / 6 } + fadeOut(tween(160)))
            }
        },
        label = "entry",
    ) { target ->
        if (target == null) {
            MainScreen(vm, txs, range, summary, requestPostNotifications, onAdd = { entry = it })
        } else {
            EntryScreen(
                type = target,
                defaultCurrency = summary.mainCurrency,
                onSave = { amount, currency, category, note, ts ->
                    vm.addManual(target, amount, currency, category, note, ts)
                    entry = null
                },
                onClose = { entry = null },
            )
        }
    }
}

@Composable
private fun MainScreen(
    vm: WalletViewModel,
    txs: List<TransactionEntity>,
    range: PeriodRange,
    summary: Summary,
    requestPostNotifications: () -> Unit,
    onAdd: (TxType) -> Unit,
) {
    val pending by vm.pendingCount.collectAsStateWithLifecycle()
    val processing by vm.processing.collectAsStateWithLifecycle()
    val strict by vm.strictPrivacy.collectAsStateWithLifecycle()
    val nano by vm.nanoState.collectAsStateWithLifecycle()
    val listenerOn by vm.listenerEnabled.collectAsStateWithLifecycle()
    val insights by vm.insights.collectAsStateWithLifecycle()
    val analyzing by vm.analyzing.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var showIncome by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var toDelete by remember { mutableStateOf<TransactionEntity?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.dismissMessage() }
    }

    val balance = remember(txs, summary.mainCurrency) { Summary.balance(txs, summary.mainCurrency) }
    val slices = if (showIncome) summary.incomeSlices else summary.expenseSlices
    val grantAccess = {
        requestPostNotifications()
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    Scaffold(
        topBar = {
            Header(
                range = range,
                listenerOn = listenerOn,
                onMode = vm::setMode,
                onStep = vm::stepPeriod,
                onSimulate = vm::simulate,
                onGrant = grantAccess,
                onClear = { confirmClear = true },
            )
        },
        bottomBar = { AddBar(onExpense = { onAdd(TxType.EXPENSE) }, onIncome = { onAdd(TxType.INCOME) }) },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "chart") {
                ChartCard(
                    range = range,
                    summary = summary,
                    slices = slices,
                    balance = balance,
                    showIncome = showIncome,
                    onToggle = { showIncome = it; expanded = null },
                    onSwipe = vm::stepPeriod,
                    onSimulate = vm::simulate,
                )
            }
            if (processing.running || pending > 0 || processing.lastError != null) item(key = "processing") {
                ProcessingCard(processing, pending)
            }
            if (slices.isNotEmpty()) {
                item(key = "cats-title") {
                    Text(
                        if (showIncome) "Income by category" else "Spending by category",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                    )
                }
                item(key = "cats") {
                    SectionCard(padding = 0.dp) {
                        slices.forEachIndexed { i, s ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 64.dp))
                            CategoryRow(
                                slice = s,
                                currency = summary.mainCurrency,
                                income = showIncome,
                                open = expanded == s.key,
                                onClick = { expanded = if (expanded == s.key) null else s.key },
                                onLongPressTx = { toDelete = it },
                            )
                        }
                    }
                }
            }
            item(key = "insights") { InsightsCard(range, insights, analyzing, onAnalyze = vm::analyze) }
            item(key = "privacy") { PrivacyCard(nano, strict, summary.originCounts, onToggle = vm::setStrictPrivacy) }
            if (!listenerOn) item(key = "onboarding") { OnboardingCard(onGrant = grantAccess) }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    toDelete?.let { t ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete this record?") },
            text = { Text("${titleOf(t)} · ${(if (t.type == TxType.EXPENSE) "−" else "+") + money(t.amount, t.currency)}") },
            confirmButton = { TextButton(onClick = { vm.delete(t); toDelete = null }) { Text("Delete", color = Expense) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all data?") },
            text = { Text("Removes every transaction and queued notification from this phone.") },
            confirmButton = { TextButton(onClick = { vm.clear(); confirmClear = false }) { Text("Clear", color = Expense) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

// ---------- Header: title, actions, period tabs ----------

@Composable
private fun Header(
    range: PeriodRange,
    listenerOn: Boolean,
    onMode: (PeriodMode) -> Unit,
    onStep: (Int) -> Unit,
    onSimulate: () -> Unit,
    onGrant: () -> Unit,
    onClear: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(headerColor()).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("NanoWallet", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = onSimulate) { Icon(Icons.Filled.NotificationsActive, "Simulate bank pushes", tint = Color.White) }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More", tint = Color.White) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Simulate 16 bank pushes") },
                        leadingIcon = { Icon(Icons.Filled.NotificationsActive, null) },
                        onClick = { menu = false; onSimulate() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (listenerOn) "Notification access: on" else "Grant notification access") },
                        leadingIcon = { Icon(Icons.Filled.Lock, null) },
                        onClick = { menu = false; onGrant() },
                    )
                    DropdownMenuItem(
                        text = { Text("Clear all data") },
                        leadingIcon = { Icon(Icons.Filled.DeleteSweep, null) },
                        onClick = { menu = false; onClear() },
                    )
                }
            }
        }
        // Period mode tabs.
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            PeriodMode.entries.forEach { m ->
                val on = m == range.mode
                Text(
                    m.label,
                    color = if (on) Color.White else Color.White.copy(alpha = 0.65f),
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(50))
                        .background(if (on) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable { onMode(m) }.padding(vertical = 6.dp),
                )
            }
        }
        // ‹ November › stepper.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val stepEnabled = range.mode != PeriodMode.ALL
            IconButton(onClick = { onStep(-1) }, enabled = stepEnabled) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous", tint = Color.White.copy(alpha = if (stepEnabled) 1f else 0.3f))
            }
            Text(
                range.label(),
                color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onStep(1) }, enabled = range.canGoForward) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", tint = Color.White.copy(alpha = if (range.canGoForward) 1f else 0.3f))
            }
        }
    }
}

// ---------- Donut card ----------

@Composable
private fun ChartCard(
    range: PeriodRange,
    summary: Summary,
    slices: List<CategorySlice>,
    balance: Double,
    showIncome: Boolean,
    onToggle: (Boolean) -> Unit,
    onSwipe: (Int) -> Unit,
    onSimulate: () -> Unit,
) {
    val cur = summary.mainCurrency
    SectionCard(
        modifier = Modifier.pointerInput(Unit) {
            // Swipe the chart left/right to move between periods.
            var dx = 0f
            detectHorizontalDragGestures(
                onDragStart = { dx = 0f },
                onDragEnd = { if (abs(dx) > 120f) onSwipe(if (dx < 0) 1 else -1) },
                onHorizontalDrag = { _, d -> dx += d },
            )
        },
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Balance", color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 13.sp)
                Spacer(Modifier.width(6.dp))
                Text(
                    signed(balance, cur),
                    color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
        DonutChart(slices, animationKey = Triple(range, summary.mainCurrency, showIncome), modifier = Modifier.padding(horizontal = 4.dp)) {
            if (summary.count == 0) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No records", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    TextButton(onClick = onSimulate) { Text("Run demo") }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        money(summary.main.income, cur).let { "+$it" },
                        color = Income, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    )
                    Text(
                        "−" + money(summary.main.expense, cur),
                        color = Expense, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider(Modifier.width(56.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        signed(summary.main.net, cur),
                        color = MaterialTheme.colorScheme.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text("net", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        }
        // Expenses / Income switch for the ring + list.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant).padding(3.dp),
        ) {
            Segment("Expenses", money(summary.main.expense, cur), !showIncome, Expense, Modifier.weight(1f)) { onToggle(false) }
            Segment("Income", money(summary.main.income, cur), showIncome, Income, Modifier.weight(1f)) { onToggle(true) }
        }
        val others = summary.byCurrency.filterKeys { it != cur }
        if (others.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Also: " + others.entries.joinToString(" · ") { (c, t) ->
                    listOfNotNull(
                        if (t.expense > 0) "−${money(t.expense, c)}" else null,
                        if (t.income > 0) "+${money(t.income, c)}" else null,
                    ).joinToString(" ")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Segment(label: String, value: String, on: Boolean, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(50))
            .background(if (on) MaterialTheme.colorScheme.surface else Color.Transparent)
            .clickable(onClick = onClick).padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) color else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

// ---------- Category list ----------

@Composable
private fun CategoryRow(
    slice: CategorySlice,
    currency: String,
    income: Boolean,
    open: Boolean,
    onClick: () -> Unit,
    onLongPressTx: (TransactionEntity) -> Unit,
) {
    val info = Categories.of(slice.key)
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(info.color), contentAlignment = Alignment.Center) {
                Icon(info.icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(info.label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    "${slice.txs.size} ${if (slice.txs.size == 1) "record" else "records"} · ${(slice.share * 100).let { if (it < 1f) "<1" else "%.0f".format(Locale.US, it) }}%",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                money(slice.amount, currency),
                fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                color = if (income) Income else MaterialTheme.colorScheme.onSurface,
            )
            Icon(
                if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp).size(20.dp),
            )
        }
        AnimatedVisibility(open, enter = expandVertically(tween(180)), exit = shrinkVertically(tween(150))) {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                slice.txs.forEach { TxLine(it, onLongPress = { onLongPressTx(it) }) }
                Text(
                    "Long-press a record to delete it",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 64.dp, bottom = 8.dp, top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun TxLine(t: TransactionEntity, onLongPress: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pointerInput(t.id) { detectTapGestures(onLongPress = { onLongPress() }) }
            .padding(start = 64.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titleOf(t), fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${dateFmt.format(Date(t.timestamp))} · ${t.account}",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                (if (t.type == TxType.EXPENSE) "−" else "+") + money(t.amount, t.currency),
                color = if (t.type == TxType.EXPENSE) Expense else Income,
                fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            )
            Spacer(Modifier.height(3.dp))
            OriginBadge(t.origin, latencyMs = t.latencyMs.takeIf { t.origin != Origin.MANUAL })
        }
    }
}

private fun titleOf(t: TransactionEntity): String = when {
    t.merchant.isNotBlank() -> t.merchant
    t.origin == Origin.MANUAL -> Categories.of(t.category).label
    else -> t.bankApp
}

// ---------- AI cards ----------

@Composable
private fun ProcessingCard(processing: ProcessingState, pending: Int) {
    SectionCard {
        if (processing.running || pending > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (processing.running) "Reading bank pushes ${processing.done}/${processing.total}…" else "$pending notifications queued",
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                )
                processing.lastOrigin?.let { OriginBadge(it) }
            }
            if (processing.running && processing.total > 0) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { processing.done.toFloat() / processing.total }, modifier = Modifier.fillMaxWidth())
            }
        }
        processing.lastError?.let { err ->
            if (!processing.running) {
                Text(
                    "Cloud model unreachable, parsed with local rules (${err.substringBefore('.').take(70)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = RulesColor,
                )
            }
        }
    }
}

@Composable
private fun InsightsCard(range: PeriodRange, insights: Insights?, analyzing: Boolean, onAnalyze: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("AI insights · ${range.label()}", fontWeight = FontWeight.SemiBold)
                Text(
                    "Gemini reads only totals, never your notifications",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            insights?.let { OriginBadge(it.origin) }
        }
        if (insights != null) {
            Spacer(Modifier.height(10.dp))
            Text(insights.text, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "Only aggregated totals were sent · ${insights.latencyMs} ms",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        val label = if (range.mode == PeriodMode.MONTH) "Analyze month" else "Analyze ${range.label().lowercase()}"
        if (insights == null) {
            Button(onClick = onAnalyze, enabled = !analyzing, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                AnalyzeLabel(label, analyzing)
            }
        } else {
            OutlinedButton(onClick = onAnalyze, enabled = !analyzing, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                AnalyzeLabel("Refresh", analyzing)
            }
        }
    }
}

@Composable
private fun AnalyzeLabel(label: String, analyzing: Boolean) {
    if (analyzing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
    else Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp))
    Spacer(Modifier.width(8.dp))
    Text(if (analyzing) "Analyzing…" else label)
}

@Composable
private fun PrivacyCard(nano: NanoState, strict: Boolean, originCounts: Map<Origin, Int>, onToggle: (Boolean) -> Unit) {
    SectionCard {
        val (label, color) = when (nano) {
            NanoState.Available -> "Gemini Nano ready · on-device" to NanoColor
            NanoState.Checking -> "Checking Gemini Nano…" to MaterialTheme.colorScheme.onSurfaceVariant
            NanoState.Downloadable -> "Gemini Nano downloadable" to RulesColor
            is NanoState.Downloading -> "Downloading Gemini Nano…" to RulesColor
            NanoState.Unavailable -> "No Gemini Nano on this device · cloud fallback" to CloudColor
            is NanoState.Failed -> "Nano unavailable (${nano.message.take(40)}) · cloud fallback" to CloudColor
        }
        Pill(label, color, if (nano == NanoState.Available) Icons.Filled.PhoneAndroid else Icons.Filled.Cloud)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Strict on-device mode", fontWeight = FontWeight.SemiBold)
                Text(
                    if (strict) "Notification text never leaves the phone: Gemini Nano only, local rules if Nano is missing."
                    else "Nano first. Cloud only if this phone has no Nano, and card numbers, phones and e-mails are masked first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = strict, onCheckedChange = onToggle)
        }
        if (originCounts.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Who read this period's records", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Origin.entries.forEach { o -> originCounts[o]?.let { OriginBadge(o, count = it) } }
            }
        }
    }
}

@Composable
private fun OnboardingCard(onGrant: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Let NanoWallet read bank notifications", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Every purchase and top-up already sends you a push. NanoWallet turns them into a wallet across all your banks and cards. " +
                "Only money-looking notifications are kept, on this phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Button(onClick = onGrant, shape = RoundedCornerShape(14.dp)) { Text("Grant notification access") }
    }
}

// ---------- Bottom − / + ----------

@Composable
private fun AddBar(onExpense: () -> Unit, onIncome: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 32.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundAction(Icons.Filled.Remove, "Add cash expense", Expense, onExpense)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Payments, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Text("Cash", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            RoundAction(Icons.Filled.Add, "Add cash income", Income, onIncome)
        }
    }
}

@Composable
private fun RoundAction(icon: ImageVector, description: String, color: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = color,
        shadowElevation = 4.dp,
        modifier = Modifier.size(64.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, description, tint = Color.White, modifier = Modifier.size(34.dp)) }
    }
}

// ---------- Shared bits ----------

@Composable
fun OriginBadge(origin: Origin, count: Int? = null, latencyMs: Long? = null) {
    val (label, color, icon) = when (origin) {
        Origin.ON_DEVICE -> Triple("ON_DEVICE", NanoColor, Icons.Filled.PhoneAndroid)
        Origin.IN_CLOUD -> Triple("IN_CLOUD", CloudColor, Icons.Filled.Cloud)
        Origin.LOCAL_RULES -> Triple("RULES", RulesColor, Icons.AutoMirrored.Filled.Rule)
        Origin.MANUAL -> Triple("MANUAL", ManualColor, Icons.Filled.Payments)
    }
    val suffix = buildString {
        count?.let { append(" ×$it") }
        latencyMs?.let { append(" · ${it}ms") }
    }
    Pill(label + suffix, color, icon, small = true)
}

@Composable
private fun Pill(text: String, color: Color, icon: ImageVector, small: Boolean = false) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.13f))
            .padding(horizontal = if (small) 6.dp else 10.dp, vertical = if (small) 2.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(if (small) 11.dp else 15.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = color, fontSize = if (small) 10.sp else 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SectionCard(modifier: Modifier = Modifier, padding: androidx.compose.ui.unit.Dp = 14.dp, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier.fillMaxWidth(),
    ) { Column(Modifier.padding(padding)) { content() } }
}

private val dateFmt = SimpleDateFormat("d MMM, HH:mm", Locale.US)

private fun signed(v: Double, currency: String) = (if (v < 0) "−" else "") + money(abs(v), currency)

fun money(v: Double, currency: String): String {
    val sym = when (currency) { "KZT" -> "₸"; "USD" -> "$"; "EUR" -> "€"; "RUB" -> "₽"; else -> currency + " " }
    // Space-grouped like the keypad display and Kazakh banks: 26 700 ₸ (no-break spaces).
    val num = (if (v % 1.0 == 0.0) "%,.0f".format(Locale.US, v) else "%,.2f".format(Locale.US, v)).replace(',', '\u00A0')
    return if (currency == "USD" || currency == "EUR") "$sym$num" else "$num $sym".trim()
}
