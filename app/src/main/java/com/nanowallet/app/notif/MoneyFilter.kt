package com.nanowallet.app.notif

/**
 * Cheap local pre-filter so that chats, news and other notifications are never even given to the
 * model: only text that has a number AND a currency / money keyword is queued.
 */
object MoneyFilter {
    private val currency = Regex("(₸|\\$|€|₽|£|\\bтг\\b|тенге|\\bKZT\\b|\\bUSD\\b|\\bEUR\\b|\\bRUB\\b|руб)", RegexOption.IGNORE_CASE)
    private val keywords = listOf(
        "покупка", "оплата", "списан", "перевод", "пополнен", "поступлен", "зачислен", "зарплат", "кешбэк", "кэшбэк", "баланс", "снятие",
        "purchase", "payment", "paid", "debited", "credited", "transfer", "received", "salary", "cashback", "refund", "spent",
    )
    private val otp = Regex("(код|code|otp|пароль)", RegexOption.IGNORE_CASE)

    fun looksLikeMoney(text: String): Boolean {
        if (!text.any(Char::isDigit)) return false
        val lower = text.lowercase()
        val hasCurrency = currency.containsMatchIn(text)
        val hasKeyword = keywords.any { lower.contains(it) }
        if (otp.containsMatchIn(text) && !hasCurrency) return false
        return hasCurrency || hasKeyword
    }
}
