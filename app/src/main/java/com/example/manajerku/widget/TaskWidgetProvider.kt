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

class TaskWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetUtils.syncTasksFromFirestore(context)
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
            val views = RemoteViews(context.packageName, R.layout.widget_task)
            val data = WidgetUtils.getTaskDisplayData(context)

            // 1. Open app Intent
            val openTasksIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("EXTRA_NAV_DESTINATION", "tasks")
            }
            val openTasksPendingIntent = PendingIntent.getActivity(
                context,
                301,
                openTasksIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_add_task, openTasksPendingIntent)

            // 2. Cycle Task Filter Intent
            val cycleFilterIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                action = WidgetActionReceiver.ACTION_CYCLE_TASK_FILTER
            }
            val cycleFilterPendingIntent = PendingIntent.getBroadcast(
                context,
                302,
                cycleFilterIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_switch_task, cycleFilterPendingIntent)

            views.setTextViewText(R.id.tv_widget_task_title, data.filterTitle)
            views.setTextViewText(R.id.tv_widget_task_count, data.totalPendingText)

            if (data.tasks.isEmpty()) {
                views.setViewVisibility(R.id.tv_widget_task_empty, View.VISIBLE)
                views.setTextViewText(R.id.tv_widget_task_empty, "Tidak ada tugas dalam kategori ini.")
                hideAllTaskRows(views)
            } else {
                views.setViewVisibility(R.id.tv_widget_task_empty, View.GONE)
                bindTaskRows(context, views, data.tasks)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun hideAllTaskRows(views: RemoteViews) {
            val rowIds = listOf(R.id.row_task_1, R.id.row_task_2, R.id.row_task_3, R.id.row_task_4)
            for (id in rowIds) {
                views.setViewVisibility(id, View.GONE)
            }
        }

        private fun bindTaskRows(
            context: Context,
            views: RemoteViews,
            tasks: List<TaskDisplayItem>
        ) {
            val rowIds = listOf(R.id.row_task_1, R.id.row_task_2, R.id.row_task_3, R.id.row_task_4)
            val checkBtnIds = listOf(R.id.btn_check_task_1, R.id.btn_check_task_2, R.id.btn_check_task_3, R.id.btn_check_task_4)
            val titleIds = listOf(R.id.tv_task_title_1, R.id.tv_task_title_2, R.id.tv_task_title_3, R.id.tv_task_title_4)
            val deadlineIds = listOf(R.id.tv_task_deadline_1, R.id.tv_task_deadline_2, R.id.tv_task_deadline_3, R.id.tv_task_deadline_4)

            for (i in 0 until 4) {
                if (i < tasks.size) {
                    val task = tasks[i]
                    views.setViewVisibility(rowIds[i], View.VISIBLE)

                    views.setTextViewText(titleIds[i], task.title)
                    views.setTextViewText(deadlineIds[i], task.deadlineText)

                    val checkIcon = if (task.isCompleted) {
                        R.drawable.ic_widget_checkbox_checked
                    } else {
                        R.drawable.ic_widget_checkbox_unchecked
                    }
                    views.setImageViewResource(checkBtnIds[i], checkIcon)

                    // Toggle task PendingIntent
                    val toggleIntent = Intent(context, WidgetActionReceiver::class.java).apply {
                        action = WidgetActionReceiver.ACTION_TOGGLE_TASK
                        putExtra(WidgetActionReceiver.EXTRA_TASK_ID, task.id)
                    }
                    val togglePendingIntent = PendingIntent.getBroadcast(
                        context,
                        310 + i,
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
