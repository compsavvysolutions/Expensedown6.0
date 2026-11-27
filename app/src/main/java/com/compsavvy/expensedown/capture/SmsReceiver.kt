package com.compsavvy.expensedown.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.compsavvy.expensedown.core.Ingest
import com.compsavvy.expensedown.core.UpiTextParser
import com.compsavvy.expensedown.data.UserPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Bank debit/credit SMS ("Rs 500 debited from A/c XX1234 ... to VPA shop@bank"). Needs the RECEIVE_SMS permission. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!UserPrefs.get(context).value.smsCapture) return
        val body = Telephony.Sms.Intents.getMessagesFromIntent(intent).joinToString("") { it.messageBody.orEmpty() }
        val looksLikeBank = Regex("""(?i)a/c|acct|account|upi|debited|credited""").containsMatchIn(body)
        if (!looksLikeBank) return
        val draft = UpiTextParser.parse(body) ?: return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Ingest.save(app, listOf(draft), "SMS", recentWindowMs = 10 * 60_000L)
            } finally {
                pending.finish()
            }
        }
    }
}
