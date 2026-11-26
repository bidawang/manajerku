package com.example.manajerku.ui.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.manajerku.data.model.PlanItem
import com.example.manajerku.data.model.PlanPriority
import com.example.manajerku.data.model.ReminderItem
import com.example.manajerku.data.model.TaskItem
import com.example.manajerku.data.model.TaskPriority
import com.example.manajerku.data.model.TransactionItem
import com.example.manajerku.data.model.TransactionType
import com.example.manajerku.data.model.UserProfile
import com.example.manajerku.ui.components.EmptyState
import com.example.manajerku.ui.components.LoadingState
import com.example.manajerku.ui.components.SectionHeader
import com.example.manajerku.ui.theme.ExpenseRed
import com.example.manajerku.ui.theme.IncomeGreen
import com.example.manajerku.ui.theme.PriorityHigh
import com.example.manajerku.ui.theme.PriorityLow
import com.example.manajerku.ui.theme.PriorityMedium
import com.example.manajerku.utils.CurrencyFormatter
import com.example.manajerku.utils.DateFormatter
import java.util.Calendar

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToFinance: () -> Unit,
    onNavigateToPlanning: () -> Unit,
    onNavigateToTasks: () -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        if (uiState.isLoading) {
            LoadingState(
                message = "Memuat ringkasan Manajerku...",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header with user greeting & date
                item {
                    UserHeader(
                        user = currentUser,
                        onProfileClick = onNavigateToSettings
                    )
                }

                // Balance & Monthly Finance Summary Card
                item {
                    FinanceSummaryCard(
                        totalBalance = uiState.summary.totalBalance,
                        incomeThisMonth = uiState.summary.totalIncomeThisMonth,
                        expenseThisMonth = uiState.summary.totalExpenseThisMonth,
                        netSavings = uiState.summary.netSavingsThisMonth,
                        onClick = onNavigateToFinance
                    )
                }

                // Today's Activity Summary
                item {
                    ActivityOverviewCard(
                        totalActivities = uiState.summary.totalActivitiesToday,
                        pendingTasks = uiState.summary.pendingTasks.size,
                        upcomingReminders = uiState.summary.upcomingReminders.size
                    )
                }

                // Target Progress Section
                item {
                    SectionHeader(
                        title = "Progress Target & Rencana",
                        actionLabel = "Lihat Semua",
                        onActionClick = onNavigateToPlanning
                    )
                }
                if (uiState.summary.ongoingPlans.isEmpty()) {
                    item {
                        EmptyState(
                            message = "Belum ada rencana masa depan.",
                            description = "Tambahkan target seperti membeli laptop, liburan, dll.",
                            icon = Icons.Default.Flag
                        )
                    }
                } else {
                    items(uiState.summary.ongoingPlans.take(3)) { plan ->
                        PlanProgressCard(plan = plan, onClick = onNavigateToPlanning)
                    }
                }

                // Recent Transactions Section
                item {
                    SectionHeader(
                        title = "Transaksi Terbaru",
                        actionLabel = "Lihat Semua",
                        onActionClick = onNavigateToFinance
                    )
                }
                if (uiState.summary.recentTransactions.isEmpty()) {
                    item {
                        EmptyState(
                            message = "Belum ada transaksi bulan ini.",
                            description = "Catat pemasukan atau pengeluaran harianmu.",
                            icon = Icons.Default.AccountBalanceWallet
                        )
                    }
                } else {
                    items(uiState.summary.recentTransactions.take(4)) { transaction ->
                        TransactionRowItem(transaction = transaction)
                    }
                }

                // Pending Tasks Section
                item {
                    SectionHeader(
                        title = "Tugas Belum Selesai",
                        actionLabel = "Lihat Semua",
                        onActionClick = onNavigateToTasks
                    )
                }
                if (uiState.summary.pendingTasks.isEmpty()) {
                    item {
                        EmptyState(
                            message = "Semua tugas sudah selesai!",
                            description = "Kamu siap untuk tugas baru berikutnya.",
                            icon = Icons.Default.CheckCircleOutline
                        )
                    }
                } else {
                    items(uiState.summary.pendingTasks.take(3)) { task ->
                        TaskRowItem(task = task, onClick = onNavigateToTasks)
                    }
                }

                // Upcoming Reminders Section
                item {
                    SectionHeader(
                        title = "Pengingat Terdekat",
                        actionLabel = "Lihat Semua",
                        onActionClick = onNavigateToReminders
                    )
                }
                if (uiState.summary.upcomingReminders.isEmpty()) {
                    item {
                        EmptyState(
                            message = "Tidak ada pengingat terdekat.",
                            description = "Atur pengingat pembayaran atau kegiatan penting.",
                            icon = Icons.Default.Notifications
                        )
                    }
                } else {
                    items(uiState.summary.upcomingReminders.take(3)) { reminder ->
                        ReminderRowItem(reminder = reminder)
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun UserHeader(
    user: UserProfile?,
    onProfileClick: () -> Unit
) {
    val greeting = rememberGreeting()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$greeting,",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = user?.displayName ?: "Pengguna",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = DateFormatter.formatToIndonesianDate(System.currentTimeMillis()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable { onProfileClick() },
            contentAlignment = Alignment.Center
        ) {
            if (!user?.photoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = user.photoUrl,
                    contentDescription = "Foto Profil",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Profil",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun FinanceSummaryCard(
    totalBalance: Double,
    incomeThisMonth: Double,
    expenseThisMonth: Double,
    netSavings: Double,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total Saldo",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Detail Keuangan",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = CurrencyFormatter.formatRupiah(totalBalance),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Income
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = null,
                                tint = IncomeGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Pemasukan",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = CurrencyFormatter.formatRupiah(incomeThisMonth),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = IncomeGreen
                        )
                    }

                    // Divider dot
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))
                    )

                    // Expense
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                                contentDescription = null,
                                tint = ExpenseRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Pengeluaran",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = CurrencyFormatter.formatRupiah(expenseThisMonth),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = ExpenseRed
                        )
                    }

                    // Net Difference
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Selisih",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = CurrencyFormatter.formatRupiah(netSavings),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (netSavings >= 0) IncomeGreen else ExpenseRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityOverviewCard(
    totalActivities: Int,
    pendingTasks: Int,
    upcomingReminders: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActivityStatItem(
                label = "Tugas Aktif",
                count = pendingTasks.toString(),
                color = MaterialTheme.colorScheme.primary
            )
            ActivityStatItem(
                label = "Pengingat",
                count = upcomingReminders.toString(),
                color = MaterialTheme.colorScheme.secondary
            )
            ActivityStatItem(
                label = "Aktivitas Hari Ini",
                count = totalActivities.toString(),
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
private fun ActivityStatItem(
    label: String,
    count: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PlanProgressCard(
    plan: PlanItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = plan.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                PriorityBadge(priority = plan.priority)
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { plan.progressPercentage / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${CurrencyFormatter.formatRupiah(plan.currentSaved)} / ${CurrencyFormatter.formatRupiah(plan.estimatedCost)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${plan.progressPercentage.toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun TransactionRowItem(transaction: TransactionItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (transaction.type == TransactionType.INCOME)
                                IncomeGreen.copy(alpha = 0.15f)
                            else ExpenseRed.copy(alpha = 0.15f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (transaction.type == TransactionType.INCOME)
                            Icons.AutoMirrored.Filled.TrendingUp
                        else Icons.AutoMirrored.Filled.TrendingDown,
                        contentDescription = null,
                        tint = if (transaction.type == TransactionType.INCOME) IncomeGreen else ExpenseRed,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = transaction.title.ifBlank { "Transaksi" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val dateFormatted = DateFormatter.formatShortDate(transaction.date)
                    val noteText = if (transaction.note.isNotBlank()) " • ${transaction.note}" else ""
                    Text(
                        text = "$dateFormatted$noteText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val prefix = if (transaction.type == TransactionType.INCOME) "+ " else "- "
            val amountColor = if (transaction.type == TransactionType.INCOME) IncomeGreen else ExpenseRed
            Text(
                text = "$prefix${CurrencyFormatter.formatRupiah(transaction.amount)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = amountColor
            )
        }
    }
}

@Composable
private fun TaskRowItem(
    task: TaskItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Deadline: ${DateFormatter.formatOptionalShortDate(task.deadline, "Tanpa Tenggat")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TaskPriorityBadge(priority = task.priority)
        }
    }
}

@Composable
private fun ReminderRowItem(reminder: ReminderItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${DateFormatter.formatShortDate(reminder.dateTime)} • ${DateFormatter.formatTime(reminder.dateTime)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PriorityBadge(priority: PlanPriority) {
    val (text, color) = when (priority) {
        PlanPriority.HIGH -> "Prioritas Tinggi" to PriorityHigh
        PlanPriority.MEDIUM -> "Prioritas Sedang" to PriorityMedium
        PlanPriority.LOW -> "Prioritas Rendah" to PriorityLow
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.15f)
    ) {
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun TaskPriorityBadge(priority: TaskPriority) {
    val (text, color) = when (priority) {
        TaskPriority.HIGH -> "Tinggi" to PriorityHigh
        TaskPriority.MEDIUM -> "Sedang" to PriorityMedium
        TaskPriority.LOW -> "Rendah" to PriorityLow
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.15f)
    ) {
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

private fun rememberGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 4..10 -> "Selamat Pagi"
        in 11..14 -> "Selamat Siang"
        in 15..18 -> "Selamat Sore"
        else -> "Selamat Malam"
    }
}
