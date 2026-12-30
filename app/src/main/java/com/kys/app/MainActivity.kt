package com.kys.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.kys.app.data.AppDatabase
import com.kys.app.data.QuickCategory
import com.kys.app.ui.KysApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Seed dedicated local/offline shop categories on first launch
        lifecycleScope.launch(Dispatchers.IO) {
            val dao = AppDatabase.getInstance(applicationContext).dao()
            val defaults = listOf(
                QuickCategory("Tea & Snacks", true),
                QuickCategory("Bakery & Sweets", true),
                QuickCategory("Local Groceries", true),
                QuickCategory("Small Hotels / Meals", false),
                QuickCategory("Junk Food", false),
                QuickCategory("Fuel", false),
                QuickCategory("Travel", false),
                QuickCategory("Bills & Recharge", false),
                QuickCategory("Shopping", false),
                QuickCategory("Health", false),
                QuickCategory("Entertainment", false),
                QuickCategory("Transfers", false)
            )
            if (dao.countCategories() == 0) {
                defaults.forEach { dao.upsertCategory(it) }
            }
        }

        setContent {
            KysApp()
        }
    }
}
