package com.nanowallet.app.ai

import android.util.Log
import com.nanowallet.app.data.Origin
import com.nanowallet.app.data.PendingNotification

data class ParseOutcome(val parsed: ParsedNotification?, val origin: Origin, val latencyMs: Long, val error: String? = null)

/**
 * Turns one captured notification into a [ParsedNotification].
 * Order: Firebase AI Logic hybrid (Nano first) -> deterministic [RuleBasedParser] if no model is reachable.
 */
class TransactionParser {

    suspend fun parse(n: PendingNotification, strictPrivacy: Boolean): ParseOutcome {
        val started = System.currentTimeMillis()
        val model = if (strictPrivacy) HybridModels.strictParser else HybridModels.parser
        val prompt = buildPrompt(n)
        return try {
            val response = model.generateObject(ParsedNotification.firebaseAISchema(), prompt)
            val obj = response.getObject() ?: error("empty structured response")
            val origin = HybridModels.originOf(response.response.inferenceSource)
            Log.i(TAG, "Parsed via $origin in ${System.currentTimeMillis() - started} ms: $obj")
            ParseOutcome(sanitise(obj), origin, System.currentTimeMillis() - started)
        } catch (t: Throwable) {
            Log.w(TAG, "Model parse failed (${t.javaClass.simpleName}: ${t.message}); using local rules")
            ParseOutcome(
                RuleBasedParser.parse(n.title, n.text, n.appLabel),
                Origin.LOCAL_RULES,
                System.currentTimeMillis() - started,
                t.message ?: t.javaClass.simpleName,
            )
        }
    }

    private fun sanitise(p: ParsedNotification): ParsedNotification? {
        if (!p.isTransaction) return null
        val amount = RuleBasedParser.normaliseAmount(p.amount) ?: return null
        if (amount <= 0.0) return null
        return p.copy(
            amount = amount.toString(),
            currency = p.currency.trim().uppercase().ifBlank { "KZT" }.take(3),
            merchant = p.merchant.trim().take(40),
            account = p.account.trim().take(40),
        )
    }

    companion object {
        private const val TAG = "NanoWallet.Parser"

        /** Short prompt: well inside the ~4000-token on-device input limit. */
        fun buildPrompt(n: PendingNotification): String = buildString {
            appendLine(HybridModels.PARSER_INSTRUCTIONS)
            appendLine("App: ${n.appLabel}")
            appendLine("Title: ${Redactor.redact(n.title).take(200)}")
            appendLine("Text: ${Redactor.redact(n.text).take(800)}")
        }
    }
}
