package com.example.manajerku.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.manajerku.data.repository.PlanningRepositoryImpl
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class WidgetActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_CYCLE_PLAN = "com.example.manajerku.widget.ACTION_CYCLE_PLAN"
        const val ACTION_CYCLE_SUB_BRANCH = "com.example.manajerku.widget.ACTION_CYCLE_SUB_BRANCH"
        const val ACTION_TOGGLE_PLAN_STEP = "com.example.manajerku.widget.ACTION_TOGGLE_PLAN_STEP"
        const val ACTION_CYCLE_TASK_FILTER = "com.example.manajerku.widget.ACTION_CYCLE_TASK_FILTER"
        const val ACTION_TOGGLE_TASK = "com.example.manajerku.widget.ACTION_TOGGLE_TASK"

        const val EXTRA_PLAN_ID = "EXTRA_PLAN_ID"
        const val EXTRA_STEP_ID = "EXTRA_STEP_ID"
        const val EXTRA_TASK_ID = "EXTRA_TASK_ID"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return

        when (action) {
            ACTION_CYCLE_PLAN -> {
                WidgetUtils.cycleSelectedPlan(context)
            }
            ACTION_CYCLE_SUB_BRANCH -> {
                WidgetUtils.cycleSelectedSubBranch(context)
            }
            ACTION_TOGGLE_PLAN_STEP -> {
                val planId = intent.getStringExtra(EXTRA_PLAN_ID) ?: return
                val stepId = intent.getStringExtra(EXTRA_STEP_ID) ?: return
                togglePlanStep(context, planId, stepId)
            }
            ACTION_CYCLE_TASK_FILTER -> {
                WidgetUtils.cycleTaskFilter(context)
            }
            ACTION_TOGGLE_TASK -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                toggleTask(context, taskId)
            }
        }
    }

    private fun togglePlanStep(context: Context, planId: String, stepId: String) {
        // 1. Instant local optimistic update
        WidgetUtils.toggleLocalPlanStep(context, planId, stepId)

        // 2. Persist to Firestore
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val docRef = FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(uid)
                    .collection("plans")
                    .document(planId)

                val snap = docRef.get().await()
                if (snap != null && snap.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val stepsRaw = snap.get("steps") as? List<Map<String, Any>>
                    val currentSteps = stepsRaw?.map { PlanningRepositoryImpl.parseStep(it) }.orEmpty()
                    val updatedSteps = PlanningRepositoryImpl.toggleInSteps(currentSteps, stepId)
                    val updatedMap = updatedSteps.map { PlanningRepositoryImpl.stepToMap(it) }

                    docRef.update("steps", updatedMap).await()
                    WidgetUtils.syncPlansFromFirestore(context)
                }
            } catch (_: Exception) {}
        }
    }

    private fun toggleTask(context: Context, taskId: String) {
        // 1. Instant local optimistic update
        WidgetUtils.toggleLocalTask(context, taskId)

        // 2. Persist to Firestore
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val docRef = FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(uid)
                    .collection("tasks")
                    .document(taskId)

                val snap = docRef.get().await()
                if (snap != null && snap.exists()) {
                    val currentStatus = snap.getString("status") ?: "TODO"
                    val newStatus = if (currentStatus == "COMPLETED") "TODO" else "COMPLETED"

                    docRef.update("status", newStatus).await()
                    WidgetUtils.syncTasksFromFirestore(context)
                }
            } catch (_: Exception) {}
        }
    }
}
