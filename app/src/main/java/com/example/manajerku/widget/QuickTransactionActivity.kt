package com.example.manajerku.widget

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.manajerku.ManajerkuApplication
import com.example.manajerku.data.model.TransactionItem
import com.example.manajerku.data.model.TransactionType
import com.example.manajerku.ui.components.QuickTransactionDialog
import com.example.manajerku.ui.theme.ManajerkuTheme
import com.example.manajerku.utils.ThemeManager
import kotlinx.coroutines.launch

class QuickTransactionActivity : ComponentActivity() {

    companion object {
        const val ACTION_QUICK_TRANSACTION = "com.example.manajerku.ACTION_QUICK_TRANSACTION"
        const val EXTRA_TRANSACTION_TYPE = "EXTRA_TRANSACTION_TYPE"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val typeStr = intent.getStringExtra(EXTRA_TRANSACTION_TYPE)
        val initialType = if (typeStr == "INCOME") TransactionType.INCOME else TransactionType.EXPENSE
        val appContainer = (application as ManajerkuApplication).container

        setContent {
            val themeMode by ThemeManager.themeMode.collectAsStateWithLifecycle()
            val isDarkTheme = ThemeManager.isDark(themeMode, isSystemInDarkTheme())

            ManajerkuTheme(darkTheme = isDarkTheme) {
                QuickTransactionDialog(
                    initialType = initialType,
                    onDismiss = { finish() },
                    onSave = { title, amount, type, note ->
                        lifecycleScope.launch {
                            // Instantly update widget local balance
                            WidgetUtils.recordTransaction(this@QuickTransactionActivity, amount, type)

                            // Save to Firestore
                            val item = TransactionItem(
                                title = title,
                                amount = amount,
                                type = type,
                                date = System.currentTimeMillis(),
                                note = note
                            )
                            appContainer.financeRepository.addTransaction(item)

                            val label = if (type == TransactionType.INCOME) "Pemasukan" else "Pengeluaran"
                            Toast.makeText(
                                this@QuickTransactionActivity,
                                "✅ $label berhasil disimpan!",
                                Toast.LENGTH_SHORT
                            ).show()
                            finish()
                        }
                    }
                )
            }
        }
    }
}
