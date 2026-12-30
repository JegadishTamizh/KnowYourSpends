package com.kys.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import com.kys.app.data.AppDatabase
import com.kys.app.data.MerchantRule
import com.kys.app.parser.TransactionParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        val fullBody = messages.joinToString("") { it.messageBody ?: "" }
        if (fullBody.isBlank()) return

        val parsed = TransactionParser.parse(fullBody) ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getInstance(context).dao()
                val result = TransactionParser.saveWithDeduplication(dao, parsed, "SMS", fullBody)
                if (result != null && result.second == "Uncategorized") {
                    val chips = dao.getNotificationChipCategories()
                        .ifEmpty { listOf("Tea & Snacks", "Bakery & Sweets", "Local Groceries") }
                    NotifierHelper.showCategorizeNotification(
                        context = context,
                        txId = result.first,
                        amount = parsed.amount,
                        merchant = parsed.merchant,
                        type = parsed.type,
                        categories = chips
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class CategoryActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val txId = intent.getLongExtra("txId", -1L)
        val category = intent.getStringExtra("category") ?: return
        val merchant = intent.getStringExtra("merchant") ?: ""
        if (txId == -1L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getInstance(context).dao()
                dao.updateCategoryById(txId, category)
                if (merchant.isNotBlank() && merchant != "Unknown Merchant") {
                    dao.saveRule(MerchantRule(merchant.lowercase(Locale.getDefault()).trim(), category))
                }
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.cancel(txId.toInt())
            } finally {
                pendingResult.finish()
            }
        }
    }
}

object NotifierHelper {
    private const val CHANNEL_ID = "kys_quick_tag"

    fun showCategorizeNotification(
        context: Context,
        txId: Long,
        amount: Double,
        merchant: String,
        type: String,
        categories: List<String>
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Quick Category Tagging",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }

        val sign = if (type == "DEBIT") "Spent" else "Received"
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle("$sign ₹${"%.0f".format(amount)} • $merchant")
            .setContentText("Saved to Uncategorized. Tap a category to tag & remember:")
            .setAutoCancel(true)

        categories.take(3).forEachIndexed { idx, cat ->
            val actionIntent = Intent(context, CategoryActionReceiver::class.java).apply {
                putExtra("txId", txId)
                putExtra("category", cat)
                putExtra("merchant", merchant)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                (txId * 10 + idx).toInt(),
                actionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, cat, pending)
        }

        manager.notify(txId.toInt(), builder.build())
    }
}
