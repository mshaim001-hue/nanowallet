package com.nanowallet.app.ui

import com.nanowallet.app.data.Origin
import com.nanowallet.app.data.TransactionEntity
import com.nanowallet.app.data.TxType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class PeriodMode(val label: String) { DAY("Day"), WEEK("Week"), MONTH("Month"), YEAR("Year"), ALL("All") }

/** A concrete time window: [mode] stepped back/forward by [offset] (0 = current one). */
data class PeriodRange(val mode: PeriodMode = PeriodMode.MONTH, val offset: Int = 0) {
    fun bounds(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
        if (mode == PeriodMode.ALL) return 0L to Long.MAX_VALUE
        val c = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val (field, unitStart) = when (mode) {
            PeriodMode.DAY -> Calendar.DAY_OF_YEAR to { _: Calendar -> }
            PeriodMode.WEEK -> Calendar.WEEK_OF_YEAR to { k: Calendar -> k.set(Calendar.DAY_OF_WEEK, k.firstDayOfWeek) }
            PeriodMode.MONTH -> Calendar.MONTH to { k: Calendar -> k.set(Calendar.DAY_OF_MONTH, 1) }
            else -> Calendar.YEAR to { k: Calendar -> k.set(Calendar.DAY_OF_YEAR, 1) }
        }
        c.firstDayOfWeek = Calendar.MONDAY
        unitStart(c)
        c.add(field, offset)
        val start = c.timeInMillis
        c.add(field, 1)
        return start to c.timeInMillis
    }

    fun contains(ts: Long, now: Long = System.currentTimeMillis()): Boolean {
        val (from, to) = bounds(now)
        return ts in from until to
    }

    fun label(now: Long = System.currentTimeMillis()): String {
        val (from, to) = bounds(now)
        return when (mode) {
            PeriodMode.ALL -> "All time"
            PeriodMode.DAY -> when (offset) {
                0 -> "Today"; -1 -> "Yesterday"
                else -> SimpleDateFormat("EEE, d MMM", Locale.US).format(from)
            }
            PeriodMode.WEEK -> if (offset == 0) "This week" else {
                val f = SimpleDateFormat("d MMM", Locale.US)
                "${f.format(from)} – ${f.format(to - 1)}"
            }
            PeriodMode.MONTH -> SimpleDateFormat(if (sameYear(from, now)) "LLLL" else "LLLL yyyy", Locale.US).format(from)
            PeriodMode.YEAR -> SimpleDateFormat("yyyy", Locale.US).format(from)
        }
    }

    val canGoForward: Boolean get() = mode != PeriodMode.ALL && offset < 0
    fun step(delta: Int) = if (mode == PeriodMode.ALL) this else copy(offset = (offset + delta).coerceAtMost(0))

    private fun sameYear(a: Long, b: Long): Boolean {
        val ca = Calendar.getInstance().apply { timeInMillis = a }
        val cb = Calendar.getInstance().apply { timeInMillis = b }
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR)
    }
}

data class CurrencyTotals(val expense: Double, val income: Double, val count: Int) {
    val net: Double get() = income - expense
}
data class Bucket(val label: String, val amount: Double, val count: Int)

/** One slice of the donut / one row of the category list. */
data class CategorySlice(val key: String, val amount: Double, val share: Float, val txs: List<TransactionEntity>)

/**
 * Aggregates computed on the device over BOTH auto-parsed bank pushes and manual cash entries.
 * Only this (never raw notifications) goes into "Analyze month".
 */
data class Summary(
    val mainCurrency: String,
    val byCurrency: Map<String, CurrencyTotals>,
    val byCategory: List<Bucket>,
    val incomeByCategory: List<Bucket>,
    val byAccount: List<Bucket>,
    val topMerchants: List<Bucket>,
    val originCounts: Map<Origin, Int>,
    val expenseSlices: List<CategorySlice>,
    val incomeSlices: List<CategorySlice>,
    val count: Int,
) {
    val main: CurrencyTotals get() = byCurrency[mainCurrency] ?: CurrencyTotals(0.0, 0.0, 0)

    companion object {
        fun of(all: List<TransactionEntity>, range: PeriodRange, now: Long = System.currentTimeMillis()): Summary {
            val (from, to) = range.bounds(now)
            return of(all.filter { it.timestamp in from until to })
        }

        fun of(txs: List<TransactionEntity>): Summary {
            val byCurrency = txs.groupBy { it.currency }.mapValues { (_, l) ->
                CurrencyTotals(
                    expense = l.filter { it.type == TxType.EXPENSE }.sumOf { it.amount },
                    income = l.filter { it.type == TxType.INCOME }.sumOf { it.amount },
                    count = l.size,
                )
            }
            val main = byCurrency.maxByOrNull { it.value.count }?.key ?: "KZT"
            val expenses = txs.filter { it.type == TxType.EXPENSE && it.currency == main }
            val incomes = txs.filter { it.type == TxType.INCOME && it.currency == main }
            fun bucket(list: List<TransactionEntity>, key: (TransactionEntity) -> String) = list.groupBy(key)
                .map { (k, l) -> Bucket(k, l.sumOf { it.amount }, l.size) }
                .sortedByDescending { it.amount }
            return Summary(
                mainCurrency = main,
                byCurrency = byCurrency,
                byCategory = bucket(expenses) { Categories.of(it.category).label },
                incomeByCategory = bucket(incomes) { Categories.of(it.category).label },
                byAccount = bucket(expenses) { it.account },
                topMerchants = bucket(expenses.filter { it.merchant.isNotBlank() }) { it.merchant }.take(5),
                originCounts = txs.groupingBy { it.origin }.eachCount(),
                expenseSlices = slices(expenses),
                incomeSlices = slices(incomes),
                count = txs.size,
            )
        }

        private fun slices(list: List<TransactionEntity>): List<CategorySlice> {
            val total = list.sumOf { it.amount }.takeIf { it > 0 } ?: return emptyList()
            return list.groupBy { Categories.of(it.category).key }
                .map { (k, l) ->
                    val sum = l.sumOf { it.amount }
                    CategorySlice(k, sum, (sum / total).toFloat(), l.sortedByDescending { it.timestamp })
                }
                .sortedByDescending { it.amount }
        }

        /** Net across everything ever recorded, in [currency]: the "Balance" pill. */
        fun balance(all: List<TransactionEntity>, currency: String): Double =
            all.filter { it.currency == currency }.sumOf { if (it.type == TxType.INCOME) it.amount else -it.amount }
    }
}
