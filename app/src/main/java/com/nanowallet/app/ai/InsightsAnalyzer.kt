package com.nanowallet.app.ai

import android.util.Log
import com.nanowallet.app.data.Origin
import com.nanowallet.app.ui.Summary

data class Insights(val text: String, val origin: Origin, val latencyMs: Long)

/**
 * "Analyze month": sends ONLY aggregates (totals per category / account / currency, top merchants)
 * to the PREFER_IN_CLOUD model. Raw notifications are never part of this prompt.
 */
class InsightsAnalyzer {
    suspend fun analyze(summary: Summary, periodLabel: String): Result<Insights> = runCatching {
        val started = System.currentTimeMillis()
        val response = HybridModels.analyst.generateContent(buildPrompt(summary, periodLabel))
        val text = response.text?.trim().orEmpty().ifBlank { error("empty insights") }
        Insights(text, HybridModels.originOf(response.inferenceSource), System.currentTimeMillis() - started)
    }.onFailure { Log.w("NanoWallet.Insights", "analysis failed", it) }

    companion object {
        fun buildPrompt(s: Summary, periodLabel: String): String = buildString {
            appendLine("You are a friendly, concise personal finance coach. Below are AGGREGATED spending stats for $periodLabel")
            appendLine("from the user's bank notifications across several cards plus cash they logged by hand (account \"Cash\").")
            appendLine("Write: 1) a 2-sentence summary,")
            appendLine("2) three specific insights with numbers, 3) one practical saving tip. Plain text, short bullets, no markdown headers.")
            appendLine()
            s.byCurrency.forEach { (cur, t) ->
                appendLine("Currency $cur: expenses ${fmt(t.expense)}, income ${fmt(t.income)}, net ${fmt(t.income - t.expense)}, ${t.count} transactions")
            }
            appendLine("Expenses by category (main currency ${s.mainCurrency}):")
            s.byCategory.forEach { appendLine("- ${it.label}: ${fmt(it.amount)} (${it.count} tx)") }
            if (s.incomeByCategory.isNotEmpty()) {
                appendLine("Income by category:")
                s.incomeByCategory.forEach { appendLine("- ${it.label}: ${fmt(it.amount)} (${it.count} tx)") }
            }
            appendLine("Expenses by card/account:")
            s.byAccount.forEach { appendLine("- ${it.label}: ${fmt(it.amount)} (${it.count} tx)") }
            appendLine("Top merchants:")
            s.topMerchants.forEach { appendLine("- ${it.label}: ${fmt(it.amount)} (${it.count} tx)") }
        }

        private fun fmt(d: Double) = "%,.0f".format(d)
    }
}
