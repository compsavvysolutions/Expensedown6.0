package com.compsavvy.expensedown.capture

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.compsavvy.expensedown.core.Ingest
import com.compsavvy.expensedown.core.UpiTextParser
import com.compsavvy.expensedown.data.UserPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Reads payment notifications from UPI apps. Android does not let one app see another app's payments directly;
 * a notification listener (user-granted in system settings) is the supported way to capture them.
 */
class PaymentListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!UserPrefs.get(this).value.notifCapture) return
        if (sbn.packageName !in UPI_PACKAGES) return
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val body = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString().orEmpty()
        val draft = UpiTextParser.parse("$title $body") ?: return
        val ctx = applicationContext
        scope.launch { Ingest.save(ctx, listOf(draft), "NOTIFICATION", recentWindowMs = 10 * 60_000L) }
    }

    companion object {
        val UPI_PACKAGES = setOf(
            "com.phonepe.app",
            "com.google.android.apps.nbu.paisa.user",   // Google Pay
            "net.one97.paytm",
            "in.org.npci.upiapp",                         // BHIM
            "in.amazon.mShop.android.shopping",
            "com.dreamplug.androidapp",                   // CRED
            "com.freecharge.android",
            "com.mobikwik_new"
        )
    }
}
