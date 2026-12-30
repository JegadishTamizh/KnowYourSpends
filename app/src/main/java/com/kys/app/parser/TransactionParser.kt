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

    // Built-in keywords tailored for local & offline Indian shops
    private val BUILT_IN_KEYWORDS = mapOf(
        "bakery" to "Bakery & Sweets", "sweets" to "Bakery & Sweets", "cake" to "Bakery & Sweets", "bakes" to "Bakery & Sweets", "puffs" to "Bakery & Sweets",
        "tea" to "Tea & Snacks", "coffee" to "Tea & Snacks", "chai" to "Tea & Snacks", "snacks" to "Tea & Snacks", "juice" to "Tea & Snacks", "coolbar" to "Tea & Snacks", "cafe" to "Tea & Snacks",
        "hotel" to "Small Hotels / Meals", "mess" to "Small Hotels / Meals", "bhavan" to "Small Hotels / Meals", "biryani" to "Small Hotels / Meals", "tiffin" to "Small Hotels / Meals", "restaurant" to "Small Hotels / Meals", "canteen" to "Small Hotels / Meals",
        "swiggy" to "Junk Food", "zomato" to "Junk Food", "kfc" to "Junk Food", "dominos" to "Junk Food", "pizza" to "Junk Food", "burger" to "Junk Food", "shawarma" to "Junk Food",
        "store" to "Local Groceries", "stores" to "Local Groceries", "supermarket" to "Local Groceries", "mart" to "Local Groceries", "maligai" to "Local Groceries", "kirana" to "Local Groceries", "provision" to "Local Groceries", "vegetables" to "Local Groceries", "fruits" to "Local Groceries", "milk" to "Local Groceries", "dmart" to "Local Groceries", "bigbasket" to "Local Groceries", "blinkit" to "Local Groceries", "zepto" to "Local Groceries",
        "petrol" to "Fuel", "hpcl" to "Fuel", "bpcl" to "Fuel", "indianoil" to "Fuel", "shell" to "Fuel", "fuels" to "Fuel",
        "uber" to "Travel", "ola" to "Travel", "rapido" to "Travel", "irctc" to "Travel", "redbus" to "Travel", "bus" to "Travel", "auto" to "Travel",
        "jio" to "Bills & Recharge", "airtel" to "Bills & Recharge", "tneb" to "Bills & Recharge", "electricity" to "Bills & Recharge", "recharge" to "Bills & Recharge",
        "amazon" to "Shopping", "flipkart" to "Shopping", "myntra" to "Shopping", "textile" to "Shopping",
        "apollo" to "Health", "pharmacy" to "Health", "medical" to "Health", "hospital" to "Health", "clinic" to "Health",
        "bookmyshow" to "Entertainment", "netflix" to "Entertainment", "spotify" to "Entertainment", "cinema" to "Entertainment"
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
        rawText: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Pair<Long, String>? {
        val windowStart = timestampMs - (3 * 60 * 1000L) // 3-minute deduplication window
        val recent = dao.getRecentTransactions(windowStart)

        val duplicate = recent.firstOrNull { existing ->
            kotlin.math.abs(existing.timestamp - timestampMs) <= 3 * 60 * 1000L && (
                (parsed.refNumber.isNotBlank() && existing.refNumber == parsed.refNumber) ||
                    (existing.amount == parsed.amount && existing.type == parsed.type)
                )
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
                timestamp = timestampMs
            )
        )
        return id to matchedCategory
    }
}
