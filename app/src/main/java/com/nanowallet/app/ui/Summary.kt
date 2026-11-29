package com.nanowallet.app.ui

import com.nanowallet.app.data.Origin
import com.nanowallet.app.data.TransactionEntity
import com.nanowallet.app.data.TxType
import java.util.Calendar

enum class Period(val label: String) { TODAY("Today"), WEEK("7 days"), MONTH("This month"), ALL("All") }

data class CurrencyTotals(val expense: Double, val income: Double, val count: Int)
data class Bucket(val label: String, val amount: Double, val count: Int)

/** Aggregates computed on the device. Only this (never raw notifications) goes into "Analyze month". */
data class Summary(
    val mainCurrency: String,
    val byCurrency: Map<String, CurrencyTotals>,
    val byCategory: List<Bucket>,
    val byAccount: List<Bucket>,
    val topMerchants: List<Bucket>,
    val originCounts: Map<Origin, Int>,
    val count: Int,
) {
    val main: CurrencyTotals get() = byCurrency[mainCurrency] ?: CurrencyTotals(0.0, 0.0, 0)

    companion object {
        fun startOf(period: Period, now: Long = System.currentTimeMillis()): Long {
            val c = Calendar.getInstance().apply { timeInMillis = now }
            c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
            return when (period) {
                Period.TODAY -> c.timeInMillis
                Period.WEEK -> c.apply { add(Calendar.DAY_OF_YEAR, -6) }.timeInMillis
                Period.MONTH -> c.apply { set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
                Period.ALL -> 0L
            }
        }

        fun of(all: List<TransactionEntity>, period: Period, now: Long = System.currentTimeMillis()): Summary {
            val from = startOf(period, now)
            val txs = all.filter { it.timestamp >= from }
            val byCurrency = txs.groupBy { it.currency }.mapValues { (_, l) ->
                CurrencyTotals(
                    expense = l.filter { it.type == TxType.EXPENSE }.sumOf { it.amount },
                    income = l.filter { it.type == TxType.INCOME }.sumOf { it.amount },
                    count = l.size,
                )
            }
            val main = byCurrency.maxByOrNull { it.value.count }?.key ?: "KZT"
            val expenses = txs.filter { it.type == TxType.EXPENSE && it.currency == main }
            fun bucket(key: (TransactionEntity) -> String) = expenses.groupBy(key)
                .map { (k, l) -> Bucket(k, l.sumOf { it.amount }, l.size) }
                .sortedByDescending { it.amount }
            return Summary(
                mainCurrency = main,
                byCurrency = byCurrency,
                byCategory = bucket { prettyCategory(it.category) },
                byAccount = bucket { it.account },
                topMerchants = bucket { it.merchant }.take(5),
                originCounts = txs.groupingBy { it.origin }.eachCount(),
                count = txs.size,
            )
        }

        fun prettyCategory(c: String) = c.lowercase().replaceFirstChar { it.uppercase() }
    }
}
