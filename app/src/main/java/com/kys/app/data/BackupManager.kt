package com.kys.app.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter

object BackupManager {

    suspend fun exportJson(context: Context, uri: Uri): Int {
        val dao = AppDatabase.getInstance(context).dao()
        val txs = dao.getAllTransactionsOnce()
        val rules = dao.getAllRulesOnce()
        val cats = dao.getAllCategoriesOnce()

        val root = JSONObject().apply {
            put("app", "Know Your Spend's (KYS)")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())

            put("transactions", JSONArray().apply {
                txs.forEach { tx ->
                    put(JSONObject().apply {
                        put("amount", tx.amount)
                        put("type", tx.type)
                        put("merchant", tx.merchant)
                        put("category", tx.category)
                        put("accountHint", tx.accountHint)
                        put("refNumber", tx.refNumber)
                        put("source", tx.source)
                        put("rawMessage", tx.rawMessage)
                        put("timestamp", tx.timestamp)
                    })
                }
            })

            put("rules", JSONArray().apply {
                rules.forEach { r ->
                    put(JSONObject().apply {
                        put("merchantKey", r.merchantKey)
                        put("category", r.category)
                    })
                }
            })

            put("categories", JSONArray().apply {
                cats.forEach { c ->
                    put(JSONObject().apply {
                        put("name", c.name)
                        put("showInNotification", c.showInNotification)
                    })
                }
            })
        }

        context.contentResolver.openOutputStream(uri)?.use { out ->
            OutputStreamWriter(out, Charsets.UTF_8).use { writer ->
                writer.write(root.toString(2))
            }
        }
        return txs.size
    }

    suspend fun exportCsv(context: Context, uri: Uri): Int {
        val dao = AppDatabase.getInstance(context).dao()
        val txs = dao.getAllTransactionsOnce()

        fun esc(s: String): String = """ + s.replace(""", """") + """

        context.contentResolver.openOutputStream(uri)?.use { out ->
            OutputStreamWriter(out, Charsets.UTF_8).use { writer ->
                writer.write("timestamp,type,amount,merchant,category,source,accountHint,refNumber
")
                txs.forEach { tx ->
                    writer.write(
                        listOf(
                            tx.timestamp.toString(),
                            esc(tx.type),
                            tx.amount.toString(),
                            esc(tx.merchant),
                            esc(tx.category),
                            esc(tx.source),
                            esc(tx.accountHint),
                            esc(tx.refNumber)
                        ).joinToString(",") + "
"
                    )
                }
            }
        }
        return txs.size
    }

    suspend fun importJson(context: Context, uri: Uri): Int {
        val content = context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        } ?: return 0

        val root = JSONObject(content)
        val dao = AppDatabase.getInstance(context).dao()

        val catsArr = root.optJSONArray("categories")
        if (catsArr != null) {
            for (i in 0 until catsArr.length()) {
                val obj = catsArr.getJSONObject(i)
                val name = obj.optString("name").trim()
                if (name.isNotEmpty()) {
                    dao.upsertCategory(
                        QuickCategory(
                            name = name,
                            showInNotification = obj.optBoolean("showInNotification", false)
                        )
                    )
                }
            }
        }

        val rulesArr = root.optJSONArray("rules")
        if (rulesArr != null) {
            for (i in 0 until rulesArr.length()) {
                val obj = rulesArr.getJSONObject(i)
                val key = obj.optString("merchantKey").trim()
                val cat = obj.optString("category").trim()
                if (key.isNotEmpty() && cat.isNotEmpty()) {
                    dao.saveRule(MerchantRule(key, cat))
                }
            }
        }

        val txArr = root.optJSONArray("transactions") ?: return 0
        val existing = dao.getAllTransactionsOnce()
        var imported = 0

        for (i in 0 until txArr.length()) {
            val obj = txArr.getJSONObject(i)
            val amount = obj.optDouble("amount", 0.0)
            val type = obj.optString("type", "DEBIT")
            val merchant = obj.optString("merchant", "Unknown Merchant")
            val category = obj.optString("category", "Uncategorized")
            val accountHint = obj.optString("accountHint", "")
            val refNumber = obj.optString("refNumber", "")
            val source = obj.optString("source", "IMPORT")
            val rawMessage = obj.optString("rawMessage", "")
            val timestamp = obj.optLong("timestamp", System.currentTimeMillis())

            if (amount <= 0.0) continue

            val alreadyExists = existing.any {
                it.timestamp == timestamp && it.amount == amount && it.merchant == merchant
            }
            if (!alreadyExists) {
                dao.insertTransaction(
                    TransactionEntity(
                        amount = amount,
                        type = type,
                        merchant = merchant,
                        category = category,
                        accountHint = accountHint,
                        refNumber = refNumber,
                        source = source,
                        rawMessage = rawMessage,
                        timestamp = timestamp
                    )
                )
                imported++
            }
        }
        return imported
    }
}
