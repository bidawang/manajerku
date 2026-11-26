package com.example.manajerku.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.manajerku.MainActivity
import com.example.manajerku.R

class FinanceSummaryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetUtils.syncFromFirestore(context)
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_finance_summary)

            val (incomeText, expenseText, balanceText) = WidgetUtils.getFinanceSummary(context)

            views.setTextViewText(R.id.tv_widget_income, "▲ $incomeText")
            views.setTextViewText(R.id.tv_widget_expense, "▼ $expenseText")
            views.setTextViewText(R.id.tv_widget_balance, balanceText)

            // Open full app on clicking body, logo, or balance info
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val appPendingIntent = PendingIntent.getActivity(
                context,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_summary_container, appPendingIntent)
            views.setOnClickPendingIntent(R.id.layout_widget_balance_click, appPendingIntent)

            // Quick Income Pop-up Button
            val incomeIntent = Intent(context, QuickTransactionActivity::class.java).apply {
                action = QuickTransactionActivity.ACTION_QUICK_TRANSACTION
                putExtra(QuickTransactionActivity.EXTRA_TRANSACTION_TYPE, "INCOME")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val incomePendingIntent = PendingIntent.getActivity(
                context,
                201,
                incomeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_summary_add_income, incomePendingIntent)

            // Quick Expense Pop-up Button
            val expenseIntent = Intent(context, QuickTransactionActivity::class.java).apply {
                action = QuickTransactionActivity.ACTION_QUICK_TRANSACTION
                putExtra(QuickTransactionActivity.EXTRA_TRANSACTION_TYPE, "EXPENSE")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val expensePendingIntent = PendingIntent.getActivity(
                context,
                202,
                expenseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_summary_add_expense, expensePendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
