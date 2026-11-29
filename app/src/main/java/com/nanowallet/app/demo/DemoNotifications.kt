package com.nanowallet.app.demo

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.nanowallet.app.data.PendingNotification
import com.nanowallet.app.notif.BankNotificationListener
import kotlinx.coroutines.delay

/**
 * Demo mode: a realistic, reproducible set of bank pushes (several banks / cards, RU + EN,
 * expenses + income, plus a promo and an OTP that must NOT become transactions).
 *
 * If notification access is granted, they are posted as REAL system notifications so the full
 * pipeline (NotificationListenerService -> queue -> Nano) runs. Otherwise they are queued directly.
 */
object DemoNotifications {
    const val EXTRA_SIMULATED = "nanowallet.simulated"
    const val EXTRA_BANK_LABEL = "nanowallet.bankLabel"
    const val EXTRA_BANK_PACKAGE = "nanowallet.bankPackage"
    const val EXTRA_POSTED_AT = "nanowallet.postedAt"
    private const val CHANNEL = "demo_bank_pushes"

    data class Sample(val bank: String, val pkg: String, val title: String, val text: String, val daysAgo: Int, val hour: Int)

    val samples = listOf(
        Sample("Kaspi.kz", "kz.kaspi.mobile", "Kaspi Gold", "Покупка 4 850 ₸ в MAGNUM CASH&CARRY. Карта *4417. Доступно 182 340 ₸", 0, 9),
        Sample("Kaspi.kz", "kz.kaspi.mobile", "Kaspi Gold", "Покупка 2 300 ₸ в Starbucks Mega Silk Way. Карта *4417", 0, 11),
        Sample("Halyk", "kz.halyk.onlinebank", "Halyk Bank", "Оплата 1 650,00 KZT Yandex Go. Карта Visa *0921. Остаток 64 120,50 KZT", 1, 19),
        Sample("Kaspi.kz", "kz.kaspi.mobile", "Перевод", "Вы получили перевод 35 000 ₸ от Айгерим С. на Kaspi Gold *4417", 1, 14),
        Sample("Freedom Bank", "kz.freedom.bank", "Freedom Card", "Списание 5 990 тг: Netflix.com, карта *7710", 2, 3),
        Sample("Halyk", "kz.halyk.onlinebank", "Зарплата", "Зачисление заработной платы 650 000,00 KZT на счёт KZ*3301. ТОО «Astana Digital»", 3, 10),
        Sample("Kaspi.kz", "kz.kaspi.mobile", "Kaspi Gold", "Покупка 18 990 ₸ в TECHNODOM. Карта *4417", 4, 17),
        Sample("Jusan", "kz.jusan.mobile", "Jusan Bank", "Оплата 12 400 ₸ Astana-ERC коммунальные услуги. Карта *5582", 5, 8),
        Sample("Revolut", "com.revolut.revolut", "Revolut", "You paid €12.50 at Spotify. Card ··3390", 6, 22),
        Sample("Kaspi.kz", "kz.kaspi.mobile", "Kaspi Red", "Покупка 7 200 ₸ в Аптека Europharma. Карта *4417", 7, 13),
        Sample("Halyk", "kz.halyk.onlinebank", "Halyk Bank", "Покупка 26 700,00 KZT GALMART. Карта Visa *0921", 8, 18),
        Sample("Freedom Bank", "kz.freedom.bank", "Кешбэк", "Начислен кешбэк 3 120 ₸ за ноябрь на карту *7710", 9, 12),
        Sample("Kaspi.kz", "kz.kaspi.mobile", "Kaspi Gold", "Покупка 3 400 ₸ в KFC Keruen. Карта *4417", 10, 20),
        Sample("Revolut", "com.revolut.revolut", "Revolut", "Money added: you received $120.00 from Upwork Escrow Inc.", 11, 16),
        Sample("Kaspi.kz", "kz.kaspi.mobile", "Kaspi.kz", "Только до воскресенья: кешбэк до 30% на электронику в Kaspi Магазине!", 0, 12),
        Sample("Halyk", "kz.halyk.onlinebank", "Halyk Bank", "Код подтверждения: 482913. Никому не сообщайте код.", 0, 12),
    )

    private fun timestamp(s: Sample): Long {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_YEAR, -s.daysAgo)
        if (s.daysAgo > 0 || cal.get(java.util.Calendar.HOUR_OF_DAY) >= s.hour) {
            cal.set(java.util.Calendar.HOUR_OF_DAY, s.hour)
            cal.set(java.util.Calendar.MINUTE, (s.text.length * 7) % 60)
        }
        return cal.timeInMillis
    }

    fun asPending(): List<PendingNotification> = samples.filter { com.nanowallet.app.notif.MoneyFilter.looksLikeMoney(it.title + " " + it.text) }.map {
        PendingNotification(packageName = it.pkg, appLabel = it.bank, title = it.title, text = it.text, postedAt = timestamp(it), simulated = true)
    }

    fun canPostReal(context: Context): Boolean {
        val permOk = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permOk && BankNotificationListener.isEnabled(context)
    }

    /** Posts the samples as real notifications, a little apart, so the listener captures them. */
    suspend fun postReal(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Demo bank pushes", NotificationManager.IMPORTANCE_DEFAULT))
        samples.forEachIndexed { i, s ->
            val extras = Bundle().apply {
                putBoolean(EXTRA_SIMULATED, true)
                putString(EXTRA_BANK_LABEL, s.bank)
                putString(EXTRA_BANK_PACKAGE, s.pkg)
                putLong(EXTRA_POSTED_AT, timestamp(s))
            }
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(s.title)
                .setContentText(s.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(s.text))
                .setSubText("${s.bank} · demo")
                .addExtras(extras)
                .setAutoCancel(true)
                .build()
            nm.notify(1000 + i, n)
            delay(250)
        }
    }
}
