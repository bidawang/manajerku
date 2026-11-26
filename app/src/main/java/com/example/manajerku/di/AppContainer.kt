package com.example.manajerku.di

import android.content.Context
import com.example.manajerku.data.repository.AuthRepository
import com.example.manajerku.data.repository.AuthRepositoryImpl
import com.example.manajerku.data.repository.BackupRepository
import com.example.manajerku.data.repository.BackupRepositoryImpl
import com.example.manajerku.data.repository.DashboardRepository
import com.example.manajerku.data.repository.DashboardRepositoryImpl
import com.example.manajerku.data.repository.FinanceRepository
import com.example.manajerku.data.repository.FinanceRepositoryImpl
import com.example.manajerku.data.repository.PlanningRepository
import com.example.manajerku.data.repository.PlanningRepositoryImpl
import com.example.manajerku.data.repository.ReminderRepository
import com.example.manajerku.data.repository.ReminderRepositoryImpl
import com.example.manajerku.data.repository.TaskRepository
import com.example.manajerku.data.repository.TaskRepositoryImpl
import com.example.manajerku.utils.SyncQueueManager

interface AppContainer {
    val authRepository: AuthRepository
    val dashboardRepository: DashboardRepository
    val financeRepository: FinanceRepository
    val planningRepository: PlanningRepository
    val taskRepository: TaskRepository
    val reminderRepository: ReminderRepository
    val backupRepository: BackupRepository
    val syncQueueManager: SyncQueueManager
}

class DefaultAppContainer(private val context: Context) : AppContainer {
    override val syncQueueManager: SyncQueueManager by lazy {
        SyncQueueManager(context)
    }

    override val authRepository: AuthRepository by lazy {
        AuthRepositoryImpl()
    }

    override val dashboardRepository: DashboardRepository by lazy {
        DashboardRepositoryImpl()
    }

    override val financeRepository: FinanceRepository by lazy {
        FinanceRepositoryImpl(context = context, syncQueueManager = syncQueueManager)
    }

    override val planningRepository: PlanningRepository by lazy {
        PlanningRepositoryImpl(context = context)
    }

    override val taskRepository: TaskRepository by lazy {
        TaskRepositoryImpl(context = context)
    }

    override val reminderRepository: ReminderRepository by lazy {
        ReminderRepositoryImpl()
    }

    override val backupRepository: BackupRepository by lazy {
        BackupRepositoryImpl()
    }
}
