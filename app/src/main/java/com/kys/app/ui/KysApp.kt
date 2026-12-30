package com.kys.app.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import java.util.Date
import java.util.Locale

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
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Setup & Chips") }
                    )
                }
            }
        ) { padding ->
            if (selectedTab == 0) {
                HomeScreen(
                    modifier = Modifier.padding(padding),
                    transactions = transactions,
                    onTxClick = { editingTx = it }
                )
            } else {
                SettingsScreen(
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
                                    SmsBackfillHelper.scanPastSms(context, 30)
                                } catch (e: Exception) {
                                    -1
                                }
                            }
                            val msg = if (count >= 0) "Imported $count transactions from past 30 days" else "Grant SMS permission first"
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

        editingTx?.let { tx ->
            AlertDialog(
                onDismissRequest = { editingTx = null },
                title = { Text("Categorize ${tx.merchant}") },
                text = {
                    LazyColumn {
                        items(categories) { cat ->
                            ListItem(
                                headlineContent = { Text(cat.name) },
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        dao.updateCategoryById(tx.id, cat.name)
                                        if (tx.merchant != "Unknown Merchant") {
                                            dao.saveRule(
                                                MerchantRule(tx.merchant.lowercase(Locale.getDefault()).trim(), cat.name)
                                            )
                                        }
                                        editingTx = null
                                    }
                                }
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { editingTx = null }) { Text("Close") }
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
fun HomeScreen(
    modifier: Modifier,
    transactions: List<TransactionEntity>,
    onTxClick: (TransactionEntity) -> Unit
) {
    val totalSpent = transactions.filter { it.type == "DEBIT" }.sumOf { it.amount }
    val totalIncome = transactions.filter { it.type == "CREDIT" }.sumOf { it.amount }
    val uncategorizedCount = transactions.count { it.category == "Uncategorized" }
    val debits = transactions.filter { it.type == "DEBIT" }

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
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Total Spent", style = MaterialTheme.typography.labelLarge)
                    Text("₹${"%.0f".format(totalSpent)}", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("Received: ₹${"%.0f".format(totalIncome)}  •  Uncategorized: $uncategorizedCount")
                }
            }
        }

        if (byCategory.isNotEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Where Your Money Goes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        byCategory.forEach { (cat, sum) ->
                            val pct = if (totalSpent > 0) (sum / totalSpent).toFloat() else 0f
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(cat, style = MaterialTheme.typography.bodyMedium)
                                    Text("₹${"%.0f".format(sum)} (${(pct * 100).toInt()}%)", fontWeight = FontWeight.SemiBold)
                                }
                                LinearProgressIndicator(
                                    progress = { pct.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp)
                                )
                            }
                        }
                    }
                }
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
            Text("Recent Transactions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        if (transactions.isEmpty()) {
            item {
                Text("No transactions yet. Open 'Setup & Chips' to grant permissions or tap 'Scan Past 30 Days SMS'.")
            }
        } else {
            items(transactions) { tx ->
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
                Text("Scan Past 30 Days SMS")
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
                Text(cat.name)
                Switch(checked = cat.showInNotification, onCheckedChange = { onToggleChip(cat) })
            }
        }
    }
}
