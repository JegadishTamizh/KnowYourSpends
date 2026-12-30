package com.kys.app.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kys.app.data.AppDatabase
import com.kys.app.data.MerchantRule
import com.kys.app.data.QuickCategory
import com.kys.app.data.TransactionEntity
import com.kys.app.service.SmsBackfillHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val CATEGORY_PALETTE = listOf(
    Color(0xFF7C4DFF),
    Color(0xFFFF6B6B),
    Color(0xFF00BFA5),
    Color(0xFFFFB74D),
    Color(0xFF4FC3F7),
    Color(0xFFF06292),
    Color(0xFFAED581),
    Color(0xFF9575CD),
    Color(0xFFFF8A65),
    Color(0xFF4DB6AC),
    Color(0xFFBA68C8),
    Color(0xFF64B5F6)
)

fun categoryColor(category: String): Color {
    return when (category) {
        "Tea & Snacks" -> Color(0xFFFFB74D)
        "Bakery & Sweets" -> Color(0xFFF06292)
        "Local Groceries" -> Color(0xFF00BFA5)
        "Small Hotels / Meals" -> Color(0xFFFF8A65)
        "Junk Food" -> Color(0xFFFF6B6B)
        "Fuel" -> Color(0xFF4FC3F7)
        "Travel" -> Color(0xFF64B5F6)
        "Bills & Recharge" -> Color(0xFF9575CD)
        "Shopping" -> Color(0xFF7C4DFF)
        "Health" -> Color(0xFFAED581)
        "Entertainment" -> Color(0xFFBA68C8)
        "Transfers" -> Color(0xFF4DB6AC)
        else -> {
            val idx = kotlin.math.abs(category.hashCode()) % CATEGORY_PALETTE.size
            CATEGORY_PALETTE[idx]
        }
    }
}

fun monthKey(timestamp: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM", Locale.getDefault())
    return fmt.format(Date(timestamp))
}

fun monthLabel(key: String): String {
    return try {
        val inFmt = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val outFmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        val d = inFmt.parse(key)
        if (d != null) outFmt.format(d) else key
    } catch (e: Exception) {
        key
    }
}

@Composable
fun KysApp() {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    val context = LocalContext.current
    val dao = remember { AppDatabase.getInstance(context).dao() }
    val transactions by dao.getAllTransactions().collectAsState(initial = emptyList())
    val categories by dao.getAllCategories().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var showAddCash by remember { mutableStateOf(false) }
    var viewingCategoryDialog by remember { mutableStateOf<Pair<String, List<TransactionEntity>>?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    MaterialTheme(colorScheme = scheme) {
        Scaffold(
            topBar = {
                @OptIn(ExperimentalMaterial3Api::class)
                TopAppBar(
                    title = { Text("Know Your Spend's (KYS)", fontWeight = FontWeight.Bold) }
                )
            },
            floatingActionButton = {
                if (selectedTab == 0) {
                    FloatingActionButton(onClick = { showAddCash = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add Cash Spend")
                    }
                }
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                        label = { Text("History") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Setup") }
                    )
                }
            }
        ) { padding ->
            when (selectedTab) {
                0 -> HomeScreen(
                    modifier = Modifier.padding(padding),
                    transactions = transactions,
                    onTxClick = { editingTx = it },
                    onCategoryClick = { catName, list ->
                        viewingCategoryDialog = catName to list
                    }
                )
                1 -> HistoryScreen(
                    modifier = Modifier.padding(padding),
                    transactions = transactions,
                    onCategoryClick = { catName, list ->
                        viewingCategoryDialog = catName to list
                    }
                )
                else -> SettingsScreen(
                    modifier = Modifier.padding(padding),
                    categories = categories,
                    onRequestPerms = {
                        val perms = mutableListOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            perms.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        permLauncher.launch(perms.toTypedArray())
                    },
                    onOpenNotifAccess = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    onScanPastSms = {
                        scope.launch {
                            val count = withContext(Dispatchers.IO) {
                                try {
                                    SmsBackfillHelper.scanPastSms(context, 90)
                                } catch (e: Exception) {
                                    -1
                                }
                            }
                            val msg = if (count >= 0) "Imported $count transactions from past 90 days" else "Grant SMS permission first"
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    onToggleChip = { cat ->
                        scope.launch {
                            dao.upsertCategory(cat.copy(showInNotification = !cat.showInNotification))
                        }
                    },
                    onAddCategory = { name ->
                        if (name.isNotBlank()) {
                            scope.launch { dao.upsertCategory(QuickCategory(name.trim(), false)) }
                        }
                    }
                )
            }
        }

        // Category Transactions Drill-Down Dialog
        viewingCategoryDialog?.let { (catName, list) ->
            val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
            val catTotal = list.sumOf { it.amount }
            AlertDialog(
                onDismissRequest = { viewingCategoryDialog = null },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(categoryColor(catName))
                        )
                        Text("$catName (₹${"%.0f".format(catTotal)})", fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    if (list.isEmpty()) {
                        Text("No transactions under $catName.")
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(list) { tx ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewingCategoryDialog = null
                                            editingTx = tx
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(tx.merchant, fontWeight = FontWeight.SemiBold)
                                            Text("${tx.source} • ${fmt.format(Date(tx.timestamp))}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(
                                            text = "-₹${"%.0f".format(tx.amount)}",
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFFF6B6B)
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewingCategoryDialog = null }) { Text("Close") }
                }
            )
        }

        // Edit & Delete Transaction Dialog
        editingTx?.let { tx ->
            var editMerchant by remember(tx.id) { mutableStateOf(tx.merchant) }
            var editAmount by remember(tx.id) { mutableStateOf(tx.amount.toString().removeSuffix(".0")) }
            var editCategory by remember(tx.id) { mutableStateOf(tx.category) }

            AlertDialog(
                onDismissRequest = { editingTx = null },
                title = { Text("Edit Transaction") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editMerchant,
                            onValueChange = { editMerchant = it },
                            label = { Text("Shop / Merchant") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editAmount,
                            onValueChange = { editAmount = it },
                            label = { Text("Amount (₹)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Category: $editCategory", style = MaterialTheme.typography.labelLarge)
                        LazyColumn(modifier = Modifier.heightIn(max = 150.dp)) {
                            items(categories) { cat ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editCategory = cat.name }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(categoryColor(cat.name))
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (editCategory == cat.name) "✓ ${cat.name}" else cat.name)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val amt = editAmount.toDoubleOrNull() ?: tx.amount
                        val cleanMerchant = editMerchant.trim().ifBlank { tx.merchant }
                        scope.launch {
                            dao.updateTransaction(
                                tx.copy(
                                    merchant = cleanMerchant,
                                    amount = amt,
                                    category = editCategory
                                )
                            )
                            if (cleanMerchant != "Unknown Merchant") {
                                dao.saveRule(
                                    MerchantRule(cleanMerchant.lowercase(Locale.getDefault()).trim(), editCategory)
                                )
                            }
                            editingTx = null
                        }
                    }) { Text("Save") }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    dao.deleteTransactionById(tx.id)
                                    editingTx = null
                                    Toast.makeText(context, "Transaction deleted", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF6B6B))
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                        TextButton(onClick = { editingTx = null }) { Text("Cancel") }
                    }
                }
            )
        }

        if (showAddCash) {
            var amountText by remember { mutableStateOf("") }
            var merchantText by remember { mutableStateOf("") }
            var selectedCat by remember { mutableStateOf(categories.firstOrNull()?.name ?: "Tea & Snacks") }

            AlertDialog(
                onDismissRequest = { showAddCash = false },
                title = { Text("Add Cash Spend") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = { Text("Amount (₹)") }
                        )
                        OutlinedTextField(
                            value = merchantText,
                            onValueChange = { merchantText = it },
                            label = { Text("Shop name (e.g. Tea shop)") }
                        )
                        Text("Category: $selectedCat", style = MaterialTheme.typography.labelLarge)
                        LazyColumn(modifier = Modifier.heightIn(max = 160.dp)) {
                            items(categories) { cat ->
                                TextButton(onClick = { selectedCat = cat.name }) {
                                    Text(if (selectedCat == cat.name) "✓ ${cat.name}" else cat.name)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val amt = amountText.toDoubleOrNull()
                        if (amt != null && amt > 0.0) {
                            scope.launch {
                                dao.insertTransaction(
                                    TransactionEntity(
                                        amount = amt,
                                        type = "DEBIT",
                                        merchant = merchantText.ifBlank { selectedCat },
                                        category = selectedCat,
                                        source = "CASH",
                                        rawMessage = "Manual cash entry"
                                    )
                                )
                                showAddCash = false
                            }
                        }
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showAddCash = false }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
fun CategoryPieChartCard(byCategory: List<Map.Entry<String, Double>>, totalSpent: Double) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Category Pie Chart", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Canvas(modifier = Modifier.size(140.dp)) {
                    var startAngle = -90f
                    byCategory.forEach { (cat, sum) ->
                        val sweep = if (totalSpent > 0) ((sum / totalSpent) * 360f).toFloat() else 0f
                        drawArc(
                            color = categoryColor(cat),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = true
                        )
                        startAngle += sweep
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    byCategory.forEach { (cat, sum) ->
                        val pct = if (totalSpent > 0) ((sum / totalSpent) * 100).toInt() else 0
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(categoryColor(cat))
                            )
                            Text(
                                text = "$cat ($pct%)",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryBarCard(
    byCategory: List<Map.Entry<String, Double>>,
    totalSpent: Double,
    title: String = "Where Your Money Goes (Tap to view)",
    onCategoryClick: (String) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            byCategory.forEach { (cat, sum) ->
                val pct = if (totalSpent > 0) (sum / totalSpent).toFloat() else 0f
                val color = categoryColor(cat)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onCategoryClick(cat) }
                        .padding(vertical = 4.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(cat, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("₹${"%.0f".format(sum)} (${(pct * 100).toInt()}%)", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { pct.coerceIn(0f, 1f) },
                        color = color,
                        trackColor = color.copy(alpha = 0.2f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    modifier: Modifier,
    transactions: List<TransactionEntity>,
    onTxClick: (TransactionEntity) -> Unit,
    onCategoryClick: (String, List<TransactionEntity>) -> Unit
) {
    var selectedFilter by remember { mutableStateOf("Total") }
    val filters = listOf("Total", "Month", "Weekly")

    val filteredTransactions = remember(transactions, selectedFilter) {
        val now = Calendar.getInstance()
        when (selectedFilter) {
            "Weekly" -> {
                val cutoff = System.currentTimeMillis() - (7L * 24L * 60L * 60L * 1000L)
                transactions.filter { it.timestamp >= cutoff }
            }
            "Month" -> {
                val curKey = monthKey(now.timeInMillis)
                transactions.filter { monthKey(it.timestamp) == curKey }
            }
            else -> transactions
        }
    }

    val totalSpent = filteredTransactions.filter { it.type == "DEBIT" }.sumOf { it.amount }
    val totalIncome = filteredTransactions.filter { it.type == "CREDIT" }.sumOf { it.amount }
    val uncategorizedCount = filteredTransactions.count { it.category == "Uncategorized" }
    val debits = filteredTransactions.filter { it.type == "DEBIT" }

    val byCategory = debits.groupBy { it.category }
        .mapValues { (_, list) -> list.sumOf { it.amount } }
        .entries
        .sortedByDescending { it.value }

    val topLeaks = debits.groupBy { it.merchant }
        .mapValues { (_, list) -> list.size to list.sumOf { it.amount } }
        .entries
        .sortedByDescending { it.value.second }
        .take(5)

    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { label ->
                    FilterChip(
                        selected = selectedFilter == label,
                        onClick = { selectedFilter = label },
                        label = { Text(label) }
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("$selectedFilter Spent", style = MaterialTheme.typography.labelLarge)
                    Text("₹${"%.0f".format(totalSpent)}", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("Received: ₹${"%.0f".format(totalIncome)}  •  Uncategorized: $uncategorizedCount")
                }
            }
        }

        if (byCategory.isNotEmpty()) {
            item {
                CategoryBarCard(
                    byCategory = byCategory,
                    totalSpent = totalSpent,
                    onCategoryClick = { catName ->
                        onCategoryClick(catName, debits.filter { it.category == catName })
                    }
                )
            }
            item {
                CategoryPieChartCard(byCategory = byCategory, totalSpent = totalSpent)
            }
        }

        if (topLeaks.isNotEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Top Shops / Repeat Leaks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        topLeaks.forEach { (merchant, pair) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("$merchant (${pair.first}x)", style = MaterialTheme.typography.bodyMedium)
                                Text("₹${"%.0f".format(pair.second)}", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Recent Transactions (Tap to edit / delete)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        if (filteredTransactions.isEmpty()) {
            item {
                Text("No transactions for $selectedFilter yet. Open 'Setup' to scan past SMS or tap + to add cash.")
            }
        } else {
            items(filteredTransactions) { tx ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onTxClick(tx) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.merchant, fontWeight = FontWeight.SemiBold)
                            Text("${tx.category} • ${tx.source} • ${fmt.format(Date(tx.timestamp))}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            text = "${if (tx.type == "DEBIT") "-" else "+"}₹${"%.0f".format(tx.amount)}",
                            fontWeight = FontWeight.Bold,
                            color = if (tx.type == "DEBIT") Color(0xFFFF6B6B) else Color(0xFF4CD964)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    modifier: Modifier,
    transactions: List<TransactionEntity>,
    onCategoryClick: (String, List<TransactionEntity>) -> Unit
) {
    val groupedByMonth = remember(transactions) {
        transactions.groupBy { monthKey(it.timestamp) }
            .toSortedMap(compareByDescending { it })
    }
    val monthKeys = groupedByMonth.keys.toList()
    var selectedMonth by remember(monthKeys) { mutableStateOf(monthKeys.firstOrNull()) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Monthly History & Comparison", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("All past months are stored offline on your device.", style = MaterialTheme.typography.bodySmall)
        }

        if (monthKeys.isEmpty()) {
            item {
                Text("No monthly data yet. Open 'Setup' and tap 'Scan Past 90 Days SMS' to import previous months.")
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    monthKeys.take(4).forEach { key ->
                        FilterChip(
                            selected = selectedMonth == key,
                            onClick = { selectedMonth = key },
                            label = { Text(monthLabel(key).substringBefore(" ").take(3) + " " + key.take(4)) }
                        )
                    }
                }
            }

            selectedMonth?.let { curKey ->
                val list = groupedByMonth[curKey].orEmpty()
                val debits = list.filter { it.type == "DEBIT" }
                val totalSpent = debits.sumOf { it.amount }
                val totalIncome = list.filter { it.type == "CREDIT" }.sumOf { it.amount }
                val byCategory = debits.groupBy { it.category }
                    .mapValues { (_, items) -> items.sumOf { it.amount } }
                    .entries
                    .sortedByDescending { it.value }

                val idx = monthKeys.indexOf(curKey)
                val prevKey = monthKeys.getOrNull(idx + 1)
                val prevSpent = prevKey?.let { pk ->
                    groupedByMonth[pk].orEmpty().filter { it.type == "DEBIT" }.sumOf { it.amount }
                }

                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(monthLabel(curKey), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("₹${"%.0f".format(totalSpent)} spent", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text("Received: ₹${"%.0f".format(totalIncome)}  •  ${debits.size} spends")
                            if (prevSpent != null) {
                                val diff = totalSpent - prevSpent
                                val diffText = if (diff >= 0) "+₹${"%.0f".format(diff)} more" else "₹${"%.0f".format(-diff)} less"
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "vs ${monthLabel(prevKey)}: $diffText",
                                    color = if (diff >= 0) Color(0xFFFF6B6B) else Color(0xFF4CD964),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                if (byCategory.isNotEmpty()) {
                    item {
                        CategoryBarCard(
                            byCategory = byCategory,
                            totalSpent = totalSpent,
                            title = "${monthLabel(curKey)} Breakdown (Tap to view)",
                            onCategoryClick = { catName ->
                                onCategoryClick(catName, debits.filter { it.category == catName })
                            }
                        )
                    }
                    item {
                        CategoryPieChartCard(byCategory = byCategory, totalSpent = totalSpent)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    modifier: Modifier,
    categories: List<QuickCategory>,
    onRequestPerms: () -> Unit,
    onOpenNotifAccess: () -> Unit,
    onScanPastSms: () -> Unit,
    onToggleChip: (QuickCategory) -> Unit,
    onAddCategory: (String) -> Unit
) {
    var newCat by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("1. Offline Permissions Setup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Button(onClick = onRequestPerms, modifier = Modifier.fillMaxWidth()) {
                Text("Grant SMS & Notification Permissions")
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = onOpenNotifAccess, modifier = Modifier.fillMaxWidth()) {
                Text("Enable Notification Access (UPI Apps)")
            }
            Spacer(Modifier.height(6.dp))
            Button(onClick = onScanPastSms, modifier = Modifier.fillMaxWidth()) {
                Text("Scan Past 90 Days SMS")
            }
        }
        item {
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("2. Notification Action Chips (Pick up to 3)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newCat,
                    onValueChange = { newCat = it },
                    label = { Text("Add category") },
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { onAddCategory(newCat); newCat = "" }, modifier = Modifier.align(Alignment.CenterVertically)) {
                    Text("Add")
                }
            }
        }
        items(categories) { cat ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(categoryColor(cat.name))
                    )
                    Text(cat.name)
                }
                Switch(checked = cat.showInNotification, onCheckedChange = { onToggleChip(cat) })
            }
        }
    }
}
