package com.example.manajerku.data.model

enum class TaskPriority {
    LOW, MEDIUM, HIGH
}

enum class TaskStatus {
    TODO, IN_PROGRESS, COMPLETED
}

data class SubTask(
    val id: String = "",
    val title: String = "",
    val isCompleted: Boolean = false
)

data class TaskItem(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val deadline: Long? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val status: TaskStatus = TaskStatus.TODO,
    val subtasks: List<SubTask> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)
