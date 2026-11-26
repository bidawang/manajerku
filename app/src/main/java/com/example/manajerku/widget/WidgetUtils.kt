package com.example.manajerku.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.example.manajerku.data.model.PlanItem
import com.example.manajerku.data.model.PlanStatus
import com.example.manajerku.data.model.PlanStep
import com.example.manajerku.data.model.TaskItem
import com.example.manajerku.data.model.TaskStatus
import com.example.manajerku.data.model.TransactionType
import com.example.manajerku.data.repository.PlanningRepositoryImpl
import com.example.manajerku.utils.CurrencyFormatter
import com.example.manajerku.utils.DateFormatter
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class StepDisplayItem(
    val id: String,
    val title: String,
    val isCompleted: Boolean,
    val estimatedCost: Double,
    val level: Int,
    val parentTitle: String
)

data class PlanningWidgetData(
    val hasPlans: Boolean,
    val planId: String,
    val planTitle: String,
    val progressText: String,
    val subBranches: List<String>,
    val selectedSubBranch: String,
    val steps: List<StepDisplayItem>
)

data class TaskDisplayItem(
    val id: String,
    val title: String,
    val isCompleted: Boolean,
    val deadlineText: String
)

data class TaskWidgetData(
    val filterTitle: String,
    val totalPendingText: String,
    val tasks: List<TaskDisplayItem>
)

object WidgetUtils {

    private const val PREF_NAME = "manajerku_widget_data"

    // Finance Keys
    private const val KEY_INCOME = "total_income"
    private const val KEY_EXPENSE = "total_expense"

    // Tasks Keys
    private const val KEY_TASKS_JSON = "tasks_json"
    private const val KEY_TASK_FILTER_MODE = "task_filter_mode" // 0: Semua, 1: Pending, 2: Selesai

    // Planning Keys
    private const val KEY_PLANS_JSON = "plans_json"
    private const val KEY_PLAN_SELECTED_INDEX = "plan_selected_index"
    private const val KEY_PLAN_SUB_BRANCH_INDEX = "plan_sub_branch_index"

    // ==========================================
    // FINANCE SUMMARY
    // ==========================================

    fun saveFinanceSummary(context: Context, totalIncome: Double, totalExpense: Double) {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        pref.edit()
            .putFloat(KEY_INCOME, totalIncome.toFloat())
            .putFloat(KEY_EXPENSE, totalExpense.toFloat())
            .apply()

        updateFinanceWidgets(context)
    }

    fun recordTransaction(context: Context, amount: Double, type: TransactionType) {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        var income = pref.getFloat(KEY_INCOME, 0f).toDouble()
        var expense = pref.getFloat(KEY_EXPENSE, 0f).toDouble()

        if (type == TransactionType.INCOME) {
            income += amount
        } else {
            expense += amount
        }

        saveFinanceSummary(context, income, expense)
    }

    fun getFinanceSummary(context: Context): Triple<String, String, String> {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val income = pref.getFloat(KEY_INCOME, 0f).toDouble()
        val expense = pref.getFloat(KEY_EXPENSE, 0f).toDouble()
        val balance = income - expense

        return Triple(
            CurrencyFormatter.formatRupiah(income),
            CurrencyFormatter.formatRupiah(expense),
            CurrencyFormatter.formatRupiah(balance)
        )
    }

    fun updateFinanceWidgets(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val summaryComponentName = ComponentName(context, FinanceSummaryWidgetProvider::class.java)
        val summaryWidgetIds = appWidgetManager.getAppWidgetIds(summaryComponentName)
        for (id in summaryWidgetIds) {
            FinanceSummaryWidgetProvider.updateAppWidget(context, appWidgetManager, id)
        }
    }

    fun syncFromFirestore(context: Context) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(uid)
                    .collection("transactions")
                    .get()
                    .addOnSuccessListener { snapshot ->
                        var totalIncome = 0.0
                        var totalExpense = 0.0
                        for (doc in snapshot.documents) {
                            val amount = doc.getDouble("amount") ?: 0.0
                            val type = doc.getString("type") ?: "EXPENSE"
                            if (type == "INCOME") {
                                totalIncome += amount
                            } else {
                                totalExpense += amount
                            }
                        }
                        saveFinanceSummary(context, totalIncome, totalExpense)
                    }
            } catch (_: Exception) {}
        }
    }

    // ==========================================
    // PLANNING WIDGET (4x2 Hierarchical Checklist)
    // ==========================================

    fun savePlanningSummary(context: Context, plans: List<PlanItem>) {
        val activePlans = plans.filter { it.status == PlanStatus.IN_PROGRESS }
        val plansToSave = if (activePlans.isNotEmpty()) activePlans else plans

        val jsonArray = JSONArray()
        for (plan in plansToSave) {
            val obj = JSONObject()
            obj.put("id", plan.id)
            obj.put("title", plan.title)
            obj.put("estimatedCost", plan.estimatedCost)
            obj.put("currentSaved", plan.currentSaved)
            obj.put("progress", plan.progressPercentage)

            // Sub branches (master top-level steps)
            val subBranchesArray = JSONArray()
            subBranchesArray.put("Semua Tahapan")
            plan.steps.forEach { rootStep ->
                subBranchesArray.put(rootStep.title)
            }
            obj.put("subBranches", subBranchesArray)

            // Flatten steps
            val flatSteps = flattenSteps(plan.steps)
            val stepsArray = JSONArray()
            for (step in flatSteps) {
                val stepObj = JSONObject()
                stepObj.put("id", step.id)
                stepObj.put("title", step.title)
                stepObj.put("isCompleted", step.isCompleted)
                stepObj.put("estimatedCost", step.estimatedCost)
                stepObj.put("level", step.level)
                stepObj.put("parentTitle", step.parentTitle)
                stepsArray.put(stepObj)
            }
            obj.put("steps", stepsArray)

            jsonArray.put(obj)
        }

        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        pref.edit().putString(KEY_PLANS_JSON, jsonArray.toString()).apply()

        updatePlanningWidgets(context)
    }

    private fun flattenSteps(steps: List<PlanStep>, level: Int = 0, parentTitle: String = ""): List<StepDisplayItem> {
        val list = mutableListOf<StepDisplayItem>()
        for (step in steps) {
            list.add(
                StepDisplayItem(
                    id = step.id,
                    title = step.title,
                    isCompleted = step.isCompleted,
                    estimatedCost = step.estimatedCost,
                    level = level,
                    parentTitle = parentTitle
                )
            )
            if (step.substeps.isNotEmpty()) {
                val branchTitle = if (level == 0) step.title else parentTitle
                list.addAll(flattenSteps(step.substeps, level + 1, branchTitle))
            }
        }
        return list
    }

    fun cycleSelectedPlan(context: Context) {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val jsonStr = pref.getString(KEY_PLANS_JSON, "[]") ?: "[]"
        val jsonArray = JSONArray(jsonStr)
        if (jsonArray.length() == 0) return

        val currentIndex = pref.getInt(KEY_PLAN_SELECTED_INDEX, 0)
        val nextIndex = (currentIndex + 1) % jsonArray.length()

        pref.edit()
            .putInt(KEY_PLAN_SELECTED_INDEX, nextIndex)
            .putInt(KEY_PLAN_SUB_BRANCH_INDEX, 0) // reset sub branch filter
            .apply()

        updatePlanningWidgets(context)
    }

    fun cycleSelectedSubBranch(context: Context) {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val jsonStr = pref.getString(KEY_PLANS_JSON, "[]") ?: "[]"
        val jsonArray = JSONArray(jsonStr)
        if (jsonArray.length() == 0) return

        val planIndex = pref.getInt(KEY_PLAN_SELECTED_INDEX, 0).coerceIn(0, jsonArray.length() - 1)
        val planObj = jsonArray.getJSONObject(planIndex)
        val subBranches = planObj.optJSONArray("subBranches") ?: return
        if (subBranches.length() <= 1) return

        val currentBranchIndex = pref.getInt(KEY_PLAN_SUB_BRANCH_INDEX, 0)
        val nextBranchIndex = (currentBranchIndex + 1) % subBranches.length()

        pref.edit().putInt(KEY_PLAN_SUB_BRANCH_INDEX, nextBranchIndex).apply()
        updatePlanningWidgets(context)
    }

    fun toggleLocalPlanStep(context: Context, planId: String, stepId: String) {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val jsonStr = pref.getString(KEY_PLANS_JSON, "[]") ?: "[]"
        val jsonArray = JSONArray(jsonStr)

        for (i in 0 until jsonArray.length()) {
            val planObj = jsonArray.getJSONObject(i)
            if (planObj.getString("id") == planId) {
                val stepsArray = planObj.getJSONArray("steps")
                for (j in 0 until stepsArray.length()) {
                    val stepObj = stepsArray.getJSONObject(j)
                    if (stepObj.getString("id") == stepId) {
                        val currentDone = stepObj.getBoolean("isCompleted")
                        stepObj.put("isCompleted", !currentDone)
                        break
                    }
                }
                break
            }
        }

        pref.edit().putString(KEY_PLANS_JSON, jsonArray.toString()).apply()
        updatePlanningWidgets(context)
    }

    fun getPlanningDisplayData(context: Context): PlanningWidgetData {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val jsonStr = pref.getString(KEY_PLANS_JSON, "[]") ?: "[]"
        val jsonArray = JSONArray(jsonStr)

        if (jsonArray.length() == 0) {
            return PlanningWidgetData(
                hasPlans = false,
                planId = "",
                planTitle = "Belum Ada Rencana",
                progressText = "",
                subBranches = emptyList(),
                selectedSubBranch = "",
                steps = emptyList()
            )
        }

        val planIndex = pref.getInt(KEY_PLAN_SELECTED_INDEX, 0).coerceIn(0, jsonArray.length() - 1)
        val planObj = jsonArray.getJSONObject(planIndex)

        val planId = planObj.getString("id")
        val planTitle = planObj.getString("title")
        val progress = planObj.optDouble("progress", 0.0).toInt()
        val currentSaved = planObj.optDouble("currentSaved", 0.0)
        val progressText = "$progress% • ${CurrencyFormatter.formatRupiah(currentSaved)}"

        // Sub branches
        val subBranchesRaw = planObj.optJSONArray("subBranches")
        val subBranches = mutableListOf<String>()
        if (subBranchesRaw != null) {
            for (i in 0 until subBranchesRaw.length()) {
                subBranches.add(subBranchesRaw.getString(i))
            }
        }

        val subBranchIndex = pref.getInt(KEY_PLAN_SUB_BRANCH_INDEX, 0).coerceIn(0, (subBranches.size - 1).coerceAtLeast(0))
        val selectedSubBranch = if (subBranches.isNotEmpty()) subBranches[subBranchIndex] else "Semua Tahapan"

        // Steps
        val stepsRaw = planObj.optJSONArray("steps")
        val allSteps = mutableListOf<StepDisplayItem>()
        if (stepsRaw != null) {
            for (i in 0 until stepsRaw.length()) {
                val s = stepsRaw.getJSONObject(i)
                allSteps.add(
                    StepDisplayItem(
                        id = s.getString("id"),
                        title = s.getString("title"),
                        isCompleted = s.getBoolean("isCompleted"),
                        estimatedCost = s.optDouble("estimatedCost", 0.0),
                        level = s.optInt("level", 0),
                        parentTitle = s.optString("parentTitle", "")
                    )
                )
            }
        }

        // Filter steps by selected sub branch if specific sub branch chosen
        val filteredSteps = if (selectedSubBranch == "Semua Tahapan" || selectedSubBranch.isBlank()) {
            allSteps
        } else {
            allSteps.filter { it.title == selectedSubBranch || it.parentTitle == selectedSubBranch }
        }

        return PlanningWidgetData(
            hasPlans = true,
            planId = planId,
            planTitle = planTitle,
            progressText = progressText,
            subBranches = subBranches,
            selectedSubBranch = selectedSubBranch,
            steps = filteredSteps
        )
    }

    fun updatePlanningWidgets(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val componentName = ComponentName(context, PlanningWidgetProvider::class.java)
        val widgetIds = appWidgetManager.getAppWidgetIds(componentName)
        for (id in widgetIds) {
            PlanningWidgetProvider.updateAppWidget(context, appWidgetManager, id)
        }
    }

    fun syncPlansFromFirestore(context: Context) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(uid)
                    .collection("plans")
                    .get()
                    .addOnSuccessListener { snapshot ->
                        val plans = snapshot.documents.mapNotNull { doc ->
                            try {
                                @Suppress("UNCHECKED_CAST")
                                val stepsRaw = doc.get("steps") as? List<Map<String, Any>>
                                val stepsList = stepsRaw?.map { PlanningRepositoryImpl.parseStep(it) }.orEmpty()

                                PlanItem(
                                    id = doc.id,
                                    title = doc.getString("title").orEmpty(),
                                    targetDate = doc.getLong("targetDate"),
                                    estimatedCost = doc.getDouble("estimatedCost") ?: 0.0,
                                    currentSaved = doc.getDouble("currentSaved") ?: 0.0,
                                    status = PlanStatus.valueOf(doc.getString("status") ?: PlanStatus.IN_PROGRESS.name),
                                    steps = stepsList
                                )
                            } catch (_: Exception) {
                                null
                            }
                        }
                        savePlanningSummary(context, plans)
                    }
            } catch (_: Exception) {}
        }
    }

    // ==========================================
    // TASK WIDGET (4x2 Interactive Checklist)
    // ==========================================

    fun saveTaskSummary(context: Context, tasks: List<TaskItem>) {
        val jsonArray = JSONArray()
        for (task in tasks) {
            val obj = JSONObject()
            obj.put("id", task.id)
            obj.put("title", task.title)
            obj.put("isCompleted", task.status == TaskStatus.COMPLETED)
            val deadlineText = DateFormatter.formatOptionalShortDate(task.deadline, "")
            obj.put("deadlineText", deadlineText)
            jsonArray.put(obj)
        }

        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        pref.edit().putString(KEY_TASKS_JSON, jsonArray.toString()).apply()

        updateTaskWidgets(context)
    }

    fun cycleTaskFilter(context: Context) {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val currentMode = pref.getInt(KEY_TASK_FILTER_MODE, 0)
        val nextMode = (currentMode + 1) % 3 // 0: Semua, 1: Pending, 2: Selesai
        pref.edit().putInt(KEY_TASK_FILTER_MODE, nextMode).apply()

        updateTaskWidgets(context)
    }

    fun toggleLocalTask(context: Context, taskId: String) {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val jsonStr = pref.getString(KEY_TASKS_JSON, "[]") ?: "[]"
        val jsonArray = JSONArray(jsonStr)

        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            if (obj.getString("id") == taskId) {
                val done = obj.getBoolean("isCompleted")
                obj.put("isCompleted", !done)
                break
            }
        }

        pref.edit().putString(KEY_TASKS_JSON, jsonArray.toString()).apply()
        updateTaskWidgets(context)
    }

    fun getTaskDisplayData(context: Context): TaskWidgetData {
        val pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val jsonStr = pref.getString(KEY_TASKS_JSON, "[]") ?: "[]"
        val jsonArray = JSONArray(jsonStr)

        val mode = pref.getInt(KEY_TASK_FILTER_MODE, 1) // default: pending tasks
        val filterTitle = when (mode) {
            0 -> "✓ Semua Tugas"
            1 -> "✓ Tugas Pending"
            else -> "✓ Tugas Selesai"
        }

        val allTasks = mutableListOf<TaskDisplayItem>()
        var pendingCount = 0

        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            val isDone = obj.getBoolean("isCompleted")
            if (!isDone) pendingCount++

            val matches = when (mode) {
                0 -> true
                1 -> !isDone
                else -> isDone
            }

            if (matches) {
                allTasks.add(
                    TaskDisplayItem(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        isCompleted = isDone,
                        deadlineText = obj.optString("deadlineText", "")
                    )
                )
            }
        }

        val totalPendingText = "$pendingCount Tersisa"
        return TaskWidgetData(
            filterTitle = filterTitle,
            totalPendingText = totalPendingText,
            tasks = allTasks
        )
    }

    fun updateTaskWidgets(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val componentName = ComponentName(context, TaskWidgetProvider::class.java)
        val widgetIds = appWidgetManager.getAppWidgetIds(componentName)
        for (id in widgetIds) {
            TaskWidgetProvider.updateAppWidget(context, appWidgetManager, id)
        }
    }

    fun syncTasksFromFirestore(context: Context) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(uid)
                    .collection("tasks")
                    .get()
                    .addOnSuccessListener { snapshot ->
                        val tasks = snapshot.documents.mapNotNull { doc ->
                            try {
                                TaskItem(
                                    id = doc.id,
                                    title = doc.getString("title").orEmpty(),
                                    deadline = doc.getLong("deadline"),
                                    status = TaskStatus.valueOf(doc.getString("status") ?: TaskStatus.TODO.name)
                                )
                            } catch (_: Exception) {
                                null
                            }
                        }
                        saveTaskSummary(context, tasks)
                    }
            } catch (_: Exception) {}
        }
    }

    // ==========================================
    // ALL WIDGETS
    // ==========================================

    fun updateAllWidgets(context: Context) {
        updateFinanceWidgets(context)
        updateTaskWidgets(context)
        updatePlanningWidgets(context)
    }
}
