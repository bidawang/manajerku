package com.example.manajerku.ui.screens.planning

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.manajerku.data.model.PlanItem
import com.example.manajerku.data.model.PlanStep
import com.example.manajerku.ui.components.EmptyState
import com.example.manajerku.ui.theme.IncomeGreen
import com.example.manajerku.utils.CurrencyFormatter
import com.example.manajerku.utils.DateFormatter
import com.example.manajerku.utils.PlanHierarchyExporter
import com.example.manajerku.utils.Resource
import com.example.manajerku.utils.ThousandSeparatorVisualTransformation
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

private data class HierarchyStepTarget(
    val parentStepId: String?,
    val parentTitle: String
)

private data class StepSavingTarget(
    val stepId: String,
    val stepTitle: String,
    val targetNominal: Double,
    val currentSaved: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanHierarchyScreen(
    planId: String,
    viewModel: PlanningViewModel,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val planFromState = uiState.plans.find { it.id == planId }
    val planFlow = remember(planId) { viewModel.getPlanById(planId) }
    val planResource by planFlow.collectAsState(initial = null)
    val currentPlan = planFromState ?: (planResource as? Resource.Success)?.data

    var expandedNodeIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var addStepTarget by remember { mutableStateOf<HierarchyStepTarget?>(null) }
    var stepSavingTarget by remember { mutableStateOf<StepSavingTarget?>(null) }
    var stepToDelete by remember { mutableStateOf<Pair<String, String>?>(null) } // stepId to title
    var showExportDialog by remember { mutableStateOf(false) }

    // Auto expand all root steps by default once loaded
    var hasAutoExpanded by rememberSaveable(planId) { mutableStateOf(false) }

    LaunchedEffect(currentPlan?.id) {
        if (currentPlan != null && !hasAutoExpanded) {
            val allIds = mutableSetOf<String>()
            fun collectIds(steps: List<PlanStep>) {
                steps.forEach {
                    if (it.substeps.isNotEmpty()) {
                        allIds.add(it.id)
                        collectIds(it.substeps)
                    }
                }
            }
            collectIds(currentPlan.steps)
            expandedNodeIds = allIds
            hasAutoExpanded = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = currentPlan?.title ?: "Hierarki Rencana",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Tahapan & Sub-Tahapan Rencana",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    if (currentPlan != null) {
                        IconButton(onClick = { showExportDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Ekspor Hierarki",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        floatingActionButton = {
            if (currentPlan != null) {
                FloatingActionButton(
                    onClick = {
                        addStepTarget = HierarchyStepTarget(parentStepId = null, parentTitle = "Rencana Utama: ${currentPlan.title}")
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Tambah Tahap Utama")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        if (currentPlan == null && uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (currentPlan == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Rencana tidak ditemukan atau telah dihapus.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Summary Card
                item {
                    PlanSummaryHeaderCard(plan = currentPlan)
                }

                // Steps Section Header
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Daftar Tahapan Hierarki",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        TextButton(
                            onClick = {
                                // Toggle expand/collapse all
                                val allIds = mutableSetOf<String>()
                                fun collectIds(steps: List<PlanStep>) {
                                    steps.forEach {
                                        if (it.substeps.isNotEmpty()) {
                                            allIds.add(it.id)
                                            collectIds(it.substeps)
                                        }
                                    }
                                }
                                collectIds(currentPlan.steps)
                                expandedNodeIds = if (expandedNodeIds.size == allIds.size) emptySet() else allIds
                            }
                        ) {
                            Text(
                                text = if (expandedNodeIds.isNotEmpty()) "Tutup Semua" else "Buka Semua",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                if (currentPlan.steps.isEmpty()) {
                    item {
                        EmptyState(
                            message = "Belum ada tahapan.",
                            description = "Klik tombol + untuk menambahkan tahapan atau sub-langkah rencana.",
                            icon = Icons.Outlined.CheckCircle,
                            modifier = Modifier.padding(vertical = 32.dp)
                        )
                    }
                } else {
                    items(currentPlan.steps.size) { index ->
                        val step = currentPlan.steps[index]
                        CollapsibleStepTreeItem(
                            step = step,
                            level = 0,
                            expandedNodeIds = expandedNodeIds,
                            onToggleExpand = { id ->
                                expandedNodeIds = if (expandedNodeIds.contains(id)) {
                                    expandedNodeIds - id
                                } else {
                                    expandedNodeIds + id
                                }
                            },
                            onToggleCheck = { id ->
                                viewModel.toggleStepCompletion(currentPlan.id, id)
                            },
                            onAddSubStep = { parentId, parentTitle ->
                                addStepTarget = HierarchyStepTarget(parentId, parentTitle)
                            },
                            onAddSaving = { stepId, stepTitle, targetNominal, currentSaved ->
                                stepSavingTarget = StepSavingTarget(stepId, stepTitle, targetNominal, currentSaved)
                            },
                            onDeleteStep = { id, title ->
                                stepToDelete = Pair(id, title)
                            }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(72.dp))
                }
            }
        }
    }

    // Dialog: Export PDF or Image
    if (showExportDialog && currentPlan != null) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = {
                Text(
                    text = "Ekspor Hierarki Rencana",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Pilih format dokumen untuk '${currentPlan.title}':",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    // Option 1: Tree Diagram Image (PNG) like Draw.io
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Bagan Pohon Visual (.png)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Diagram bertingkat (kotak & garis) persis Draw.io",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        showExportDialog = false
                                        try {
                                            val path = PlanHierarchyExporter.downloadTreeDiagramImage(context, currentPlan)
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Berhasil diunduh ke: $path")
                                            }
                                        } catch (e: Exception) {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Gagal mengunduh: ${e.message}")
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Unduh ke Internal", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Button(
                                    onClick = {
                                        showExportDialog = false
                                        try {
                                            val uri = PlanHierarchyExporter.exportToTreeDiagramImage(context, currentPlan)
                                            PlanHierarchyExporter.shareFile(
                                                context = context,
                                                uri = uri,
                                                mimeType = "image/png",
                                                title = "Bagan Pohon - ${currentPlan.title}.png"
                                            )
                                        } catch (e: Exception) {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Gagal membagikan bagan: ${e.message}")
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Bagikan", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    // Option 2: File Draw.io (.drawio)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "File Draw.io (.drawio)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Bisa dibuka & diedit langsung di diagrams.net (Draw.io)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        showExportDialog = false
                                        try {
                                            val path = PlanHierarchyExporter.downloadDrawioFile(context, currentPlan)
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Berhasil diunduh ke: $path")
                                            }
                                        } catch (e: Exception) {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Gagal mengunduh: ${e.message}")
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Unduh ke Internal", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Button(
                                    onClick = {
                                        showExportDialog = false
                                        try {
                                            val uri = PlanHierarchyExporter.exportToDrawioFile(context, currentPlan)
                                            PlanHierarchyExporter.shareFile(
                                                context = context,
                                                uri = uri,
                                                mimeType = "application/xml",
                                                title = "Hierarki - ${currentPlan.title}.drawio"
                                            )
                                        } catch (e: Exception) {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Gagal membagikan file: ${e.message}")
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Bagikan", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    // Option 3: PDF Document (.pdf)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Dokumen PDF (.pdf)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Format dokumen A4 lengkap untuk dicetak atau diarsipkan",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        showExportDialog = false
                                        try {
                                            val path = PlanHierarchyExporter.downloadPdf(context, currentPlan)
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Berhasil diunduh ke: $path")
                                            }
                                        } catch (e: Exception) {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Gagal mengunduh: ${e.message}")
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Unduh ke Internal", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Button(
                                    onClick = {
                                        showExportDialog = false
                                        try {
                                            val uri = PlanHierarchyExporter.exportToPdf(context, currentPlan)
                                            PlanHierarchyExporter.shareFile(
                                                context = context,
                                                uri = uri,
                                                mimeType = "application/pdf",
                                                title = "Hierarki - ${currentPlan.title}.pdf"
                                            )
                                        } catch (e: Exception) {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Gagal membagikan PDF: ${e.message}")
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Bagikan", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    // Dialog: Add Sub-step
    addStepTarget?.let { target ->
        AddSubStepDialog(
            parentTitle = target.parentTitle,
            onDismiss = { addStepTarget = null },
            onConfirm = { title, targetDate, estimatedCost ->
                val newStep = PlanStep(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    isCompleted = false,
                    targetDate = targetDate,
                    estimatedCost = estimatedCost,
                    currentSaved = 0.0,
                    substeps = emptyList()
                )
                viewModel.addStepToPlan(planId, target.parentStepId, newStep)
                // Auto expand parent
                target.parentStepId?.let { parentId ->
                    expandedNodeIds = expandedNodeIds + parentId
                }
                addStepTarget = null
            }
        )
    }

    // Dialog: Add Saving to Step
    stepSavingTarget?.let { target ->
        AddStepSavingDialog(
            target = target,
            onDismiss = { stepSavingTarget = null },
            onConfirm = { amount ->
                viewModel.addSavingToStep(planId, target.stepId, amount)
                stepSavingTarget = null
            }
        )
    }

    // Dialog: Delete Step confirmation
    stepToDelete?.let { (stepId, title) ->
        AlertDialog(
            onDismissRequest = { stepToDelete = null },
            title = { Text("Hapus Tahapan") },
            text = { Text("Apakah Anda yakin ingin menghapus \"$title\" beserta semua sub-tahapannya?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteStepFromPlan(planId, stepId)
                        stepToDelete = null
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { stepToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun PlanSummaryHeaderCard(plan: PlanItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = plan.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${plan.completedStepsCount}/${plan.totalStepsCount} Selesai",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (plan.description.isNotBlank()) {
                Text(
                    text = plan.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Financial & Progress
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Terkumpul: ${CurrencyFormatter.formatRupiah(plan.currentSaved)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = IncomeGreen
                    )
                    Text(
                        text = "Target: ${CurrencyFormatter.formatRupiah(plan.estimatedCost)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LinearProgressIndicator(
                    progress = { (plan.progressPercentage / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    strokeCap = StrokeCap.Round
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Progress Keseluruhan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${plan.progressPercentage}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun CollapsibleStepTreeItem(
    step: PlanStep,
    level: Int,
    expandedNodeIds: Set<String>,
    onToggleExpand: (String) -> Unit,
    onToggleCheck: (String) -> Unit,
    onAddSubStep: (parentId: String, parentTitle: String) -> Unit,
    onAddSaving: (stepId: String, stepTitle: String, targetNominal: Double, currentSaved: Double) -> Unit,
    onDeleteStep: (id: String, title: String) -> Unit
) {
    val isExpanded = expandedNodeIds.contains(step.id)
    val hasSubsteps = step.substeps.isNotEmpty()
    val indentPadding = (level * 16).dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentPadding)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (step.isCompleted) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                } else if (level == 0) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                }
            ),
            border = if (level > 0) {
                borderModifierForLevel(level)
            } else null
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                // Top Row: Expand chevron + Checkbox + Title + Delete
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Expand/Collapse Chevron (if has substeps)
                    if (hasSubsteps) {
                        IconButton(
                            onClick = { onToggleExpand(step.id) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (isExpanded) "Tutup" else "Buka",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(32.dp))
                    }

                    // Checkbox icon
                    IconButton(
                        onClick = { onToggleCheck(step.id) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (step.isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = if (step.isCompleted) "Selesai" else "Belum selesai",
                            tint = if (step.isCompleted) IncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Title
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (level == 0) FontWeight.SemiBold else FontWeight.Normal,
                            textDecoration = if (step.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (step.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        )

                        // Target Date badge if set
                        step.targetDate?.let { date ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = DateFormatter.formatShortDate(date),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Delete button
                    IconButton(
                        onClick = { onDeleteStep(step.id, step.title) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Hapus",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Financial Target Row for this Step (if estimatedCost > 0 or currentSaved > 0)
                if (step.estimatedCost > 0 || step.currentSaved > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 32.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Terkumpul: ${CurrencyFormatter.formatRupiah(step.currentSaved)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IncomeGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (step.estimatedCost > 0) {
                                    Text(
                                        text = "Target: ${CurrencyFormatter.formatRupiah(step.estimatedCost)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (step.estimatedCost > 0) {
                                val stepProgress = (step.currentSaved / step.estimatedCost).toFloat().coerceIn(0f, 1f)
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { stepProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp)),
                                    color = IncomeGreen,
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }

                // Action Buttons Row: [+ Nabung] and [+ Sub-Tahap]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 32.dp, top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Button Nabung
                    OutlinedButton(
                        onClick = {
                            onAddSaving(step.id, step.title, step.estimatedCost, step.currentSaved)
                        },
                        modifier = Modifier.height(30.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Savings,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = IncomeGreen
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "+ Nabung",
                            style = MaterialTheme.typography.labelSmall,
                            color = IncomeGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Button Tambah Sub-Tahap
                    OutlinedButton(
                        onClick = {
                            onAddSubStep(step.id, step.title)
                        },
                        modifier = Modifier.height(30.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "+ Sub-Tahap",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Animated Dropdown of Sub-Steps
        AnimatedVisibility(
            visible = isExpanded && hasSubsteps,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                step.substeps.forEach { childStep ->
                    CollapsibleStepTreeItem(
                        step = childStep,
                        level = level + 1,
                        expandedNodeIds = expandedNodeIds,
                        onToggleExpand = onToggleExpand,
                        onToggleCheck = onToggleCheck,
                        onAddSubStep = onAddSubStep,
                        onAddSaving = onAddSaving,
                        onDeleteStep = onDeleteStep
                    )
                }
            }
        }
    }
}

@Composable
private fun borderModifierForLevel(level: Int): androidx.compose.foundation.BorderStroke {
    val alpha = (0.25f - (level * 0.05f)).coerceAtLeast(0.1f)
    return androidx.compose.foundation.BorderStroke(
        width = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha)
    )
}

@Composable
private fun AddSubStepDialog(
    parentTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (title: String, targetDate: Long?, estimatedCost: Double) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf<Long?>(null) }
    var estimatedCostText by remember { mutableStateOf("") }
    val context = LocalContext.current
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Tambah Tahapan",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Di bawah: $parentTitle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        isError = false
                    },
                    label = { Text("Nama Tahap / Sub-Tahap") },
                    placeholder = { Text("Contoh: Riset spesifikasi, DP 20%") },
                    singleLine = true,
                    isError = isError,
                    supportingText = if (isError) { { Text("Nama tahapan tidak boleh kosong") } } else null,
                    modifier = Modifier.fillMaxWidth()
                )

                // Optional Target Nominal (Nabung / Biaya)
                OutlinedTextField(
                    value = estimatedCostText,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }
                        estimatedCostText = digits
                    },
                    label = { Text("Target Biaya / Tabungan (Opsional)") },
                    placeholder = { Text("0") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    visualTransformation = ThousandSeparatorVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Optional Target Deadline Date
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Target Deadline (Opsional)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = targetDate?.let { DateFormatter.formatShortDate(it) } ?: "Belum diatur",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (targetDate != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row {
                        if (targetDate != null) {
                            TextButton(onClick = { targetDate = null }) {
                                Text("Hapus")
                            }
                        }
                        Button(
                            onClick = {
                                val cal = Calendar.getInstance()
                                targetDate?.let { cal.timeInMillis = it }
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        val selectedCal = Calendar.getInstance()
                                        selectedCal.set(y, m, d, 23, 59, 59)
                                        targetDate = selectedCal.timeInMillis
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            }
                        ) {
                            Text(if (targetDate == null) "Pilih Tanggal" else "Ubah")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        isError = true
                    } else {
                        val cost = estimatedCostText.toDoubleOrNull() ?: 0.0
                        onConfirm(title.trim(), targetDate, cost)
                    }
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun AddStepSavingDialog(
    target: StepSavingTarget,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Nabung ke Tahapan",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = target.stepTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (target.targetNominal > 0) {
                    Text(
                        text = "Target: ${CurrencyFormatter.formatRupiah(target.targetNominal)} | Terkumpul: ${CurrencyFormatter.formatRupiah(target.currentSaved)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = IncomeGreen
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }
                        amountText = digits
                        isError = false
                    },
                    label = { Text("Jumlah Setoran") },
                    placeholder = { Text("0") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    visualTransformation = ThousandSeparatorVisualTransformation(),
                    singleLine = true,
                    isError = isError,
                    supportingText = if (isError) { { Text("Nominal setoran harus lebih dari 0") } } else null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    if (amount <= 0.0) {
                        isError = true
                    } else {
                        onConfirm(amount)
                    }
                }
            ) {
                Text("Tambah Tabungan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
