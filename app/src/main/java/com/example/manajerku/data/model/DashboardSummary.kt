package com.example.manajerku.data.model

data class DashboardSummary(
    val totalBalance: Double = 0.0,
    val totalIncomeThisMonth: Double = 0.0,
    val totalExpenseThisMonth: Double = 0.0,
    val recentTransactions: List<TransactionItem> = emptyList(),
    val pendingTasks: List<TaskItem> = emptyList(),
    val upcomingReminders: List<ReminderItem> = emptyList(),
    val ongoingPlans: List<PlanItem> = emptyList(),
    val totalActivitiesToday: Int = 0
) {
    val netSavingsThisMonth: Double
        get() = totalIncomeThisMonth - totalExpenseThisMonth
}
