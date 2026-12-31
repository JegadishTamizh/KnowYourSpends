package com.kys.app.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kys.app.data.AppDatabase
import com.kys.app.data.BackupManager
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

private val EmeraldPrimary = Color(0xFF00D09C)
private val CoralDebit = Color(0xFFFF6B6B)
private val MintCredit = Color(0xFF2CE59B)
private val ObsidianBg = Color(0xFF0C0F14)
private val SurfaceDark = Color(0xFF161B22)
private val SurfaceElevated = Color(0xFF1E2530)
private val BorderSubtle = Color(0xFF2A3240)
private val TextMutedDark = Color(0xFF8B949E)

private val KysDarkColors = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF042119),
    secondary = Color(0xFF7C4DFF),
    background = ObsidianBg,
    surface = SurfaceDark,
    surfaceVariant = SurfaceElevated,
    onBackground = Color(0xFFF0F6FC),
    onSurface = Color(0xFFF0F6FC),
    onSurfaceVariant = TextMutedDark,
    outlineVariant = BorderSubtle
)

private val KysLightColors = lightColorScheme(
    primary = Color(0xFF008F6B),
    onPrimary = Color.White,
    secondary = Color(0xFF6200EE),
    background = Color(0xFFF4F6F9),
    surface = Color.White,
    surfaceVariant = Color(0xFFEBEEF3),
    onBackground = Color(0xFF111827),
    onSurface = Color(0xFF111827),
    onSurfaceVariant = Color(0xFF6B7280),
    outlineVariant = Color(0xFFE5E7EB)
)

private val CATEGORY_PALETTE = listOf(
    Color(0xFF7C4DFF),
    Color(0xFFFF6B6B),
    Color(0xFF00D09C),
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

fun categoryColor(category: String): Color = when (category) {
    "Tea & Snacks" -> Color(0xFFFFB74D)
    "Bakery & Sweets" -> Color(0xFFF06292)
    "Local Groceries" -> Color(0xFF00D09C)
    "Small Hotels / Meals" -> Color(0xFFFF8A65)
    "Junk Food" -> Color(0xFFFF6B6B)
    "Fuel" -> Color(0xFF4FC3F7)
    "Travel" -> Color(0xFF64B5F6)
    "Bills & Recharge" -> Color(0xFF9575CD)
    "Shopping" -> Color(0xFF7C4DFF)
    "Health" -> Color(0xFFAED581)
    "Entertainment" -> Color(0xFFBA68C8)
    "Transfers" -> Color(0xFF4DB6AC)
    else -> CATEGORY_PALETTE[kotlin.math.abs(category.hashCode()) % CATEGORY_PALETTE.size]
}

fun categoryIcon(category: String): ImageVector = when (category) {
    "Tea & Snacks" -> Icons.Outlined.LocalCafe
    "Bakery & Sweets" -> Icons.Outlined.Cake
    "Local Groceries" -> Icons.Outlined.ShoppingBasket
    "Small Hotels / Meals" -> Icons.Outlined.Restaurant
    "Junk Food" -> Icons.Outlined.Fastfood
    "Fuel" -> Icons.Outlined.LocalGasStation
    "Travel" -> Icons.Outlined.DirectionsBus
    "Bills & Recharge" -> Icons.Outlined.ReceiptLong
    "Shopping" -> Icons.Outlined.ShoppingBag
    "Health" -> Icons.Outlined.MedicalServices
    "Entertainment" -> Icons.Outlined.Movie
    "Transfers" -> Icons.Outlined.SwapHoriz
    else -> Icons.Outlined.Category
}

fun monthKey(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(timestamp))

fun monthLabel(key: String): String = try {
    val inFmt = SimpleDateFormat("yyyy-MM", Locale.getDefault())
    val outFmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    inFmt.parse(key)?.let { outFmt.format(it) } ?: key
} catch (e: Exception) {
    key
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KysApp() {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) KysDarkColors else KysLightColors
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

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val count = withContext(Dispatchers.IO) {
                    try { BackupManager.exportJson(context, uri) } catch (_: Exception) { -1 }
                }
                val msg = if (count >= 0) "Exported $count transactions to JSON" else "JSON export failed"
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val count = withContext(Dispatchers.IO) {
                    try { BackupManager.exportCsv(context, uri) } catch (_: Exception) { -1 }
                }
                val msg = if (count >= 0) "Exported $count transactions to CSV" else "CSV export failed"
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val count = withContext(Dispatchers.IO) {
                    try { BackupManager.importJson(context, uri) } catch (_: Exception) { -1 }
                }
                val msg = if (count >= 0) "Imported $count new transactions" else "JSON import failed"
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    MaterialTheme(colorScheme = scheme) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(EmeraldPrimary, Color(0xFF7C4DFF))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "₹",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                            }
                            Column {
                                Text(
                                    "Know Your Spend's",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "100% Offline • KYS v3.1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                AnimatedVisibility(
                    visible = selectedTab == 0,
                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    ExtendedFloatingActionButton(
                        onClick = { showAddCash = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(16.dp),
                        icon = { Icon(Icons.Default.Add, contentDescription = "Add Cash Spend") },
                        text = { Text("Add Cash", fontWeight = FontWeight.SemiBold) }
                    )
                }
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = {
                            Icon(
                                if (selectedTab == 0) Icons.Filled.Home else Icons.Outlined.Home,
                                contentDescription = null
                            )
                        },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = {
                            Icon(
                                if (selectedTab == 1) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth,
                                contentDescription = null
                            )
                        },
                        label = { Text("History") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = {
                            Icon(
                                if (selectedTab == 2) Icons.Filled.Settings else Icons.Outlined.Settings,
                                contentDescription = null
                            )
                        },
                        label = { Text("Setup") }
                    )
                }
            }
        ) { padding ->
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { if (targetState > initialState) 40 else -40 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { if (targetState > initialState) -40 else 40 })
                },
                label = "tab_transition"
            ) { tab ->
                when (tab) {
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
                        onExportJson = {
                            val stamp = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
                            exportJsonLauncher.launch("kys-backup-$stamp.json")
                        },
                        onImportJson = {
                            importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onExportCsv = {
                            val stamp = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
                            exportCsvLauncher.launch("kys-expenses-$stamp.csv")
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
        }

        viewingCategoryDialog?.let { (catName, list) ->
            val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
            val catTotal = list.sumOf { it.amount }
            AlertDialog(
                containerColor = MaterialTheme.colorScheme.surface,
                onDismissRequest = { viewingCategoryDialog = null },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CategoryIconBadge(catName, size = 36)
                        Column {
                            Text(catName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "₹${"%.0f".format(catTotal)} • ${list.size} items",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                                TransactionRowCard(
                                    tx = tx,
                                    formattedDate = fmt.format(Date(tx.timestamp)),
                                    onClick = {
                                        viewingCategoryDialog = null
                                        editingTx = tx
                                    }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewingCategoryDialog = null }) { Text("Close") }
                }
            )
        }

        editingTx?.let { tx ->
            var editMerchant by remember(tx.id) { mutableStateOf(tx.merchant) }
            var editAmount by remember(tx.id) { mutableStateOf(tx.amount.toString().removeSuffix(".0")) }
            var editCategory by remember(tx.id) { mutableStateOf(tx.category) }

            AlertDialog(
                containerColor = MaterialTheme.colorScheme.surface,
                onDismissRequest = { editingTx = null },
                title = { Text("Edit Transaction", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = editMerchant,
                            onValueChange = { editMerchant = it },
                            label = { Text("Shop / Merchant") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editAmount,
                            onValueChange = { editAmount = it },
                            label = { Text("Amount (₹)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Category: $editCategory",
                            style = MaterialTheme.typography.labelLarge,
                            color = categoryColor(editCategory)
                        )
                        LazyColumn(modifier = Modifier.heightIn(max = 150.dp)) {
                            items(categories) { cat ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { editCategory = cat.name }
                                        .padding(vertical = 8.dp, horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryIconBadge(cat.name, size = 26)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        cat.name,
                                        fontWeight = if (editCategory == cat.name) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (editCategory == cat.name) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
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
                        }
                    ) { Text("Save") }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    dao.deleteTransactionById(tx.id)
                                    editingTx = null
                                    Toast.makeText(context, "Transaction deleted", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = CoralDebit)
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
                containerColor = MaterialTheme.colorScheme.surface,
                onDismissRequest = { showAddCash = false },
                title = { Text("Add Cash Spend", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = { Text("Amount (₹)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = merchantText,
                            onValueChange = { merchantText = it },
                            label = { Text("Shop name (e.g. Aroma Bakery)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Category: $selectedCat",
                            style = MaterialTheme.typography.labelLarge,
                            color = categoryColor(selectedCat)
                        )
                        LazyColumn(modifier = Modifier.heightIn(max = 160.dp)) {
                            items(categories) { cat ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedCat = cat.name }
                                        .padding(vertical = 8.dp, horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryIconBadge(cat.name, size = 26)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        cat.name,
                                        fontWeight = if (selectedCat == cat.name) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selectedCat == cat.name) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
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
                        }
                    ) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showAddCash = false }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
fun CategoryIconBadge(category: String, size: Int = 40) {
    val color = categoryColor(category)
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.3f).dp))
            .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size((size * 0.52f).dp)
        )
    }
}

@Composable
fun HeroSummaryCard(
    title: String,
    totalSpent: Double,
    totalIncome: Double,
    uncategorizedCount: Int,
    comparisonText: String? = null,
    comparisonIsMore: Boolean = false
) {
    val animatedSpent by animateFloatAsState(
        targetValue = totalSpent.toFloat(),
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "spent_counter"
    )
    val animatedIncome by animateFloatAsState(
        targetValue = totalIncome.toFloat(),
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "income_counter"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1A2536), Color(0xFF0E1D24))
                )
            )
            .border(1.dp, EmeraldPrimary.copy(alpha = 0.25f), RoundedCornerShape(24.dp))
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF9FB3C8)
                )
                if (uncategorizedCount > 0) {
                    Surface(
                        color = Color(0xFFFFB74D).copy(alpha = 0.2f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            "$uncategorizedCount uncategorized",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFB74D),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Text(
                "₹${"%.0f".format(animatedSpent)}",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = MintCredit,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        "Received ₹${"%.0f".format(animatedIncome)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MintCredit,
                        fontWeight = FontWeight.Medium
                    )
                }
                comparisonText?.let {
                    Text(
                        "•  $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (comparisonIsMore) CoralDebit else MintCredit,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun AnimatedDonutChartCard(byCategory: List<Map.Entry<String, Double>>, totalSpent: Double) {
    var trigger by remember(totalSpent, byCategory.size) { mutableFloatStateOf(0f) }
    LaunchedEffect(totalSpent, byCategory.size) { trigger = 1f }
    val animatedSweep by animateFloatAsState(
        targetValue = trigger,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "donut_arc"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "Spending Breakdown",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(modifier = Modifier.size(144.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(132.dp)) {
                        val strokeWidth = 22.dp.toPx()
                        var startAngle = -90f
                        byCategory.forEach { (cat, sum) ->
                            val rawSweep = if (totalSpent > 0) ((sum / totalSpent) * 360f).toFloat() else 0f
                            val gap = if (byCategory.size > 1) 3f else 0f
                            val sweep = (rawSweep * animatedSweep - gap).coerceAtLeast(1f)
                            drawArc(
                                color = categoryColor(cat),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
                                size = Size(size.width - strokeWidth, size.height - strokeWidth)
                            )
                            startAngle += rawSweep * animatedSweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${byCategory.size}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "categories",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    byCategory.forEach { (cat, sum) ->
                        val pct = if (totalSpent > 0) ((sum / totalSpent) * 100).toInt() else 0
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(categoryColor(cat))
                            )
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "$pct%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = categoryColor(cat)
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
    title: String = "Where Your Money Goes",
    onCategoryClick: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Tap bar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            byCategory.forEach { (cat, sum) ->
                val targetPct = if (totalSpent > 0) (sum / totalSpent).toFloat() else 0f
                val animatedPct by animateFloatAsState(
                    targetValue = targetPct.coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                    label = "bar_$cat"
                )
                val color = categoryColor(cat)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onCategoryClick(cat) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoryIconBadge(cat, size = 38)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cat, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "₹${"%.0f".format(sum)} (${(targetPct * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(color.copy(alpha = 0.16f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedPct)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(color)
                            )
                        }
                    }
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    formattedDate: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryIconBadge(tx.category, size = 44)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    tx.merchant,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${tx.category} • ${tx.source} • $formattedDate",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${if (tx.type == "DEBIT") "-" else "+"}₹${"%.0f".format(tx.amount)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (tx.type == "DEBIT") CoralDebit else MintCredit
            )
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

    val debits = filteredTransactions.filter { it.type == "DEBIT" }
    val totalSpent = debits.sumOf { it.amount }
    val totalIncome = filteredTransactions.filter { it.type == "CREDIT" }.sumOf { it.amount }
    val uncategorizedCount = filteredTransactions.count { it.category == "Uncategorized" }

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
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(label, fontWeight = if (selectedFilter == label) FontWeight.Bold else FontWeight.Normal) }
                    )
                }
            }
        }

        item {
            HeroSummaryCard(
                title = "$selectedFilter Spent",
                totalSpent = totalSpent,
                totalIncome = totalIncome,
                uncategorizedCount = uncategorizedCount
            )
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
                AnimatedDonutChartCard(byCategory = byCategory, totalSpent = totalSpent)
            }
        }

        if (topLeaks.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Top Shops / Repeat Leaks",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        topLeaks.forEach { (merchant, pair) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = CoralDebit.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            "${pair.first}x",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CoralDebit,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(merchant, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                }
                                Text("₹${"%.0f".format(pair.second)}", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Recent Transactions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (filteredTransactions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text("No transactions for $selectedFilter", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Tap 'Add Cash' or open Setup to scan past 90 days SMS.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            itemsIndexed(filteredTransactions, key = { _, tx -> tx.id }) { _, tx ->
                TransactionRowCard(
                    tx = tx,
                    formattedDate = fmt.format(Date(tx.timestamp)),
                    onClick = { onTxClick(tx) }
                )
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
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    "Monthly History",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Compare past months offline on your device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (monthKeys.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        "No monthly history yet. Open Setup and tap 'Scan Past 90 Days SMS' to load previous months.",
                        modifier = Modifier.padding(20.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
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
                            shape = RoundedCornerShape(12.dp),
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
                val compText = prevSpent?.let {
                    val diff = totalSpent - it
                    if (diff >= 0) "+₹${"%.0f".format(diff)} vs last" else "₹${"%.0f".format(-diff)} less"
                }

                item {
                    HeroSummaryCard(
                        title = monthLabel(curKey),
                        totalSpent = totalSpent,
                        totalIncome = totalIncome,
                        uncategorizedCount = list.count { it.category == "Uncategorized" },
                        comparisonText = compText,
                        comparisonIsMore = (prevSpent != null && totalSpent >= prevSpent)
                    )
                }

                if (byCategory.isNotEmpty()) {
                    item {
                        CategoryBarCard(
                            byCategory = byCategory,
                            totalSpent = totalSpent,
                            title = "${monthLabel(curKey)} Breakdown",
                            onCategoryClick = { catName ->
                                onCategoryClick(catName, debits.filter { it.category == catName })
                            }
                        )
                    }
                    item {
                        AnimatedDonutChartCard(byCategory = byCategory, totalSpent = totalSpent)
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
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onToggleChip: (QuickCategory) -> Unit,
    onAddCategory: (String) -> Unit
) {
    var newCat by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Offline Setup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = onRequestPerms,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Grant SMS & Notification Permissions")
                    }
                    OutlinedButton(
                        onClick = onOpenNotifAccess,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Enable UPI Notification Access")
                    }
                    FilledTonalButton(
                        onClick = onScanPastSms,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Scan Past 90 Days SMS")
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Backup & Export (Offline Files)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Save/restore full JSON backup (transactions, rules, chips) or export CSV for Sheets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onExportJson,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                        OutlinedButton(
                            onClick = onImportJson,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import JSON")
                        }
                    }
                    FilledTonalButton(
                        onClick = onExportCsv,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export CSV (Excel / Sheets)")
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Notification Quick Chips", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Pick up to 3 categories to show as one-tap buttons on uncategorized alerts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newCat,
                            onValueChange = { newCat = it },
                            label = { Text("New category") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onAddCategory(newCat); newCat = "" },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Text("Add")
                        }
                    }
                }
            }
        }
        items(categories) { cat ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CategoryIconBadge(cat.name, size = 34)
                        Text(cat.name, fontWeight = FontWeight.Medium)
                    }
                    Switch(checked = cat.showInNotification, onCheckedChange = { onToggleChip(cat) })
                }
            }
        }
    }
}
