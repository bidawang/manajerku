package com.example.manajerku.data.model

import java.util.UUID

enum class PlanPriority {
    LOW, MEDIUM, HIGH
}

enum class PlanStatus {
    IN_PROGRESS, COMPLETED, CANCELLED
}

/**
 * Representasi Tahap / Langkah Perencanaan.
 * Mendukung struktur hierarki pohon rekursif (Sub dari Sub Perencanaan),
 * serta target nominal dan tabungan mandiri per sub-tahap.
 */
data class PlanStep(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val isCompleted: Boolean = false,
    val targetDate: Long? = null,
    val estimatedCost: Double = 0.0,
    val currentSaved: Double = 0.0,
    val notes: String = "",
    val substeps: List<PlanStep> = emptyList()
) {
    val totalSubstepsCount: Int
        get() = substeps.size + substeps.sumOf { it.totalSubstepsCount }

    val completedSubstepsCount: Int
        get() = (if (isCompleted) 1 else 0) + substeps.sumOf { it.completedSubstepsCount }

    val progressPercentage: Float
        get() = if (estimatedCost > 0) {
            ((currentSaved / estimatedCost) * 100).toFloat().coerceIn(0f, 100f)
        } else if (isCompleted) {
            100f
        } else 0f
}

data class PlanItem(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val targetDate: Long? = null,
    val estimatedCost: Double = 0.0,
    val currentSaved: Double = 0.0,
    val priority: PlanPriority = PlanPriority.MEDIUM,
    val status: PlanStatus = PlanStatus.IN_PROGRESS,
    val steps: List<PlanStep> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
) {
    val totalStepsCount: Int
        get() = steps.size + steps.sumOf { it.totalSubstepsCount }

    val completedStepsCount: Int
        get() = steps.count { it.isCompleted } + steps.sumOf { it.completedSubstepsCount }

    val progressPercentage: Float
        get() = if (estimatedCost > 0) {
            ((currentSaved / estimatedCost) * 100).toFloat().coerceIn(0f, 100f)
        } else if (totalStepsCount > 0) {
            ((completedStepsCount.toFloat() / totalStepsCount.toFloat()) * 100).coerceIn(0f, 100f)
        } else 0f
}
