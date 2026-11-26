package com.example.manajerku.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.manajerku.MainActivity
import com.example.manajerku.R
import com.example.manajerku.utils.CurrencyFormatter

class PlanningWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetUtils.syncPlansFromFirestore(context)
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
            val views = RemoteViews(context.packageName, R.layout.widget_planning)
            val data = WidgetUtils.getPlanningDisplayData(context)

            // 1. Open app Intent
            val openPlanningIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("EXTRA_NAV_DESTINATION", "planning")
            }
            val openPlanningPendingIntent = PendingIntent.getActivity(
                context,
                401,
                openPlanningIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_open_plan, openPlanningPendingIntent)

            // 2. Cycle Plan Broadcast Intent
            val cyclePlanIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                action = WidgetActionReceiver.ACTION_CYCLE_PLAN
            }
            val cyclePlanPendingIntent = PendingIntent.getBroadcast(
                context,
                402,
                cyclePlanIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_switch_plan, cyclePlanPendingIntent)

            // 3. Cycle Sub-Branch Broadcast Intent
            val cycleSubBranchIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                action = WidgetActionReceiver.ACTION_CYCLE_SUB_BRANCH
            }
            val cycleSubBranchPendingIntent = PendingIntent.getBroadcast(
                context,
                403,
                cycleSubBranchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_switch_sub_branch, cycleSubBranchPendingIntent)

            if (!data.hasPlans) {
                views.setTextViewText(R.id.tv_widget_planning_title, "🎯 Pilih Rencana")
                views.setTextViewText(R.id.tv_widget_planning_progress, "")
                views.setViewVisibility(R.id.layout_sub_branch_filter, View.GONE)
                views.setViewVisibility(R.id.tv_widget_planning_empty, View.VISIBLE)
                views.setTextViewText(R.id.tv_widget_planning_empty, "Belum ada rencana aktif. Ketuk + Tahap untuk membuat.")
                hideAllStepRows(views)
            } else {
                views.setTextViewText(R.id.tv_widget_planning_title, "🎯 ${data.planTitle}")
                views.setTextViewText(R.id.tv_widget_planning_progress, data.progressText)

                // Sub-Branch Filter row
                if (data.subBranches.size > 1) {
                    views.setViewVisibility(R.id.layout_sub_branch_filter, View.VISIBLE)
                    views.setTextViewText(R.id.tv_widget_sub_branch_title, "Sub: ${data.selectedSubBranch}")
                } else {
                    views.setViewVisibility(R.id.layout_sub_branch_filter, View.GONE)
                }

                if (data.steps.isEmpty()) {
                    views.setViewVisibility(R.id.tv_widget_planning_empty, View.VISIBLE)
                    views.setTextViewText(R.id.tv_widget_planning_empty, "Belum ada tahapan pada rencana ini.")
                    hideAllStepRows(views)
                } else {
                    views.setViewVisibility(R.id.tv_widget_planning_empty, View.GONE)
                    bindStepRows(context, views, data.planId, data.steps)
                }
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun hideAllStepRows(views: RemoteViews) {
            val rowIds = listOf(R.id.row_step_1, R.id.row_step_2, R.id.row_step_3, R.id.row_step_4)
            for (id in rowIds) {
                views.setViewVisibility(id, View.GONE)
            }
        }

        private fun bindStepRows(
            context: Context,
            views: RemoteViews,
            planId: String,
            steps: List<StepDisplayItem>
        ) {
            val rowIds = listOf(R.id.row_step_1, R.id.row_step_2, R.id.row_step_3, R.id.row_step_4)
            val checkBtnIds = listOf(R.id.btn_check_step_1, R.id.btn_check_step_2, R.id.btn_check_step_3, R.id.btn_check_step_4)
            val titleIds = listOf(R.id.tv_step_title_1, R.id.tv_step_title_2, R.id.tv_step_title_3, R.id.tv_step_title_4)
            val costIds = listOf(R.id.tv_step_cost_1, R.id.tv_step_cost_2, R.id.tv_step_cost_3, R.id.tv_step_cost_4)

            for (i in 0 until 4) {
                if (i < steps.size) {
                    val step = steps[i]
                    views.setViewVisibility(rowIds[i], View.VISIBLE)

                    // Title with nesting indicator if child
                    val displayTitle = if (step.level > 0) "  ↳ ${step.title}" else step.title
                    views.setTextViewText(titleIds[i], displayTitle)

                    // Checkbox icon
                    val checkIcon = if (step.isCompleted) {
                        R.drawable.ic_widget_checkbox_checked
                    } else {
                        R.drawable.ic_widget_checkbox_unchecked
                    }
                    views.setImageViewResource(checkBtnIds[i], checkIcon)

                    // Cost text if > 0
                    val costText = if (step.estimatedCost > 0) {
                        CurrencyFormatter.formatRupiah(step.estimatedCost)
                    } else {
                        ""
                    }
                    views.setTextViewText(costIds[i], costText)

                    // Toggle step PendingIntent
                    val toggleIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                        action = WidgetActionReceiver.ACTION_TOGGLE_PLAN_STEP
                        putExtra(WidgetActionReceiver.EXTRA_PLAN_ID, planId)
                        putExtra(WidgetActionReceiver.EXTRA_STEP_ID, step.id)
                    }
                    val togglePendingIntent = PendingIntent.getBroadcast(
                        context,
                        410 + i,
                        toggleIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(checkBtnIds[i], togglePendingIntent)
                } else {
                    views.setViewVisibility(rowIds[i], View.GONE)
                }
            }
        }
    }
}
