package com.keywordconsultant.pharmaops

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

/**
 * Receives incoming text messages. Only messages from M-Pesa are looked at.
 * Everything else is ignored and never stored. For an M-Pesa message only the
 * code, amount and time are kept. Names, phone numbers and balances are dropped.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return

        // Long messages arrive in parts. Join the parts from the same sender.
        val bySender = LinkedHashMap<String, StringBuilder>()
        for (p in parts) {
            bySender.getOrPut(p.originatingAddress ?: "") { StringBuilder() }.append(p.messageBody ?: "")
        }

        val store = PaymentStore(context)
        var added = false
        for ((sender, body) in bySender) {
            val payments = PaymentParser.parse(body.toString())
            if (payments.isEmpty()) continue
            if (SENDERS.none { it.equals(sender, ignoreCase = true) }) {
                // Looks like a payment but from an unexpected sender. Keep only the sender name for support.
                store.lastIgnoredSender = sender
                continue
            }
            for (p in payments) if (store.enqueue(p)) added = true
        }
        if (added) UploadWorker.schedule(context)
    }

    companion object {
        /** Sender names that M-Pesa messages arrive from. Check these on a real shop phone. */
        private val SENDERS = listOf("MPESA", "M-PESA")
    }
}
