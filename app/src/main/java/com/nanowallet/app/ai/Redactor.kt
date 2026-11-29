package com.nanowallet.app.ai

/**
 * Strips personal identifiers from notification text BEFORE it is handed to the model.
 * On a Nano phone the text never leaves the device anyway; this matters for the cloud fallback
 * (no Nano on the device), so full card / account / phone numbers, IBANs and e-mails never reach
 * the cloud. Last 4 digits of a card are kept because they identify which card was used.
 */
object Redactor {
    private val email = Regex("[\\w.+-]+@[\\w-]+\\.[\\w.]+")
    private val iban = Regex("\\b[A-Z]{2}\\d{2}[A-Z0-9]{10,30}\\b")
    private val phone = Regex("(?<!\\w)\\+?\\d[\\d ()-]{8,}\\d")
    private val longDigits = Regex("\\b\\d[\\d ]{10,}\\d\\b") // card / account numbers with or without spaces

    fun redact(text: String): String {
        var t = text
        t = email.replace(t, "[email]")
        t = iban.replace(t) { "[iban *" + it.value.takeLast(4) + "]" }
        t = longDigits.replace(t) { m ->
            val digits = m.value.filter(Char::isDigit)
            if (digits.length >= 12) "*" + digits.takeLast(4) else m.value
        }
        t = phone.replace(t) { m ->
            val digits = m.value.filter(Char::isDigit)
            // Amounts like "12 500.00" are short; real phone numbers have 10+ digits.
            if (digits.length >= 10 && !m.value.contains('.') && !m.value.contains(',')) "[phone]" else m.value
        }
        return t
    }
}
