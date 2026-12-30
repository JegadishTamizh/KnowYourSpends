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

        lifecycleScope.launch(Dispatchers.IO) {
            val dao = AppDatabase.getInstance(applicationContext).dao()
            if (dao.countCategories() == 0) {
                val defaults = listOf(
                    QuickCategory("Food", true),
                    QuickCategory("Fuel", true),
                    QuickCategory("Groceries", true),
                    QuickCategory("Travel", false),
                    QuickCategory("Bills & Recharge", false),
                    QuickCategory("Shopping", false),
                    QuickCategory("Health", false),
                    QuickCategory("Entertainment", false),
                    QuickCategory("Transfers", false)
                )
                defaults.forEach { dao.upsertCategory(it) }
            }
        }

        setContent {
            KysApp()
        }
    }
}
