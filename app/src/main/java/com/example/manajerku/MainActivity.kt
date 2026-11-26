package com.example.manajerku

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.manajerku.data.model.TransactionType
import com.example.manajerku.ui.navigation.MainNavGraph
import com.example.manajerku.ui.theme.ManajerkuTheme
import com.example.manajerku.utils.ThemeManager
import com.example.manajerku.widget.QuickTransactionActivity

class MainActivity : ComponentActivity() {

    private var quickTransactionType by mutableStateOf<TransactionType?>(null)
    private var navDestination by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIntent(intent)

        val appContainer = (application as ManajerkuApplication).container

        setContent {
            val themeMode by ThemeManager.themeMode.collectAsStateWithLifecycle()
            val isDarkTheme = ThemeManager.isDark(themeMode, isSystemInDarkTheme())

            ManajerkuTheme(darkTheme = isDarkTheme) {
                MainNavGraph(
                    appContainer = appContainer,
                    quickTransactionType = quickTransactionType,
                    onDismissQuickTransaction = { quickTransactionType = null },
                    navDestination = navDestination,
                    onDismissNavDestination = { navDestination = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val typeStr = intent.getStringExtra(QuickTransactionActivity.EXTRA_TRANSACTION_TYPE)

        if (action == QuickTransactionActivity.ACTION_QUICK_TRANSACTION) {
            quickTransactionType = if (typeStr == "INCOME") {
                TransactionType.INCOME
            } else {
                TransactionType.EXPENSE
            }
        }

        val dest = intent.getStringExtra("EXTRA_NAV_DESTINATION")
        if (!dest.isNullOrBlank()) {
            navDestination = dest
        }
    }
}
