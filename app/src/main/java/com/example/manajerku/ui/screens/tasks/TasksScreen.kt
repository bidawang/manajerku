package com.example.manajerku.ui.screens.tasks

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.manajerku.data.model.SubTask
import com.example.manajerku.data.model.TaskItem
import com.example.manajerku.data.model.TaskPriority
import com.example.manajerku.data.model.TaskStatus
import com.example.manajerku.ui.components.EmptyState
import com.example.manajerku.ui.components.LoadingState
import com.example.manajerku.ui.theme.IncomeGreen
import com.example.manajerku.ui.theme.PriorityHigh
import com.example.manajerku.ui.theme.PriorityLow
import com.example.manajerku.ui.theme.PriorityMedium
import com.example.manajerku.utils.DateFormatter
import java.util.Calendar
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    viewModel: TasksViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showTaskSheet by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<TaskItem?>(null) }
    var taskToDelete by remember { mutableStateOf<TaskItem?>(null) }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Manajemen Tugas",
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    taskToEdit = null
                    showTaskSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Tambah Tugas")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Filter Status Chips
            TaskStatusFilterRow(
                selectedStatus = uiState.selectedStatusFilter,
                onStatusSelected = { viewModel.setFilterStatus(it) }
            )

            if (uiState.isLoading) {
                LoadingState(message = "Memuat daftar tugas...")
            } else if (uiState.filteredTasks.isEmpty()) {
                EmptyState(
                    message = "Tidak ada tugas pada filter ini.",
                    description = "Ketuk tombol (+) untuk membuat tugas baru dengan checklist subtugas.",
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.filteredTasks, key = { it.id }) { task ->
                        TaskCardItem(
                            task = task,
                            onStatusToggle = {
                                val nextStatus = when (task.status) {
                                    TaskStatus.TODO -> TaskStatus.IN_PROGRESS
                                    TaskStatus.IN_PROGRESS -> TaskStatus.COMPLETED
                                    TaskStatus.COMPLETED -> TaskStatus.TODO
                                }
                                viewModel.updateTaskStatus(task.id, nextStatus)
                            },
                            onSubTaskToggle = { subTaskId ->
                                viewModel.toggleSubTask(task.id, subTaskId)
                            },
                            onEditClick = {
                                taskToEdit = task
                                showTaskSheet = true
                            },
                            onDeleteClick = {
                                taskToDelete = task
                            }
                        )
                    }
                }
            }
        }
    }

    // Modal Bottom Sheet: Add/Edit Task
    if (showTaskSheet) {
        AddEditTaskBottomSheet(
            initialTask = taskToEdit,
            onDismiss = { showTaskSheet = false },
            onSave = { title, description, deadline, priority, status, subtasks ->
                viewModel.saveTask(
                    id = taskToEdit?.id.orEmpty(),
                    title = title,
                    description = description,
                    deadline = deadline,
                    priority = priority,
                    status = status,
                    subtasks = subtasks
                )
                showTaskSheet = false
            }
        )
    }

    // Delete Confirmation Dialog
    taskToDelete?.let { task ->
        AlertDialog(
            onDismissRequest = { taskToDelete = null },
            title = { Text("Hapus Tugas") },
            text = { Text("Apakah Anda yakin ingin menghapus tugas '${task.title}'?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTask(task.id)
                        taskToDelete = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { taskToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun TaskStatusFilterRow(
    selectedStatus: TaskStatus?,
    onStatusSelected: (TaskStatus?) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(
                selected = selectedStatus == null,
                onClick = { onStatusSelected(null) },
                label = { Text("Semua") }
            )
        }
        item {
            FilterChip(
                selected = selectedStatus == TaskStatus.TODO,
                onClick = { onStatusSelected(TaskStatus.TODO) },
                label = { Text("Belum Dikerjakan") }
            )
        }
        item {
            FilterChip(
                selected = selectedStatus == TaskStatus.IN_PROGRESS,
                onClick = { onStatusSelected(TaskStatus.IN_PROGRESS) },
                label = { Text("Sedang Berjalan") }
            )
        }
        item {
            FilterChip(
                selected = selectedStatus == TaskStatus.COMPLETED,
                onClick = { onStatusSelected(TaskStatus.COMPLETED) },
                label = { Text("Selesai") }
            )
        }
    }
}

@Composable
private fun TaskCardItem(
    task: TaskItem,
    onStatusToggle: () -> Unit,
    onSubTaskToggle: (String) -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onStatusToggle,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = when (task.status) {
                                TaskStatus.COMPLETED -> Icons.Default.CheckCircle
                                else -> Icons.Default.RadioButtonUnchecked
                            },
                            contentDescription = "Ubah Status",
                            tint = when (task.status) {
                                TaskStatus.COMPLETED -> IncomeGreen
                                TaskStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primary
                                TaskStatus.TODO -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = if (task.status == TaskStatus.COMPLETED) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (task.status == TaskStatus.COMPLETED) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Deadline: ${DateFormatter.formatOptionalShortDate(task.deadline, "Tanpa Tenggat")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TaskPriorityBadge(priority = task.priority)
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (task.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 40.dp)
                )
            }

            // Subtasks checklist
            if (task.subtasks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    task.subtasks.forEach { sub ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSubTaskToggle(sub.id) }
                        ) {
                            Checkbox(
                                checked = sub.isCompleted,
                                onCheckedChange = { onSubTaskToggle(sub.id) },
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodySmall,
                                textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (sub.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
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
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditTaskBottomSheet(
    initialTask: TaskItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, deadline: Long?, priority: TaskPriority, status: TaskStatus, subtasks: List<SubTask>) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(initialTask?.title.orEmpty()) }
    var description by remember { mutableStateOf(initialTask?.description.orEmpty()) }
    var hasDeadline by remember { mutableStateOf(initialTask?.deadline != null) }
    var deadline by remember { mutableLongStateOf(initialTask?.deadline ?: (System.currentTimeMillis() + 24 * 60 * 60 * 1000)) }
    var priority by remember { mutableStateOf(initialTask?.priority ?: TaskPriority.MEDIUM) }
    var status by remember { mutableStateOf(initialTask?.status ?: TaskStatus.TODO) }

    val subtasks = remember {
        mutableStateListOf<SubTask>().apply {
            if (initialTask != null) {
                addAll(initialTask.subtasks)
            }
        }
    }
    var newSubtaskTitle by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initialTask == null) "Buat Tugas Baru" else "Edit Tugas",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Title
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Judul Tugas") },
                placeholder = { Text("Contoh: Selesaikan laporan keuangan") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Description
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Deskripsi (Opsional)") },
                placeholder = { Text("Detail pengerjaan tugas...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Deadline Switch & Picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tetapkan Tenggat Waktu",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Switch(
                    checked = hasDeadline,
                    onCheckedChange = { hasDeadline = it }
                )
            }

            if (hasDeadline) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val calendar = Calendar.getInstance().apply { timeInMillis = deadline }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    calendar.set(y, m, d)
                                    deadline = calendar.timeInMillis
                                },
                                calendar.get(Calendar.YEAR),
                                calendar.get(Calendar.MONTH),
                                calendar.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Tenggat Waktu (Deadline)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = DateFormatter.formatShortDate(deadline),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Priority Chips
            Text(text = "Prioritas", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskPriority.values().forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = {
                            val label = when (p) {
                                TaskPriority.HIGH -> "Tinggi"
                                TaskPriority.MEDIUM -> "Sedang"
                                TaskPriority.LOW -> "Rendah"
                            }
                            Text(label)
                        }
                    )
                }
            }

            // Checklist Subtasks Section
            Text(text = "Subtugas (Checklist)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newSubtaskTitle,
                    onValueChange = { newSubtaskTitle = it },
                    placeholder = { Text("Tambah subtugas...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (newSubtaskTitle.isNotBlank()) {
                            subtasks.add(SubTask(id = UUID.randomUUID().toString(), title = newSubtaskTitle.trim(), isCompleted = false))
                            newSubtaskTitle = ""
                        }
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Tambah")
                }
            }

            // Subtask items list
            subtasks.forEachIndexed { index, sub ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "• ${sub.title}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { subtasks.removeAt(index) }, modifier = Modifier.size(24.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Hapus Subtugas", modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (validationError != null) {
                Text(text = validationError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = {
                    if (title.isBlank()) {
                        validationError = "Judul tugas wajib diisi"
                        return@Button
                    }
                    validationError = null
                    val finalDeadline = if (hasDeadline) deadline else null
                    onSave(title.trim(), description.trim(), finalDeadline, priority, status, subtasks.toList())
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Simpan Tugas", fontWeight = FontWeight.Bold)
            }
        }
    }
}
