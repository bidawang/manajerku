package com.example.manajerku.data.model

enum class FinancePeriod(val label: String) {
    DAILY("Hari Ini"),
    MONTHLY("Bulan Ini"),
    YEARLY("Tahun Ini"),
    ALL("Semua")
}

data class CategoryBreakdown(
    val category: String,
    val totalAmount: Double,
    val percentage: Float,
    val type: TransactionType
)

data class PeriodBarPoint(
    val label: String,
    val income: Double,
    val expense: Double
)

data class FinanceSummary(
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val transactionCount: Int = 0,
    val categoryBreakdowns: List<CategoryBreakdown> = emptyList(),
    val chartPoints: List<PeriodBarPoint> = emptyList()
) {
    val netBalance: Double
        get() = totalIncome - totalExpense
}
