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

// Liquid Glass (LiquidDroid-inspired) pure-Compose palette
private val LiquidEmerald = Color(0xFF00E5B0)
private val LiquidViolet = Color(0xFF8B5CF6)
private val LiquidSky = Color(0xFF38BDF8)
private val CoralDebit = Color(0xFFFF7A7A)
private val MintCredit = Color(0xFF34E89E)
private val GlassDarkBase = Color(0xFF070A10)
private val GlassLightBase = Color(0xFFEEF3FA)

private val GlassBorderDark = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.34f),
        Color.White.copy(alpha = 0.08f),
        LiquidEmerald.copy(alpha = 0.24f)
    )
)

private val GlassBorderLight = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.90f),
        Color.White.copy(alpha = 0.35f),
        LiquidSky.copy(alpha = 0.25f)
    )
)

private val KysLiquidDarkColors = darkColorScheme(
    primary = LiquidEmerald,
    onPrimary = Color(0xFF03211A),
    secondary = LiquidViolet,
    background = GlassDarkBase,
    surface = Color.White.copy(alpha = 0.07f),
    surfaceVariant = Color.White.copy(alpha = 0.12f),
    onBackground = Color(0xFFF4F7FB),
    onSurface = Color(0xFFF4F7FB),
    onSurfaceVariant = Color(0xFF9FB0C4),
    outlineVariant = Color.White.copy(alpha = 0.16f)
)

private val KysLiquidLightColors = lightColorScheme(
    primary = Color(0xFF009975),
    onPrimary = Color.White,
    secondary = Color(0xFF6D28D9),
    background = GlassLightBase,
    surface = Color.White.copy(alpha = 0.72f),
    surfaceVariant = Color.White.copy(alpha = 0.88f),
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF475569),
    outlineVariant = Color.White.copy(alpha = 0.85f)
)

private val CATEGORY_PALETTE = listOf(
    Color(0xFF8B5CF6),
    Color(0xFFFF7A7A),
    Color(0xFF00E5B0),
    Color(0xFFFBBF24),
    Color(0xFF38BDF8),
    Color(0xFFF472B6),
    Color(0xFFA3E635),
    Color(0xFFC084FC),
    Color(0xFFFB923C),
    Color(0xFF2DD4BF),
    Color(0xFFE879F9),
    Color(0xFF60A5FA)
)

fun categoryColor(category: String): Color = when (category) {
    "Tea & Snacks" -> Color(0xFFFBBF24)
    "Bakery & Sweets" -> Color(0xFFF472B6)
    "Local Groceries" -> Color(0xFF00E5B0)
    "Small Hotels / Meals" -> Color(0xFFFB923C)
    "Junk Food" -> Color(0xFFFF7A7A)
    "Fuel" -> Color(0xFF38BDF8)
    "Travel" -> Color(0xFF60A5FA)
    "Bills & Recharge" -> Color(0xFFC084FC)
    "Shopping" -> Color(0xFF8B5CF6)
    "Health" -> Color(0xFFA3E635)
    "Entertainment" -> Color(0xFFE879F9)
    "Transfers" -> Color(0xFF2DD4BF)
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

@Composable
fun LiquidBackdrop(dark: Boolean) {
    val infinite = rememberInfiniteTransition(label = "liquid_backdrop")
    val shift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "backdrop_shift"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(if (dark) GlassDarkBase else GlassLightBase)

        val emeraldAlpha = if (dark) 0.20f else 0.22f
        val violetAlpha = if (dark) 0.18f else 0.16f
        val skyAlpha = if (dark) 0.14f else 0.18f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(LiquidEmerald.copy(alpha = emeraldAlpha), Color.Transparent),
                center = Offset(size.width * (0.15f + 0.15f * shift), size.height * 0.16f),
                radius = size.width * 0.75f
            ),
            radius = size.width * 0.75f,
            center = Offset(size.width * (0.15f + 0.15f * shift), size.height * 0.16f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(LiquidViolet.copy(alpha = violetAlpha), Color.Transparent),
                center = Offset(size.width * (0.88f - 0.18f * shift), size.height * 0.42f),
                radius = size.width * 0.70f
            ),
            radius = size.width * 0.70f,
            center = Offset(size.width * (0.88f - 0.18f * shift), size.height * 0.42f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(LiquidSky.copy(alpha = skyAlpha), Color.Transparent),
                center = Offset(size.width * (0.35f + 0.20f * (1f - shift)), size.height * 0.82f),
                radius = size.width * 0.65f
            ),
            radius = size.width * 0.65f,
            center = Offset(size.width * (0.35f + 0.20f * (1f - shift)), size.height * 0.82f)
        )
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    dark: Boolean = isSystemInDarkTheme(),
    cornerRadius: Int = 24,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius.dp)
    val fillBrush = if (dark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.11f),
                Color.White.copy(alpha = 0.05f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.82f),
                Color.White.copy(alpha = 0.56f)
            )
        )
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(1.dp, if (dark) GlassBorderDark else GlassBorderLight, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KysApp() {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) KysLiquidDarkColors else KysLiquidLightColors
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
        Box(modifier = Modifier.fillMaxSize()) {
            LiquidBackdrop(dark = dark)

            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(listOf(LiquidEmerald, LiquidViolet))
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("₹", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                }
                                Column {
                                    Text("Know Your Spend's", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Liquid Glass • 100% Offline", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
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
                            containerColor = LiquidEmerald.copy(alpha = 0.92f),
                            contentColor = Color(0xFF042119),
                            shape = RoundedCornerShape(999.dp),
                            icon = { Icon(Icons.Default.Add, contentDescription = "Add Cash Spend") },
                            text = { Text("Add Cash", fontWeight = FontWeight.Bold) }
                        )
                    }
                },
                bottomBar = {
                    Box(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        LiquidGlassCard(
                            dark = dark,
                            cornerRadius = 999,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val items = listOf(
                                    Triple(0, "Home", if (selectedTab == 0) Icons.Filled.Home else Icons.Outlined.Home),
                                    Triple(1, "History", if (selectedTab == 1) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth),
                                    Triple(2, "Setup", if (selectedTab == 2) Icons.Filled.Settings else Icons.Outlined.Settings)
                                )
                                items.forEach { (idx, label, icon) ->
                                    val active = selectedTab == idx
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(
                                                if (active) LiquidEmerald.copy(alpha = 0.22f) else Color.Transparent
                                            )
                                            .clickable { selectedTab = idx }
                                            .padding(horizontal = 18.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            icon,
                                            contentDescription = label,
                                            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        if (active) {
                                            Text(
                                                label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            ) { padding ->
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { if (targetState > initialState) 36 else -36 }) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { if (targetState > initialState) -36 else 36 })
                    },
                    label = "liquid_tab_transition"
                ) { tab ->
                    when (tab) {
                        0 -> HomeScreen(
                            modifier = Modifier.padding(padding),
                            dark = dark,
                            transactions = transactions,
                            onTxClick = { editingTx = it },
                            onCategoryClick = { catName, list -> viewingCategoryDialog = catName to list }
                        )
                        1 -> HistoryScreen(
                            modifier = Modifier.padding(padding),
                            dark = dark,
                            transactions = transactions,
                            onCategoryClick = { catName, list -> viewingCategoryDialog = catName to list }
                        )
                        else -> SettingsScreen(
                            modifier = Modifier.padding(padding),
                            dark = dark,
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
                                        try { SmsBackfillHelper.scanPastSms(context, 90) } catch (_: Exception) { -1 }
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
                                scope.launch { dao.upsertCategory(cat.copy(showInNotification = !cat.showInNotification)) }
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
                    containerColor = if (dark) Color(0xFF121824) else Color(0xFFF8FAFC),
                    onDismissRequest = { viewingCategoryDialog = null },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CategoryIconBadge(catName, size = 36)
                            Column {
                                Text(catName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("₹${"%.0f".format(catTotal)} • ${list.size} items", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    },
                    text = {
                        LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(list) { tx ->
                                TransactionRowCard(
                                    tx = tx,
                                    dark = dark,
                                    formattedDate = fmt.format(Date(tx.timestamp)),
                                    onClick = {
                                        viewingCategoryDialog = null
                                        editingTx = tx
                                    }
                                )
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
                    containerColor = if (dark) Color(0xFF121824) else Color(0xFFF8FAFC),
                    onDismissRequest = { editingTx = null },
                    title = { Text("Edit Transaction", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editMerchant,
                                onValueChange = { editMerchant = it },
                                label = { Text("Shop / Merchant") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editAmount,
                                onValueChange = { editAmount = it },
                                label = { Text("Amount (₹)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            LazyColumn(modifier = Modifier.heightIn(max = 150.dp)) {
                                items(categories) { cat ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { editCategory = cat.name }
                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CategoryIconBadge(cat.name, size = 26)
                                        Spacer(Modifier.width(10.dp))
                                        Text(cat.name, modifier = Modifier.weight(1f))
                                        if (editCategory == cat.name) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = LiquidEmerald, modifier = Modifier.size(18.dp))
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
                                    dao.updateTransaction(tx.copy(merchant = cleanMerchant, amount = amt, category = editCategory))
                                    if (cleanMerchant != "Unknown Merchant") {
                                        dao.saveRule(MerchantRule(cleanMerchant.lowercase(Locale.getDefault()).trim(), editCategory))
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
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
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
                    containerColor = if (dark) Color(0xFF121824) else Color(0xFFF8FAFC),
                    onDismissRequest = { showAddCash = false },
                    title = { Text("Add Cash Spend", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it },
                                label = { Text("Amount (₹)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = merchantText,
                                onValueChange = { merchantText = it },
                                label = { Text("Shop name (e.g. Aroma Bakery)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            LazyColumn(modifier = Modifier.heightIn(max = 160.dp)) {
                                items(categories) { cat ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { selectedCat = cat.name }
                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CategoryIconBadge(cat.name, size = 26)
                                        Spacer(Modifier.width(10.dp))
                                        Text(cat.name, modifier = Modifier.weight(1f))
                                        if (selectedCat == cat.name) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = LiquidEmerald, modifier = Modifier.size(18.dp))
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
}

@Composable
fun CategoryIconBadge(category: String, size: Int = 40) {
    val color = categoryColor(category)
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.34f).dp))
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color.copy(alpha = 0.38f), RoundedCornerShape((size * 0.34f).dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(categoryIcon(category), contentDescription = null, tint = color, modifier = Modifier.size((size * 0.52f).dp))
    }
}

@Composable
fun HeroSummaryCard(
    dark: Boolean,
    title: String,
    totalSpent: Double,
    totalIncome: Double,
    uncategorizedCount: Int,
    comparisonText: String? = null,
    comparisonIsMore: Boolean = false
) {
    val animatedSpent by animateFloatAsState(
        targetValue = totalSpent.toFloat(),
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "liquid_spent"
    )
    val animatedIncome by animateFloatAsState(
        targetValue = totalIncome.toFloat(),
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "liquid_income"
    )

    LiquidGlassCard(dark = dark, cornerRadius = 26, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (uncategorizedCount > 0) {
                    Surface(color = Color(0xFFFBBF24).copy(alpha = 0.2f), shape = RoundedCornerShape(999.dp)) {
                        Text(
                            "$uncategorizedCount uncategorized",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFBBF24),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Text("₹${"%.0f".format(animatedSpent)}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = MintCredit, modifier = Modifier.size(16.dp))
                    Text("Received ₹${"%.0f".format(animatedIncome)}", style = MaterialTheme.typography.bodyMedium, color = MintCredit, fontWeight = FontWeight.Medium)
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
fun AnimatedDonutChartCard(dark: Boolean, byCategory: List<Map.Entry<String, Double>>, totalSpent: Double) {
    var trigger by remember(totalSpent, byCategory.size) { mutableFloatStateOf(0f) }
    LaunchedEffect(totalSpent, byCategory.size) { trigger = 1f }
    val animatedSweep by animateFloatAsState(
        targetValue = trigger,
        animationSpec = tween(durationMillis = 880, easing = FastOutSlowInEasing),
        label = "donut_sweep"
    )

    LiquidGlassCard(dark = dark, cornerRadius = 24, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Spending Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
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
                        Text("${byCategory.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        Text("categories", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    byCategory.forEach { (cat, sum) ->
                        val pct = if (totalSpent > 0) ((sum / totalSpent) * 100).toInt() else 0
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(categoryColor(cat)))
                            Text(cat, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("$pct%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = categoryColor(cat))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryBarCard(
    dark: Boolean,
    byCategory: List<Map.Entry<String, Double>>,
    totalSpent: Double,
    title: String = "Where Your Money Goes",
    onCategoryClick: (String) -> Unit
) {
    LiquidGlassCard(dark = dark, cornerRadius = 24, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Tap bar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            byCategory.forEach { (cat, sum) ->
                val targetPct = if (totalSpent > 0) (sum / totalSpent).toFloat() else 0f
                val animatedPct by animateFloatAsState(
                    targetValue = targetPct.coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                    label = "liquid_bar_$cat"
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
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(cat, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("₹${"%.0f".format(sum)} (${(targetPct * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(color.copy(alpha = 0.16f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedPct)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.75f), color)))
                            )
                        }
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun TransactionRowCard(tx: TransactionEntity, dark: Boolean, formattedDate: String, onClick: () -> Unit) {
    LiquidGlassCard(dark = dark, cornerRadius = 20, modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryIconBadge(tx.category, size = 44)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tx.merchant, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${tx.category} • ${tx.source} • $formattedDate", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    dark: Boolean,
    transactions: List<TransactionEntity>,
    onTxClick: (TransactionEntity) -> Unit,
    onCategoryClick: (String, List<TransactionEntity>) -> Unit
) {
    var selectedFilter by remember { mutableStateOf("Total") }
    val filters = listOf("Total", "Month", "Weekly")

    val filteredTransactions = remember(transactions, selectedFilter) {
        val now = Calendar.getInstance()
        when (selectedFilter) {
            "Weekly" -> transactions.filter { it.timestamp >= System.currentTimeMillis() - (7L * 24L * 60L * 60L * 1000L) }
            "Month" -> transactions.filter { monthKey(it.timestamp) == monthKey(now.timeInMillis) }
            else -> transactions
        }
    }

    val debits = filteredTransactions.filter { it.type == "DEBIT" }
    val totalSpent = debits.sumOf { it.amount }
    val totalIncome = filteredTransactions.filter { it.type == "CREDIT" }.sumOf { it.amount }
    val uncategorizedCount = filteredTransactions.count { it.category == "Uncategorized" }
    val byCategory = debits.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amount } }.entries.sortedByDescending { it.value }
    val topLeaks = debits.groupBy { it.merchant }.mapValues { (_, list) -> list.size to list.sumOf { it.amount } }.entries.sortedByDescending { it.value.second }.take(5)
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 126.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                filters.forEach { label ->
                    FilterChip(
                        selected = selectedFilter == label,
                        onClick = { selectedFilter = label },
                        shape = RoundedCornerShape(999.dp),
                        label = { Text(label, fontWeight = if (selectedFilter == label) FontWeight.Bold else FontWeight.Normal) }
                    )
                }
            }
        }
        item {
            HeroSummaryCard(dark = dark, title = "$selectedFilter Spent", totalSpent = totalSpent, totalIncome = totalIncome, uncategorizedCount = uncategorizedCount)
        }
        if (byCategory.isNotEmpty()) {
            item {
                CategoryBarCard(dark = dark, byCategory = byCategory, totalSpent = totalSpent) { catName ->
                    onCategoryClick(catName, debits.filter { it.category == catName })
                }
            }
            item { AnimatedDonutChartCard(dark = dark, byCategory = byCategory, totalSpent = totalSpent) }
        }
        if (topLeaks.isNotEmpty()) {
            item {
                LiquidGlassCard(dark = dark, cornerRadius = 24, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Top Shops / Repeat Leaks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        topLeaks.forEach { (merchant, pair) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(color = CoralDebit.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                                        Text("${pair.first}x", modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = CoralDebit, fontWeight = FontWeight.Bold)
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
        item { Text("Recent Transactions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        if (filteredTransactions.isEmpty()) {
            item {
                LiquidGlassCard(dark = dark, cornerRadius = 22, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                        Text("No transactions for $selectedFilter", fontWeight = FontWeight.SemiBold)
                        Text("Tap 'Add Cash' or open Setup to scan past 90 days SMS.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            itemsIndexed(filteredTransactions, key = { _, tx -> tx.id }) { _, tx ->
                TransactionRowCard(tx = tx, dark = dark, formattedDate = fmt.format(Date(tx.timestamp))) { onTxClick(tx) }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    modifier: Modifier,
    dark: Boolean,
    transactions: List<TransactionEntity>,
    onCategoryClick: (String, List<TransactionEntity>) -> Unit
) {
    val groupedByMonth = remember(transactions) { transactions.groupBy { monthKey(it.timestamp) }.toSortedMap(compareByDescending { it }) }
    val monthKeys = groupedByMonth.keys.toList()
    var selectedMonth by remember(monthKeys) { mutableStateOf(monthKeys.firstOrNull()) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Monthly History", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Compare past months offline on your device", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (monthKeys.isEmpty()) {
            item {
                LiquidGlassCard(dark = dark, cornerRadius = 22, modifier = Modifier.fillMaxWidth()) {
                    Text("No monthly history yet. Open Setup and tap 'Scan Past 90 Days SMS'.", modifier = Modifier.padding(20.dp))
                }
            }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    monthKeys.take(4).forEach { key ->
                        FilterChip(
                            selected = selectedMonth == key,
                            onClick = { selectedMonth = key },
                            shape = RoundedCornerShape(999.dp),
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
                val byCategory = debits.groupBy { it.category }.mapValues { (_, items) -> items.sumOf { it.amount } }.entries.sortedByDescending { it.value }
                val idx = monthKeys.indexOf(curKey)
                val prevKey = monthKeys.getOrNull(idx + 1)
                val prevSpent = prevKey?.let { pk -> groupedByMonth[pk].orEmpty().filter { it.type == "DEBIT" }.sumOf { it.amount } }
                val compText = prevSpent?.let {
                    val diff = totalSpent - it
                    if (diff >= 0) "+₹${"%.0f".format(diff)} vs last" else "₹${"%.0f".format(-diff)} less"
                }
                item {
                    HeroSummaryCard(
                        dark = dark,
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
                        CategoryBarCard(dark = dark, byCategory = byCategory, totalSpent = totalSpent, title = "${monthLabel(curKey)} Breakdown") { catName ->
                            onCategoryClick(catName, debits.filter { it.category == catName })
                        }
                    }
                    item { AnimatedDonutChartCard(dark = dark, byCategory = byCategory, totalSpent = totalSpent) }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    modifier: Modifier,
    dark: Boolean,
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
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LiquidGlassCard(dark = dark, cornerRadius = 24, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Offline Setup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Button(onClick = onRequestPerms, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Grant SMS & Notification Permissions")
                    }
                    OutlinedButton(onClick = onOpenNotifAccess, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Enable UPI Notification Access")
                    }
                    FilledTonalButton(onClick = onScanPastSms, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Scan Past 90 Days SMS")
                    }
                }
            }
        }
        item {
            LiquidGlassCard(dark = dark, cornerRadius = 24, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Backup & Export (Offline Files)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onExportJson, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                        OutlinedButton(onClick = onImportJson, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import JSON")
                        }
                    }
                    FilledTonalButton(onClick = onExportCsv, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export CSV (Excel / Sheets)")
                    }
                }
            }
        }
        item {
            LiquidGlassCard(dark = dark, cornerRadius = 24, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Notification Quick Chips", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newCat,
                            onValueChange = { newCat = it },
                            label = { Text("New category") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { onAddCategory(newCat); newCat = "" }, shape = RoundedCornerShape(12.dp), modifier = Modifier.align(Alignment.CenterVertically)) {
                            Text("Add")
                        }
                    }
                }
            }
        }
        items(categories) { cat ->
            LiquidGlassCard(dark = dark, cornerRadius = 18, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CategoryIconBadge(cat.name, size = 34)
                        Text(cat.name, fontWeight = FontWeight.Medium)
                    }
                    Switch(checked = cat.showInNotification, onCheckedChange = { onToggleChip(cat) })
                }
            }
        }
    }
}
