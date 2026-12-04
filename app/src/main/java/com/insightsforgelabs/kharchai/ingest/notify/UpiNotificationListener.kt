package com.insightsforgelabs.kharchai.ingest.notify

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.insightsforgelabs.kharchai.ingest.IngestBus
import com.insightsforgelabs.kharchai.ingest.parser.BankParser

class UpiNotificationListener : NotificationListenerService() {

    companion object {
        private val ALLOWED_PACKAGES = setOf(
            "com.google.android.apps.nbu.paisa.user",
            "com.phonepe.app",
            "net.one97.paytm",
            "in.org.npci.upiapp",
            "com.sbi.upi",
            "com.axis.mobile",
            "com.icicibank.pockets",
            "com.hdfcbank.payzapp",
            "com.myairtelapp",
            "com.kotak.kay",
            "com.idfcfirstbank.optimus",
            "com.bankofbaroda.upi"
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (pkg !in ALLOWED_PACKAGES) return
        val sinkRef = IngestBus.sink ?: return

        val title = sbn.notification.extras?.getString("android.title") ?: ""
        val text = sbn.notification.extras?.getCharSequence("android.text")?.toString() ?: ""
        val combined = "$title $text".trim()
        if (combined.isBlank()) return

        val parsed = BankParser.parse(sender = null, text = combined)
        if (parsed != null) {
            sinkRef.onParsedTxn(
                parsed.copy(
                    source = "notification",
                    smsHash = BankParser.messageHash(pkg, combined)
                )
            )
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        // no-op
    }
}
