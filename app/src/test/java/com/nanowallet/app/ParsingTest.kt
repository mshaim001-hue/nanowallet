package com.nanowallet.app

import com.nanowallet.app.ai.Category
import com.nanowallet.app.ai.Direction
import com.nanowallet.app.ai.Redactor
import com.nanowallet.app.ai.RuleBasedParser
import com.nanowallet.app.demo.DemoNotifications
import com.nanowallet.app.notif.MoneyFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParsingTest {
    @Test fun kaspiPurchase() {
        val p = RuleBasedParser.parse("Kaspi Gold", "Покупка 4 850 ₸ в MAGNUM CASH&CARRY. Карта *4417. Доступно 182 340 ₸", "Kaspi.kz")
        assertNotNull(p); p!!
        assertEquals(Direction.EXPENSE, p.direction)
        assertEquals(4850.0, p.amount.toDouble(), 0.001)
        assertEquals("KZT", p.currency)
        assertEquals(Category.GROCERIES, p.category)
        assertEquals("Kaspi.kz *4417", p.account)
    }

    @Test fun halykDecimalComma() {
        val p = RuleBasedParser.parse("Halyk Bank", "Оплата 1 650,00 KZT Yandex Go. Карта Visa *0921", "Halyk")!!
        assertEquals(1650.0, p.amount.toDouble(), 0.001)
        assertEquals(Category.TRANSPORT, p.category)
    }

    @Test fun incomeTransfer() {
        val p = RuleBasedParser.parse("Перевод", "Вы получили перевод 35 000 ₸ от Айгерим С. на Kaspi Gold *4417", "Kaspi.kz")!!
        assertEquals(Direction.INCOME, p.direction)
        assertEquals(35000.0, p.amount.toDouble(), 0.001)
    }

    @Test fun englishEuro() {
        val p = RuleBasedParser.parse("Revolut", "You paid €12.50 at Spotify. Card ··3390", "Revolut")!!
        assertEquals("EUR", p.currency)
        assertEquals(12.5, p.amount.toDouble(), 0.001)
        assertEquals(Category.ENTERTAINMENT, p.category)
    }

    @Test fun promoIsNotATransaction() {
        assertNull(RuleBasedParser.parse("Kaspi.kz", "Только до воскресенья: кешбэк до 30% на электронику в Kaspi Магазине!", "Kaspi.kz"))
    }

    @Test fun otpIsFilteredOut() {
        assertFalse(MoneyFilter.looksLikeMoney("Код подтверждения: 482913. Никому не сообщайте код."))
        assertTrue(MoneyFilter.looksLikeMoney("Покупка 4 850 ₸ в MAGNUM"))
        assertFalse(MoneyFilter.looksLikeMoney("Мама: купи хлеба"))
    }

    @Test fun redactsIdentifiers() {
        val r = Redactor.redact("Перевод 5 000 ₸ на карту 4400 4301 2345 6789, тел +7 701 234 56 78, a.b@mail.kz")
        assertFalse(r.contains("4400 4301"))
        assertTrue(r.contains("*6789"))
        assertTrue(r.contains("[phone]"))
        assertTrue(r.contains("[email]"))
        assertTrue(r.contains("5 000 ₸"))
    }

    @Test fun demoSetParsesWithRules() {
        val parsed = DemoNotifications.samples
            .filter { MoneyFilter.looksLikeMoney(it.title + " " + it.text) }
            .mapNotNull { RuleBasedParser.parse(it.title, it.text, it.bank) }
        assertTrue("parsed ${parsed.size}", parsed.size >= 12)
    }
}

class MerchantTest {
    @org.junit.Test fun merchantStopsAtSentenceEnd() {
        val p = RuleBasedParser.parse("Kaspi Gold", "Покупка 18 990 ₸ в TECHNODOM. Карта *4417", "Kaspi.kz")!!
        org.junit.Assert.assertEquals("TECHNODOM", p.merchant)
        val r = RuleBasedParser.parse("Revolut", "You paid €12.50 at Spotify. Card ··3390", "Revolut")!!
        org.junit.Assert.assertEquals("Spotify", r.merchant)
        org.junit.Assert.assertEquals("Revolut *3390", r.account)
    }
}
