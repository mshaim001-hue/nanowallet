package com.nanowallet.app.ai

import com.google.firebase.ai.annotations.Generable
import com.google.firebase.ai.annotations.Guide
import kotlinx.serialization.Serializable

@Serializable
enum class Direction { EXPENSE, INCOME }

@Serializable
enum class Category {
    GROCERIES, RESTAURANTS, TRANSPORT, SHOPPING, BILLS, ENTERTAINMENT, HEALTH,
    TRAVEL, TRANSFER, SALARY, CASHBACK, OTHER,
}

/**
 * Structured result of reading ONE bank / payment notification.
 *
 * `@Generable` + KSP generates [ParsedNotification.firebaseAISchema]. In PREFER_ON_DEVICE mode the
 * SDK turns it into output constraints for Gemini Nano, and into a JSON schema for the cloud model
 * when it falls back. Only String / Boolean / enum fields, the types the on-device schema
 * translation supports reliably.
 */
@Serializable
@Generable(description = "A money transaction extracted from a single bank or payment app notification")
data class ParsedNotification(
    @Guide(description = "True only if the notification reports money actually spent or received (a purchase, payment, transfer, top-up, salary, refund or cashback). False for ads, OTP codes, promos, balance-only messages and anything else")
    val isTransaction: Boolean,

    @Guide(description = "EXPENSE if money left the user's account, INCOME if money arrived")
    val direction: Direction,

    @Guide(description = "Transaction amount as a plain number with a dot as decimal separator and no spaces or currency, e.g. 12500 or 4.99. Use 0 if not a transaction")
    val amount: String,

    @Guide(description = "ISO 4217 currency code, e.g. KZT for tenge (₸, тг), USD for $, EUR for €, RUB for ₽")
    val currency: String,

    @Guide(description = "Shop, service or person name, short, e.g. Magnum, Yandex Go, Netflix, Aigerim S.; empty if unknown")
    val merchant: String,

    @Guide(description = "Best spending or income category for this transaction")
    val category: Category,

    @Guide(description = "Card or account it happened on, e.g. Kaspi Gold *4417, Halyk *0921, Visa *1234; empty if unknown")
    val account: String,
) {
    // Companion object is required so KSP can generate the firebaseAISchema() extension.
    companion object
}
