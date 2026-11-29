package com.nanowallet.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nanowallet.app.data.TxType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private val currencies = listOf("KZT", "USD", "EUR", "RUB")

/**
 * Manual cash entry, opened by the red "−" (expense) or green "+" (income) button.
 * Keypad + category + optional note + date; saved as a MANUAL transaction in the same Room store.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryScreen(
    type: TxType,
    defaultCurrency: String,
    onSave: (amount: Double, currency: String, category: String, note: String, timestamp: Long) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val isExpense = type == TxType.EXPENSE
    val tint = if (isExpense) Expense else Income
    val choices = if (isExpense) Categories.expenseChoices else Categories.incomeChoices

    var amount by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf(defaultCurrency.takeIf { it in currencies } ?: "KZT") }
    var category by rememberSaveable { mutableStateOf(choices.first().key) }
    var note by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableLongStateOf(startOfDay(System.currentTimeMillis())) }
    var pickDate by rememberSaveable { mutableStateOf(false) }

    val focus = LocalFocusManager.current
    val value = amount.toDoubleOrNull() ?: 0.0
    val save = {
        if (value > 0) onSave(value, currency, category, note, timestampFor(day))
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Coloured header: back, title, "Cash" account, big amount.
        Column(Modifier.fillMaxWidth().background(tint).statusBarsPadding().padding(bottom = 18.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
                Text(
                    if (isExpense) "Cash expense" else "Cash income",
                    color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    Modifier.padding(end = 12.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Payments, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Cash", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    (if (isExpense) "−" else "+") + formatTyped(amount),
                    color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                // Tap the currency to cycle KZT → USD → EUR → RUB.
                Text(
                    symbol(currency),
                    color = Color.White.copy(alpha = 0.9f), fontSize = 30.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .clickable { currency = currencies[(currencies.indexOf(currency) + 1) % currencies.size] }
                        .padding(horizontal = 6.dp),
                )
            }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).imePadding(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Spacer(Modifier.height(14.dp))
                CategoryGrid(choices, category, tint) { category = it }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(40) },
                        placeholder = { Text("Note (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Row(
                        Modifier.height(56.dp).clip(RoundedCornerShape(14.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .clickable { pickDate = true }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.CalendarToday, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                        Text(dayLabel(day), fontWeight = FontWeight.Medium)
                    }
                }
            }
            Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
                Keypad(
                    onDigit = { focus.clearFocus(); amount = appendDigit(amount, it) },
                    onBackspace = { focus.clearFocus(); amount = amount.dropLast(1) },
                    onClear = { focus.clearFocus(); amount = "" },
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = save,
                    enabled = value > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = tint, contentColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    Text(
                        if (value > 0) "Add ${Categories.of(category).label.lowercase()} · ${money(value, currency)}"
                        else if (isExpense) "Enter the amount spent" else "Enter the amount received",
                        fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    if (pickDate) {
        // DatePicker works in UTC millis; convert to/from the local day.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = localDayToUtc(day),
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= localDayToUtc(startOfDay(System.currentTimeMillis()))
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { day = utcToLocalDay(it) }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun CategoryGrid(choices: List<CategoryInfo>, selected: String, tint: Color, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { c ->
                    val on = c.key == selected
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                            .background(if (on) tint.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable { onPick(c.key) }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .background(if (on) c.color else c.color.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(c.icon, null, tint = if (on) Color.White else c.color, modifier = Modifier.size(22.dp)) }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            c.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Keypad(onDigit: (Char) -> Unit, onBackspace: () -> Unit, onClear: () -> Unit) {
    val rows = listOf("123", "456", "789", ".0<")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.forEach { k ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.weight(1f).height(56.dp),
                    ) {
                        Box(
                            if (k == '<') {
                                // Tap = delete one digit, long-press = clear.
                                Modifier.fillMaxSize().pointerInput(Unit) {
                                    detectTapGestures(onTap = { onBackspace() }, onLongPress = { onClear() })
                                }
                            } else {
                                Modifier.fillMaxSize().clickable { onDigit(k) }
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (k == '<') {
                                Icon(Icons.AutoMirrored.Filled.Backspace, "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                Text(k.toString(), fontSize = 24.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Keypad input rules: one dot, max 2 decimals, max 10 integer digits, no leading zeros. */
internal fun appendDigit(current: String, k: Char): String {
    if (k == '.') return when {
        current.contains('.') -> current
        current.isEmpty() -> "0."
        else -> "$current."
    }
    val dot = current.indexOf('.')
    if (dot >= 0 && current.length - dot > 2) return current
    if (dot < 0 && current.length >= 10) return current
    if (current == "0") return k.toString()
    return current + k
}

private fun formatTyped(s: String): String {
    if (s.isEmpty()) return "0"
    val intPart = s.substringBefore('.')
    val grouped = intPart.reversed().chunked(3).joinToString(" ").reversed()
    return if (s.contains('.')) grouped + "." + s.substringAfter('.') else grouped
}

private fun symbol(c: String) = when (c) { "KZT" -> "₸"; "USD" -> "$"; "EUR" -> "€"; "RUB" -> "₽"; else -> c }

private fun startOfDay(ts: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ts
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** Today keeps the current time (so it sorts on top); a past day gets midday. */
private fun timestampFor(day: Long): Long {
    val today = startOfDay(System.currentTimeMillis())
    return if (day == today) System.currentTimeMillis() else day + 12 * 3_600_000L
}

private fun dayLabel(day: Long): String {
    val today = startOfDay(System.currentTimeMillis())
    return when (day) {
        today -> "Today"
        startOfDay(today - 3_600_000L) -> "Yesterday"
        else -> SimpleDateFormat("d MMM", Locale.US).format(day)
    }
}

private fun localDayToUtc(day: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = day }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear(); set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

private fun utcToLocalDay(utc: Long): Long {
    val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
    return Calendar.getInstance().apply {
        clear(); set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}
