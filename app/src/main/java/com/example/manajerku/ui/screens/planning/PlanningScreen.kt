package com.example.manajerku.ui.screens.planning

import android.app.DatePickerDialog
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Savings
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.manajerku.data.model.PlanItem
import com.example.manajerku.data.model.PlanPriority
import com.example.manajerku.data.model.PlanStatus
import com.example.manajerku.data.model.PlanStep
import com.example.manajerku.ui.components.EmptyState
import com.example.manajerku.ui.components.LoadingState
import com.example.manajerku.ui.theme.IncomeGreen
import com.example.manajerku.ui.theme.PriorityHigh
import com.example.manajerku.ui.theme.PriorityLow
import com.example.manajerku.ui.theme.PriorityMedium
import com.example.manajerku.utils.CurrencyFormatter
import com.example.manajerku.utils.DateFormatter
import com.example.manajerku.utils.ThousandSeparatorVisualTransformation
import java.util.Calendar
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanningScreen(
    viewModel: PlanningViewModel,
    onNavigateToHierarchy: (planId: String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPlanSheet by remember { mutableStateOf(false) }
    var planToEdit by remember { mutableStateOf<PlanItem?>(null) }
    var planToAddSaving by remember { mutableStateOf<PlanItem?>(null) }
    var planToDelete by remember { mutableStateOf<PlanItem?>(null) }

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
                        text = "Perencanaan & Target",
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
                    planToEdit = null
                    showPlanSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Tambah Rencana")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        if (uiState.isLoading) {
            LoadingState(message = "Memuat target & rencana...")
        } else if (uiState.plans.isEmpty()) {
            EmptyState(
                message = "Belum ada rencana masa depan.",
                description = "Buat rencana seperti membeli laptop, liburan, atau target dana darurat.",
                icon = Icons.Default.Flag,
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(uiState.plans, key = { it.id }) { plan ->
                    PlanCard(
                        plan = plan,
                        onEditClick = {
                            planToEdit = plan
                            showPlanSheet = true
                        },
                        onAddSavingClick = {
                            planToAddSaving = plan
                        },
                        onDeleteClick = {
                            planToDelete = plan
                        },
                        onViewHierarchyClick = {
                            onNavigateToHierarchy(plan.id)
                        }
                    )
                }
            }
        }
    }

    // Modal Bottom Sheet: Add/Edit Plan
    if (showPlanSheet) {
        AddEditPlanBottomSheet(
            initialPlan = planToEdit,
            onDismiss = { showPlanSheet = false },
            onSave = { title, description, targetDate, estimatedCost, currentSaved, priority, status ->
                viewModel.savePlan(
                    id = planToEdit?.id.orEmpty(),
                    title = title,
                    description = description,
                    targetDate = targetDate,
                    estimatedCost = estimatedCost,
                    currentSaved = currentSaved,
                    priority = priority,
                    status = status,
                    steps = planToEdit?.steps.orEmpty()
                )
                showPlanSheet = false
            }
        )
    }

    // Add Saving Dialog
    planToAddSaving?.let { plan ->
        AddSavingDialog(
            planTitle = plan.title,
            onDismiss = { planToAddSaving = null },
            onConfirm = { amount ->
                viewModel.addSaving(plan.id, amount)
                planToAddSaving = null
            }
        )
    }

    // Delete Confirmation Dialog
    planToDelete?.let { plan ->
        AlertDialog(
            onDismissRequest = { planToDelete = null },
            title = { Text("Hapus Rencana") },
            text = { Text("Apakah Anda yakin ingin menghapus rencana '${plan.title}'?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deletePlan(plan.id)
                        planToDelete = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { planToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun PlanCard(
    plan: PlanItem,
    onEditClick: () -> Unit,
    onAddSavingClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onViewHierarchyClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditClick() },
        shape = RoundedCornerShape(18.dp),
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = plan.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                PriorityBadge(priority = plan.priority)
            }

            if (plan.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = plan.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Progress bar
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

            if (plan.estimatedCost > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Terkumpul: ${CurrencyFormatter.formatRupiah(plan.currentSaved)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = IncomeGreen
                    )
                    Text(
                        text = "Target: ${CurrencyFormatter.formatRupiah(plan.estimatedCost)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Target Waktu: ${DateFormatter.formatOptionalShortDate(plan.targetDate, "Tanpa Target Waktu")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
                Text(
                    text = "${plan.progressPercentage.toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Steps count indicator if available
            if (plan.totalStepsCount > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "📋 Tahapan: ${plan.completedStepsCount}/${plan.totalStepsCount} Selesai",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Button to open Hierarchy / Sub-plans
                OutlinedButton(
                    onClick = onViewHierarchyClick,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.List,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hierarki & Tahap", style = MaterialTheme.typography.labelMedium)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (plan.estimatedCost > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        OutlinedButton(
                            onClick = onAddSavingClick,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Savings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nabung", style = MaterialTheme.typography.labelMedium)
                        }
                    }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditPlanBottomSheet(
    initialPlan: PlanItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, targetDate: Long?, estimatedCost: Double, currentSaved: Double, priority: PlanPriority, status: PlanStatus) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(initialPlan?.title.orEmpty()) }
    var description by remember { mutableStateOf(initialPlan?.description.orEmpty()) }
    var estimatedCostString by remember { mutableStateOf(if (initialPlan != null && initialPlan.estimatedCost > 0) initialPlan.estimatedCost.toLong().toString() else "") }
    var currentSavedString by remember { mutableStateOf(if (initialPlan != null) initialPlan.currentSaved.toLong().toString() else "0") }
    var hasTargetDate by remember { mutableStateOf(initialPlan?.targetDate != null) }
    var targetDate by remember { mutableLongStateOf(initialPlan?.targetDate ?: (System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000)) }
    var priority by remember { mutableStateOf(initialPlan?.priority ?: PlanPriority.MEDIUM) }
    var status by remember { mutableStateOf(initialPlan?.status ?: PlanStatus.IN_PROGRESS) }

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
                text = if (initialPlan == null) "Buat Rencana Baru" else "Edit Rencana",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Title
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Nama Rencana") },
                placeholder = { Text("Contoh: Membeli Laptop Baru, Liburan ke Bali") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Description
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Deskripsi (Opsional)") },
                placeholder = { Text("Spesifikasi atau detail rencana...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Target Estimated Cost (Opsional bila rencana berbasis aksi/tahapan)
            OutlinedTextField(
                value = estimatedCostString,
                onValueChange = { if (it.all { char -> char.isDigit() }) estimatedCostString = it },
                label = { Text("Estimasi Biaya Target (Rp - Opsional)") },
                prefix = { Text("Rp ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                visualTransformation = ThousandSeparatorVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Current Saved (if creating with initial savings)
            if (estimatedCostString.isNotBlank() && (estimatedCostString.toDoubleOrNull() ?: 0.0) > 0) {
                OutlinedTextField(
                    value = currentSavedString,
                    onValueChange = { if (it.all { char -> char.isDigit() }) currentSavedString = it },
                    label = { Text("Dana Terkumpul Saat Ini (Rp)") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    visualTransformation = ThousandSeparatorVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            // Target Date Switch & Picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tetapkan Target Waktu",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Switch(
                    checked = hasTargetDate,
                    onCheckedChange = { hasTargetDate = it }
                )
            }

            if (hasTargetDate) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val calendar = Calendar.getInstance().apply { timeInMillis = targetDate }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    calendar.set(y, m, d)
                                    targetDate = calendar.timeInMillis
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
                            text = "Target Selesai",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = DateFormatter.formatShortDate(targetDate),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Priority Selector
            Text(
                text = "Prioritas",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PlanPriority.values().forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = {
                            val label = when (p) {
                                PlanPriority.HIGH -> "Tinggi"
                                PlanPriority.MEDIUM -> "Sedang"
                                PlanPriority.LOW -> "Rendah"
                            }
                            Text(label)
                        }
                    )
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    val cost = estimatedCostString.toDoubleOrNull() ?: 0.0
                    val saved = currentSavedString.toDoubleOrNull() ?: 0.0

                    if (title.isBlank()) {
                        validationError = "Nama rencana wajib diisi"
                        return@Button
                    }
                    validationError = null
                    val finalTargetDate = if (hasTargetDate) targetDate else null
                    onSave(title.trim(), description.trim(), finalTargetDate, cost, saved, priority, status)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Simpan Rencana", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AddSavingDialog(
    planTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double) -> Unit
) {
    var amountString by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Tabungan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Menambahkan tabungan untuk target '$planTitle':",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = amountString,
                    onValueChange = { if (it.all { c -> c.isDigit() }) amountString = it },
                    label = { Text("Nominal Tambahan (Rp)") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    visualTransformation = ThousandSeparatorVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(text = error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountString.toDoubleOrNull() ?: 0.0
                    if (amount <= 0) {
                        error = "Nominal harus lebih dari 0"
                        return@Button
                    }
                    onConfirm(amount)
                }
            ) {
                Text("Tambah")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
