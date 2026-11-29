package com.nanowallet.app.notif

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.nanowallet.app.NanoWalletApp
import com.nanowallet.app.data.PendingNotification
import com.nanowallet.app.demo.DemoNotifications

/**
 * Captures incoming notifications. Nothing is sent anywhere from here: money-looking notifications
 * are queued in the on-device database. Gemini Nano only runs while the app is in the foreground,
 * so the queue is parsed when the user opens NanoWallet (or right away if it is already open).
 */
class BankNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        val extras = n.extras ?: return

        val simulated = extras.getBoolean(DemoNotifications.EXTRA_SIMULATED, false)
        if (sbn.packageName == packageName && !simulated) return // ignore our own non-demo notifications

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString().orEmpty()
        if (text.isBlank()) return
        if (!MoneyFilter.looksLikeMoney("$title $text")) return

        val appLabel = if (simulated) extras.getString(DemoNotifications.EXTRA_BANK_LABEL) ?: "Demo bank"
        else appLabel(sbn.packageName)

        val pending = PendingNotification(
            packageName = if (simulated) extras.getString(DemoNotifications.EXTRA_BANK_PACKAGE) ?: sbn.packageName else sbn.packageName,
            appLabel = appLabel,
            title = title,
            text = text,
            postedAt = if (simulated) extras.getLong(DemoNotifications.EXTRA_POSTED_AT, sbn.postTime) else sbn.postTime,
            simulated = simulated,
        )
        Log.i(TAG, "Queued money notification from $appLabel (simulated=$simulated)")
        NanoWalletApp.repository(this).enqueueFromListener(pending)
    }

    private fun appLabel(pkg: String): String = runCatching {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    companion object {
        private const val TAG = "NanoWallet.Listener"

        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
            val me = ComponentName(context, BankNotificationListener::class.java)
            return flat.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
