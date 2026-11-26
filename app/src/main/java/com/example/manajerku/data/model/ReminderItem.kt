package com.example.manajerku.data.model

enum class ReminderCategory {
    PAYMENT, ACTIVITY, OTHER
}

data class ReminderItem(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val dateTime: Long = System.currentTimeMillis(),
    val isRecurring: Boolean = false,
    val category: ReminderCategory = ReminderCategory.ACTIVITY,
    val isCompleted: Boolean = false
)
