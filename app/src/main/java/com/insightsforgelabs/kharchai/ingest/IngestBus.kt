package com.insightsforgelabs.kharchai.ingest

import com.insightsforgelabs.kharchai.ingest.parser.IngestSink

/**
 * Process-wide holder for the active [IngestSink]. System components
 * (BroadcastReceiver, NotificationListenerService) are instantiated by the
 * framework and cannot receive constructor injection, so MainActivity
 * registers the repository here at startup.
 */
object IngestBus {
    @Volatile
    var sink: IngestSink? = null
}
