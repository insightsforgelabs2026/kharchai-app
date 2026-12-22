package com.insightsforgelabs.kharchai.ingest.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.insightsforgelabs.kharchai.domain.ReconcileWorker
import com.insightsforgelabs.kharchai.ingest.IngestBus
import com.insightsforgelabs.kharchai.ingest.parser.BankParser

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val sink = IngestBus.sink
        if (sink == null) {
            ReconcileWorker.enqueueNow(context)
            return
        }

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        for (sms in messages) {
            val sender = sms?.originatingAddress
            val body = sms?.messageBody ?: continue
            val parsed = BankParser.parse(sender, body)
            if (parsed != null) {
                sink.onParsedTxn(parsed.copy(smsHash = BankParser.messageHash(sender, body)))
            }
        }
    }
}
