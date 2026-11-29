package com.nanowallet.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nanowallet.app.ai.NanoState
import com.nanowallet.app.data.Origin
import com.nanowallet.app.data.TransactionEntity
import com.nanowallet.app.data.TxType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WalletScreen(vm: WalletViewModel, requestPostNotifications: () -> Unit) {
    val txs by vm.transactions.collectAsStateWithLifecycle()
    val pending by vm.pendingCount.collectAsStateWithLifecycle()
    val processing by vm.processing.collectAsStateWithLifecycle()
    val strict by vm.strictPrivacy.collectAsStateWithLifecycle()
    val nano by vm.nanoState.collectAsStateWithLifecycle()
    val period by vm.period.collectAsStateWithLifecycle()
    val listenerOn by vm.listenerEnabled.collectAsStateWithLifecycle()
    val insights by vm.insights.collectAsStateWithLifecycle()
    val analyzing by vm.analyzing.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.dismissMessage() }
    }

    val summary = remember(txs, period) { Summary.of(txs, period) }
    val visible = remember(txs, period) { txs.filter { it.timestamp >= Summary.startOf(period) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Header(nano) }
            if (!listenerOn) item {
                OnboardingCard(onGrant = {
                    requestPostNotifications()
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                })
            }
            item { PrivacyCard(strict, onToggle = vm::setStrictPrivacy) }
            if (processing.running || pending > 0) item {
                SectionCard {
                    Text(
                        if (processing.running) "Reading notifications ${processing.done}/${processing.total}…" else "$pending notifications queued",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (processing.running && processing.total > 0) {
                        LinearProgressIndicator(progress = { processing.done.toFloat() / processing.total }, modifier = Modifier.fillMaxWidth())
                    }
                    processing.lastOrigin?.let { Spacer(Modifier.height(6.dp)); OriginBadge(it) }
                }
            }
            processing.lastError?.let { err ->
                if (!processing.running) item {
                    Text(
                        "Model unreachable, parsed with local rules. Last error: ${err.take(120)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RulesColor,
                    )
                }
            }
            item { PeriodRow(period, vm::setPeriod) }
            item { TotalsCard(summary) }
            item { ActionsRow(onSimulate = vm::simulate, onAnalyze = vm::analyze, onClear = vm::clear, analyzing = analyzing) }
            insights?.let { ins ->
                item {
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, null, tint = Accent)
                            Spacer(Modifier.width(8.dp))
                            Text("Insights · ${period.label}", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            OriginBadge(ins.origin)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(ins.text, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Only aggregated totals were sent · ${ins.latencyMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (summary.byCategory.isNotEmpty()) item { BucketsCard("Spending by category", summary.byCategory, summary.mainCurrency) }
            if (summary.byAccount.isNotEmpty()) item { BucketsCard("Spending by card / account", summary.byAccount, summary.mainCurrency) }
            item {
                Text(
                    "Transactions (${visible.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (visible.isEmpty()) item {
                Text(
                    "Nothing yet. Pay with any card, or tap “Simulate notifications” to run the demo.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(visible, key = { it.id }) { TransactionRow(it) }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun Header(nano: NanoState) {
    Column {
        Text("NanoWallet", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(
            "Your bank pushes, read privately by Gemini Nano",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))
        val (label, color) = when (nano) {
            NanoState.Available -> "Gemini Nano ready · on-device" to NanoColor
            NanoState.Checking -> "Checking Gemini Nano…" to MaterialTheme.colorScheme.onSurfaceVariant
            NanoState.Downloadable -> "Gemini Nano downloadable" to RulesColor
            is NanoState.Downloading -> "Downloading Gemini Nano…" to RulesColor
            NanoState.Unavailable -> "No Gemini Nano on this device · cloud fallback" to CloudColor
            is NanoState.Failed -> "Nano unavailable (${nano.message.take(40)}) · cloud fallback" to CloudColor
        }
        Pill(label, color, if (nano == NanoState.Available) Icons.Filled.PhoneAndroid else Icons.Filled.Cloud)
    }
}

@Composable
private fun OnboardingCard(onGrant: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.NotificationsActive, null, tint = Accent)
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
        Button(onClick = onGrant) { Text("Grant notification access") }
    }
}

@Composable
private fun PrivacyCard(strict: Boolean, onToggle: (Boolean) -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, null, tint = Accent)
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
    }
}

@Composable
private fun PeriodRow(selected: Period, onSelect: (Period) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Period.entries.forEach { p ->
            FilterChip(selected = p == selected, onClick = { onSelect(p) }, label = { Text(p.label) })
        }
    }
}

@Composable
private fun TotalsCard(s: Summary) {
    SectionCard {
        Row(Modifier.fillMaxWidth()) {
            Total("Spent", s.main.expense, s.mainCurrency, Expense, Modifier.weight(1f))
            Total("Received", s.main.income, s.mainCurrency, Income, Modifier.weight(1f))
            Total("Net", s.main.income - s.main.expense, s.mainCurrency, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
        }
        val others = s.byCurrency.filterKeys { it != s.mainCurrency }
        if (others.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Also: " + others.entries.joinToString(" · ") { (c, t) ->
                    listOfNotNull(
                        if (t.expense > 0) "${money(t.expense, c)} spent" else null,
                        if (t.income > 0) "${money(t.income, c)} received" else null,
                    ).joinToString(", ")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (s.count > 0) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Origin.entries.forEach { o -> s.originCounts[o]?.let { OriginBadge(o, count = it) } }
            }
        }
    }
}

@Composable
private fun Total(label: String, value: Double, currency: String, color: Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(money(value, currency), color = color, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ActionsRow(onSimulate: () -> Unit, onAnalyze: () -> Unit, onClear: () -> Unit, analyzing: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onAnalyze, enabled = !analyzing, modifier = Modifier.weight(1f)) {
                if (analyzing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Analyze month")
            }
            OutlinedButton(onClick = onSimulate, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.NotificationsActive, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Simulate", maxLines = 1)
            }
        }
        TextButton(onClick = onClear) {
            Icon(Icons.Filled.DeleteSweep, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Clear all data")
        }
    }
}

@Composable
private fun BucketsCard(title: String, buckets: List<Bucket>, currency: String) {
    val max = buckets.maxOf { it.amount }.coerceAtLeast(1.0)
    SectionCard {
        Text(title, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        buckets.take(8).forEach { b ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(b.label, Modifier.width(120.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(Modifier.fillMaxWidth((b.amount / max).toFloat()).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Accent))
                }
                Spacer(Modifier.width(8.dp))
                Text(money(b.amount, currency), style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(92.dp), maxLines = 1)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun TransactionRow(t: TransactionEntity) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) { Text(t.merchant.take(1).uppercase(), fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t.merchant, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${Summary.prettyCategory(t.category)} · ${t.account} · ${dateFmt.format(Date(t.timestamp))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    (if (t.type == TxType.EXPENSE) "−" else "+") + money(t.amount, t.currency),
                    color = if (t.type == TxType.EXPENSE) Expense else Income,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                OriginBadge(t.origin, latencyMs = t.latencyMs)
            }
        }
    }
}

@Composable
fun OriginBadge(origin: Origin, count: Int? = null, latencyMs: Long? = null) {
    val (label, color, icon) = when (origin) {
        Origin.ON_DEVICE -> Triple("ON_DEVICE", NanoColor, Icons.Filled.PhoneAndroid)
        Origin.IN_CLOUD -> Triple("IN_CLOUD", CloudColor, Icons.Filled.Cloud)
        Origin.LOCAL_RULES -> Triple("RULES", RulesColor, Icons.Filled.Rule)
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
        Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.15f))
            .padding(horizontal = if (small) 6.dp else 10.dp, vertical = if (small) 2.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(if (small) 11.dp else 15.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = color, fontSize = if (small) 10.sp else 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) { Column(Modifier.padding(14.dp)) { content() } }
}

private val dateFmt = SimpleDateFormat("d MMM, HH:mm", Locale.US)

fun money(v: Double, currency: String): String {
    val sym = when (currency) { "KZT" -> "₸"; "USD" -> "$"; "EUR" -> "€"; "RUB" -> "₽"; else -> currency + " " }
    val num = if (v % 1.0 == 0.0) "%,.0f".format(Locale.US, v) else "%,.2f".format(Locale.US, v)
    return if (currency == "USD" || currency == "EUR") "$sym$num" else "$num $sym".trim()
}
