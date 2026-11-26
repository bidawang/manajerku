package com.example.manajerku.data.model

data class BackupMetadata(
    val version: Int = 1,
    val app: String = "Manajerku",
    val backupDate: Long = System.currentTimeMillis(),
    val uid: String = "",
    val totalTransactions: Int = 0,
    val totalPlans: Int = 0,
    val totalTasks: Int = 0,
    val totalReminders: Int = 0
)
