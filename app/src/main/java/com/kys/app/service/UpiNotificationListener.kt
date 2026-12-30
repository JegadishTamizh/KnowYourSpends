package com.kys.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.kys.app.data.AppDatabase
import com.kys.app.parser.TransactionParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class UpiNotificationListener : NotificationListenerService() {

    private val upiPackages = setOf(
        "com.google.android.apps.nbu.paisa.user",
        "com.phonepe.app",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "in.amazon.mShop.android.shopping",
        "com.whatsapp",
        "com.naviapp",
        "com.dreamplug.androidapp",
        "com.freecharge.android"
    )

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in upiPackages) return

        val extras = sbn.notification.extras
        val title = extras.getString(Notification.EXTRA_TITLE) ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val fullText = "$title $text".trim()
        if (fullText.isBlank()) return

        val parsed = TransactionParser.parse(fullText) ?: return

        CoroutineScope(Dispatchers.IO).launch {
            val dao = AppDatabase.getInstance(applicationContext).dao()
            val result = TransactionParser.saveWithDeduplication(dao, parsed, "UPI APP", fullText)
            if (result != null && result.second == "Uncategorized") {
                val chips = dao.getNotificationChipCategories()
                    .ifEmpty { listOf("Tea & Snacks", "Bakery & Sweets", "Local Groceries") }
                NotifierHelper.showCategorizeNotification(
                    context = applicationContext,
                    txId = result.first,
                    amount = parsed.amount,
                    merchant = parsed.merchant,
                    type = parsed.type,
                    categories = chips
                )
            }
        }
    }
}
