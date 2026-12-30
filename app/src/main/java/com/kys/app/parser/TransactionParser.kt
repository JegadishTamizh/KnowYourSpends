package com.kys.app.parser

import com.kys.app.data.KysDao
import com.kys.app.data.TransactionEntity
import java.util.Locale

data class ParsedAlert(
    val amount: Double,
    val type: String,
    val merchant: String,
    val refNumber: String,
    val accountHint: String
)

object TransactionParser {

    private val IGNORE_KEYWORDS = listOf("otp", "one time password", "verification code", "login code", "due on", "bill generated")
    private val DEBIT_KEYWORDS = listOf("debited", "spent", "paid", "sent", "withdrawn", "purchase", "payment of")
    private val CREDIT_KEYWORDS = listOf("credited", "received", "refund", "reversed", "deposited", "cashback")

    private val AMOUNT_REGEX = Regex("""(?:rs\.?|inr|₹)\s*([0-9]+(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
    private val UTR_REGEX = Regex("""(?:upi|utr|ref(?:erence)?(?:\s*no\.?)?)[:/\s#-]*([a-zA-Z0-9]{8,18})""", RegexOption.IGNORE_CASE)
    private val ACCOUNT_REGEX = Regex("""(?:a/c|acct|account|card)\s*(?:no\.?|xx+|x|\*)*\s*([0-9]{3,4})""", RegexOption.IGNORE_CASE)
    private val MERCHANT_PATTERNS = listOf(
        Regex("""(?:paid to|sent to|to)\s+([A-Za-z0-9 &._'-]{2,35})""", RegexOption.IGNORE_CASE),
        Regex("""(?:at|info[:\s]+upi/[^/]+/)\s*([A-Za-z0-9 &._'-]{2,35})""", RegexOption.IGNORE_CASE),
        Regex("""(?:from)\s+([A-Za-z0-9 &._'-]{2,35})""", RegexOption.IGNORE_CASE)
    )

    private val BUILT_IN_KEYWORDS = mapOf(
        "swiggy" to "Food", "zomato" to "Food", "restaurant" to "Food", "cafe" to "Food", "tea" to "Food",
        "petrol" to "Fuel", "hpcl" to "Fuel", "bpcl" to "Fuel", "indianoil" to "Fuel", "shell" to "Fuel",
        "uber" to "Travel", "ola" to "Travel", "rapido" to "Travel", "irctc" to "Travel", "redbus" to "Travel",
        "bigbasket" to "Groceries", "blinkit" to "Groceries", "zepto" to "Groceries", "dmart" to "Groceries", "supermarket" to "Groceries",
        "jio" to "Bills & Recharge", "airtel" to "Bills & Recharge", "tneb" to "Bills & Recharge", "electricity" to "Bills & Recharge",
        "amazon" to "Shopping", "flipkart" to "Shopping", "myntra" to "Shopping",
        "apollo" to "Health", "pharmacy" to "Health", "hospital" to "Health",
        "bookmyshow" to "Entertainment", "netflix" to "Entertainment", "spotify" to "Entertainment"
    )

    fun parse(text: String): ParsedAlert? {
        val lower = text.lowercase(Locale.getDefault())
        if (IGNORE_KEYWORDS.any { lower.contains(it) }) return null

        val isDebit = DEBIT_KEYWORDS.any { lower.contains(it) }
        val isCredit = CREDIT_KEYWORDS.any { lower.contains(it) }
        if (!isDebit && !isCredit) return null

        val amountMatch = AMOUNT_REGEX.find(text) ?: return null
        val amount = amountMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        if (amount <= 0.0) return null

        val type = if (isDebit) "DEBIT" else "CREDIT"
        val ref = UTR_REGEX.find(text)?.groupValues?.get(1)?.trim() ?: ""
        val account = ACCOUNT_REGEX.find(text)?.groupValues?.get(1)?.trim() ?: ""

        var merchant = "Unknown Merchant"
        for (pattern in MERCHANT_PATTERNS) {
            val found = pattern.find(text)?.groupValues?.get(1)?.trim()
            if (!found.isNullOrBlank()) {
                merchant = found.replace(Regex("""\s+(on|via|using|ref|utr|avl|bal).*""", RegexOption.IGNORE_CASE), "").trim()
                if (merchant.length >= 2) break
            }
        }

        return ParsedAlert(
            amount = amount,
            type = type,
            merchant = merchant.ifBlank { "Unknown Merchant" },
            refNumber = ref,
            accountHint = account
        )
    }

    suspend fun saveWithDeduplication(
        dao: KysDao,
        parsed: ParsedAlert,
        source: String,
        rawText: String
    ): Pair<Long, String>? {
        val now = System.currentTimeMillis()
        val windowStart = now - (3 * 60 * 1000L) // 3-minute deduplication window
        val recent = dao.getRecentTransactions(windowStart)

        val duplicate = recent.firstOrNull { existing ->
            (parsed.refNumber.isNotBlank() && existing.refNumber == parsed.refNumber) ||
                (existing.amount == parsed.amount && existing.type == parsed.type)
        }

        if (duplicate != null) {
            val betterMerchant = if (duplicate.merchant == "Unknown Merchant" && parsed.merchant != "Unknown Merchant") {
                parsed.merchant
            } else duplicate.merchant
            val betterRef = duplicate.refNumber.ifBlank { parsed.refNumber }
            val betterAcc = duplicate.accountHint.ifBlank { parsed.accountHint }
            dao.updateTransaction(duplicate.copy(merchant = betterMerchant, refNumber = betterRef, accountHint = betterAcc))
            return null
        }

        val normalizedKey = parsed.merchant.lowercase(Locale.getDefault()).trim()
        val learnedRule = dao.getRule(normalizedKey)
        val matchedCategory = learnedRule?.category
            ?: BUILT_IN_KEYWORDS.entries.firstOrNull { normalizedKey.contains(it.key) }?.value
            ?: "Uncategorized"

        val id = dao.insertTransaction(
            TransactionEntity(
                amount = parsed.amount,
                type = parsed.type,
                merchant = parsed.merchant,
                category = matchedCategory,
                accountHint = parsed.accountHint,
                refNumber = parsed.refNumber,
                source = source,
                rawMessage = rawText,
                timestamp = now
            )
        )
        return id to matchedCategory
    }
}
