package com.nanowallet.app.ai

/**
 * Deterministic last-resort parser, used ONLY when no model is reachable (no Nano on the device AND
 * no network, or strict privacy mode on a phone without Nano). Keeps the wallet working offline.
 */
object RuleBasedParser {
    private val amountRe = Regex(
        "(?:(?<cur1>[₸$€₽£])\\s?(?<num1>\\d[\\d\\s ]*(?:[.,]\\d{1,2})?))|" +
            "(?:(?<num2>\\d[\\d\\s ]*(?:[.,]\\d{1,2})?)\\s?(?<cur2>₸|тг\\.?|тенге|KZT|USD|EUR|RUB|руб\\.?|₽|\\$|€))",
        RegexOption.IGNORE_CASE,
    )
    private val cardRe = Regex("(?:\\*|[•·]{1,4}|x{2,4}|\\.{2,4})\\s?(\\d{4})", RegexOption.IGNORE_CASE)

    private val incomeWords = listOf(
        "пополнен", "поступлен", "получили", "начислен", "зачислен", "перевод от", "получен", "зарплат", "кешбэк", "кэшбэк", "возврат",
        "received", "credited", "deposit", "salary", "refund", "cashback", "top-up", "topped up", "income",
    )
    private val expenseWords = listOf(
        "покупка", "оплата", "списан", "перевод ", "снятие", "платеж", "платёж",
        "purchase", "payment", "paid", "debited", "spent", "withdraw", "charged",
    )
    private val categoryWords: List<Pair<Category, List<String>>> = listOf(
        Category.GROCERIES to listOf("magnum", "small", "galmart", "metro", "supermarket", "market", "продукт"),
        Category.RESTAURANTS to listOf("coffee", "кофе", "cafe", "кафе", "restaurant", "ресторан", "burger", "kfc", "starbucks", "wolt", "glovo", "pizza", "doner"),
        Category.TRANSPORT to listOf("yandex go", "taxi", "такси", "uber", "bolt", "onay", "fuel", "азс", "helios", "sinooil", "qazaq oil"),
        Category.SHOPPING to listOf("kaspi магазин", "wildberries", "ozon", "amazon", "aliexpress", "lamoda", "zara", "technodom", "sulpak"),
        Category.BILLS to listOf("beeline", "kcell", "activ", "tele2", "altel", "коммунал", "electric", "internet", "интернет", "astana-erc"),
        Category.ENTERTAINMENT to listOf("netflix", "spotify", "youtube", "kinopark", "chaplin", "steam", "playstation", "кино"),
        Category.HEALTH to listOf("аптека", "pharmacy", "clinic", "клиник", "invivo", "olymp"),
        Category.TRAVEL to listOf("air astana", "flyarystan", "booking", "airbnb", "hotel", "отель", "aviata"),
        Category.SALARY to listOf("зарплат", "salary", "payroll"),
        Category.CASHBACK to listOf("кешбэк", "кэшбэк", "cashback", "бонус"),
        Category.TRANSFER to listOf("перевод", "transfer"),
    )

    fun parse(title: String, text: String, appLabel: String): ParsedNotification? {
        val full = "$title $text"
        val lower = full.lowercase()
        val m = amountRe.find(full) ?: return null
        val numRaw = m.groups["num1"]?.value ?: m.groups["num2"]?.value ?: return null
        val curRaw = m.groups["cur1"]?.value ?: m.groups["cur2"]?.value ?: ""
        val amount = normaliseAmount(numRaw) ?: return null
        if (amount <= 0.0) return null

        val isIncome = incomeWords.any { lower.contains(it) } && !lower.contains("покупка")
        val isExpense = expenseWords.any { lower.contains(it) }
        if (!isIncome && !isExpense) return null

        val category = categoryWords.firstOrNull { (_, ws) -> ws.any { lower.contains(it) } }?.first ?: Category.OTHER
        val card = cardRe.find(full)?.groupValues?.get(1)
        return ParsedNotification(
            isTransaction = true,
            direction = if (isIncome) Direction.INCOME else Direction.EXPENSE,
            amount = amount.toString(),
            currency = currencyCode(curRaw),
            merchant = guessMerchant(text),
            category = category,
            account = if (card != null) "$appLabel *$card" else appLabel,
        )
    }

    fun normaliseAmount(raw: String): Double? {
        var s = raw.replace(" ", "").replace(" ", "").replace("\u202F", "").trim()
        // "12 500,50" -> "12500.50"; "1,250.00" -> "1250.00"
        if (s.contains(',') && s.contains('.')) s = s.replace(",", "")
        else if (s.contains(',')) {
            val afterComma = s.substringAfterLast(',')
            s = if (afterComma.length in 1..2) s.replace(',', '.') else s.replace(",", "")
        }
        return s.toDoubleOrNull()
    }

    fun currencyCode(raw: String): String = when (raw.lowercase().trimEnd('.')) {
        "₸", "тг", "тенге", "kzt", "" -> "KZT"
        "$", "usd" -> "USD"
        "€", "eur" -> "EUR"
        "₽", "руб", "rub" -> "RUB"
        "£" -> "GBP"
        else -> raw.uppercase()
    }

    private val merchantRe = Regex("(?:\\bв\\s|\\bat\\s|\\bto\\s|\\bfrom\\s|\\bот\\s|—\\s|-\\s)([A-ZА-ЯЁ0-9][\\p{L}\\p{N}_ &'-]{1,30})")
    private fun guessMerchant(text: String): String =
        merchantRe.find(text)?.groupValues?.get(1)?.trim()?.trimEnd('.', ',') ?: ""
}
