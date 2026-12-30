package com.kys.app.service

import android.content.Context
import android.provider.Telephony
import com.kys.app.data.AppDatabase
import com.kys.app.parser.TransactionParser

object SmsBackfillHelper {
    suspend fun scanPastSms(context: Context, days: Int = 90): Int {
        val dao = AppDatabase.getInstance(context).dao()
        val sinceMs = System.currentTimeMillis() - (days.toLong() * 24L * 60L * 60L * 1000L)
        val uri = Telephony.Sms.Inbox.CONTENT_URI
        val projection = arrayOf(Telephony.Sms.BODY, Telephony.Sms.DATE)
        val selection = "${Telephony.Sms.DATE} >= ?"
        val args = arrayOf(sinceMs.toString())

        var imported = 0
        context.contentResolver.query(uri, projection, selection, args, "${Telephony.Sms.DATE} ASC")?.use { cursor ->
            val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
            val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
            while (cursor.moveToNext()) {
                val body = if (bodyIdx >= 0) cursor.getString(bodyIdx) ?: "" else ""
                val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()
                val parsed = TransactionParser.parse(body) ?: continue
                val res = TransactionParser.saveWithDeduplication(dao, parsed, "SMS", body, date)
                if (res != null) imported++
            }
        }
        return imported
    }
}
