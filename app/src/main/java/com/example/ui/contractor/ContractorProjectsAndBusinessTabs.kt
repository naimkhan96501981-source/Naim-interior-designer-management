package com.example.ui.contractor

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.ui.components.LuxuryFormatters
import com.example.ui.components.LuxuryKpiCard
import com.example.ui.components.StatusPill
import com.example.ui.components.projectHeroDrawable
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun ContractorProjectsAndCarpentryTab(
    projects: List<ProjectSiteEntity>,
    tasks: List<CarpentryTaskEntity>,
    workers: List<WorkerEntity>,
    onSaveProject: (ProjectSiteEntity) -> Unit,
    onSaveTask: (CarpentryTaskEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    var showProjectDialog by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<ProjectSiteEntity?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<CarpentryTaskEntity?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Project Sites & Interiors", style = MaterialTheme.typography.titleLarge, color = ChampagneGold)
                Button(
                    onClick = { showProjectDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addProject)
                }
            }
        }

        items(projects, key = { it.id }) { project ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column {
                    Image(
                        painter = painterResource(id = projectHeroDrawable(project.heroImageKey)),
                        contentDescription = project.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${project.siteCode} • ${project.name}", style = MaterialTheme.typography.titleMedium)
                                Text("${project.clientName} • ${project.address}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(project.category, ChampagneGold, SoftGoldTint)
                        }
                        Text(project.notes, style = MaterialTheme.typography.bodyMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Budget: ${LuxuryFormatters.formatInr(project.budgetInr)}", style = MaterialTheme.typography.labelLarge, color = VerifiedEmerald)
                            Text("Geofence: ${project.geofenceRadiusMeters.roundToInt()}m", style = MaterialTheme.typography.labelSmall)
                        }
                        LinearProgressIndicator(
                            progress = { project.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                            color = ChampagneGold
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Completion: ${project.progressPercent}% (${project.status})", style = MaterialTheme.typography.labelMedium)
                            TextButton(onClick = { editingProject = project }) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Update Site")
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Carpenter Work Management", style = MaterialTheme.typography.titleLarge, color = ChampagneGold)
                OutlinedButton(onClick = { showTaskDialog = true }) {
                    Icon(Icons.Default.Handyman, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addCarpentryTask)
                }
            }
        }

        items(tasks, key = { it.id }) { task ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(task.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        StatusPill(task.status, BrightGold, SoftGoldTint)
                    }
                    Text("${task.projectName} • ${task.unitType} (${task.dimensions})", style = MaterialTheme.typography.bodyMedium, color = ChampagneGold)
                    Text("Material: ${task.materialSpec}", style = MaterialTheme.typography.bodyMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Artisan: ${task.assignedWorkerName} • ${task.completionPercent}%", style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = { editingTask = task }) {
                            Text("Update Progress")
                        }
                    }
                }
            }
        }
    }

    if (showProjectDialog || editingProject != null) {
        AddProjectDialog(
            initial = editingProject,
            nextCode = "PRJ-10${projects.size + 1}",
            onDismiss = {
                showProjectDialog = false
                editingProject = null
            },
            onSave = {
                onSaveProject(it)
                showProjectDialog = false
                editingProject = null
            }
        )
    }

    if (showTaskDialog || editingTask != null) {
        AddCarpentryTaskDialog(
            initial = editingTask,
            projects = projects,
            workers = workers,
            onDismiss = {
                showTaskDialog = false
                editingTask = null
            },
            onSave = {
                onSaveTask(it)
                showTaskDialog = false
                editingTask = null
            }
        )
    }
}

@Composable
fun ContractorBusinessTab(
    projects: List<ProjectSiteEntity>,
    quotations: List<CustomerQuotationEntity>,
    inventory: List<MaterialInventoryEntity>,
    finance: List<BusinessFinanceEntity>,
    attendance: List<AttendanceRecordEntity>,
    onSaveQuotation: (CustomerQuotationEntity) -> Unit,
    onSaveInventory: (MaterialInventoryEntity) -> Unit,
    onAdjustInventory: (MaterialInventoryEntity, Double) -> Unit,
    onAddFinance: (BusinessFinanceEntity) -> Unit,
    buildReportText: () -> String
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var subTab by remember { mutableIntStateOf(0) }
    var showQuoteDialog by remember { mutableStateOf(false) }
    var showInventoryDialog by remember { mutableStateOf(false) }
    var showFinanceDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = subTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = ChampagneGold,
            edgePadding = 12.dp
        ) {
            Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text(strings.quotationsTab) })
            Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text(strings.inventoryTab) })
            Tab(selected = subTab == 2, onClick = { subTab = 2 }, text = { Text(strings.financeTab) })
            Tab(selected = subTab == 3, onClick = { subTab = 3 }, text = { Text(strings.reportsTab) })
        }

        when (subTab) {
            0 -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Button(
                        onClick = { showQuoteDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Default.RequestQuote, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.addQuotation, fontWeight = FontWeight.Bold)
                    }
                }
                items(quotations, key = { it.id }) { q ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${q.quoteNumber} • ${q.customerName}", style = MaterialTheme.typography.titleMedium)
                                StatusPill(q.status, if (q.status == "Approved") VerifiedEmerald else ChampagneGold, SoftGoldTint)
                            }
                            Text(q.projectTitle, style = MaterialTheme.typography.bodyLarge, color = ChampagneGold)
                            Text("Design: ${q.designScope}", style = MaterialTheme.typography.bodyMedium)
                            Text("Carpentry: ${q.carpentryScope}", style = MaterialTheme.typography.bodyMedium)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Total: ${LuxuryFormatters.formatInr(q.totalAmountInr)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(onClick = {
                                        val quoteText = buildString {
                                            appendLine("NAIM INTERIOR DESIGNER PRO — CLIENT QUOTATION")
                                            appendLine("Quote #: ${q.quoteNumber} | Status: ${q.status}")
                                            appendLine("Client: ${q.customerName} (${q.customerPhone})")
                                            appendLine("Project: ${q.projectTitle}")
                                            appendLine("Design Scope: ${q.designScope}")
                                            appendLine("Carpentry Scope: ${q.carpentryScope}")
                                            appendLine("Material: ${LuxuryFormatters.formatInr(q.materialCostInr)}")
                                            appendLine("Labour: ${LuxuryFormatters.formatInr(q.labourCostInr)}")
                                            appendLine("Design Fee: ${LuxuryFormatters.formatInr(q.designFeeInr)}")
                                            appendLine("Total Quotation: ${LuxuryFormatters.formatInr(q.totalAmountInr)}")
                                        }
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Quotation ${q.quoteNumber} - ${q.projectTitle}")
                                            putExtra(Intent.EXTRA_TEXT, quoteText)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share Client Quotation"))
                                    }) {
                                        Icon(Icons.Default.Share, contentDescription = "Share quotation", tint = ChampagneGold)
                                    }
                                    if (q.status != "Approved") {
                                        OutlinedButton(onClick = { onSaveQuotation(q.copy(status = "Approved")) }) {
                                            Text("Approve")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Button(
                        onClick = { showInventoryDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Default.Inventory2, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.addInventoryItem, fontWeight = FontWeight.Bold)
                    }
                }
                items(inventory, key = { it.id }) { item ->
                    val lowStock = item.quantityInStock <= item.minReorderLevel
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (lowStock) WarningAmber else MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.itemCode} • ${item.name}", style = MaterialTheme.typography.titleMedium)
                                Text("${item.category} • ${LuxuryFormatters.formatInr(item.unitCostInr)}/${item.unit}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (lowStock) {
                                    Spacer(Modifier.height(4.dp))
                                    StatusPill("Low Stock (Min ${item.minReorderLevel.roundToInt()})", WarningAmber, WarningAmberBg)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onAdjustInventory(item, -1.0) }) {
                                    Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Decrease stock")
                                }
                                Text("${item.quantityInStock.roundToInt()} ${item.unit}", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                                IconButton(onClick = { onAdjustInventory(item, 1.0) }) {
                                    Icon(Icons.Default.AddCircleOutline, contentDescription = "Increase stock", tint = ChampagneGold)
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                val income = finance.filter { it.entryType == "CLIENT_PAYMENT" }.sumOf { it.amountInr }
                val expense = finance.filter { it.entryType == "EXPENSE" }.sumOf { it.amountInr }
                val net = income - expense

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LuxuryKpiCard("Client Receipts", LuxuryFormatters.formatInr(income), Icons.Default.ArrowDownward, VerifiedEmerald, Modifier.weight(1f))
                            LuxuryKpiCard("Expenses", LuxuryFormatters.formatInr(expense), Icons.Default.ArrowUpward, CrimsonAlert, Modifier.weight(1f))
                        }
                    }
                    item {
                        LuxuryKpiCard("Net Business Profit", LuxuryFormatters.formatInr(net), Icons.Default.AccountBalance, ChampagneGold, Modifier.fillMaxWidth())
                    }
                    item {
                        Button(
                            onClick = { showFinanceDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                        ) {
                            Icon(Icons.Default.AddCard, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.addFinanceEntry, fontWeight = FontWeight.Bold)
                        }
                    }
                    items(finance, key = { it.id }) { entry ->
                        val isIncome = entry.entryType == "CLIENT_PAYMENT"
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${entry.category} • ${entry.projectName}", style = MaterialTheme.typography.titleMedium)
                                    Text(entry.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(LuxuryFormatters.formatDateTime(entry.recordedAtMillis), style = MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    text = "${if (isIncome) "+" else "-"}${LuxuryFormatters.formatInr(entry.amountInr)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isIncome) VerifiedEmerald else CrimsonAlert,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            3 -> {
                val reportText = remember(finance, attendance, projects) { buildReportText() }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Button(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Naim Interior Designer Pro — Audit Report")
                                    putExtra(Intent.EXTRA_TEXT, reportText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Audit Report"))
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.exportReport, fontWeight = FontWeight.Bold)
                        }
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = reportText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQuoteDialog) {
        AddQuotationDialog(
            nextNum = "QT-2026-${109 + quotations.size}",
            onDismiss = { showQuoteDialog = false },
            onSave = {
                onSaveQuotation(it)
                showQuoteDialog = false
            }
        )
    }

    if (showInventoryDialog) {
        AddInventoryDialog(
            nextCode = "MAT-0${inventory.size + 1}",
            onDismiss = { showInventoryDialog = false },
            onSave = {
                onSaveInventory(it)
                showInventoryDialog = false
            }
        )
    }

    if (showFinanceDialog) {
        AddFinanceDialog(
            projects = projects,
            onDismiss = { showFinanceDialog = false },
            onSave = {
                onAddFinance(it)
                showFinanceDialog = false
            }
        )
    }
}

@Composable
private fun AddProjectDialog(
    initial: ProjectSiteEntity?,
    nextCode: String,
    onDismiss: () -> Unit,
    onSave: (ProjectSiteEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var client by remember { mutableStateOf(initial?.clientName ?: "") }
    var phone by remember { mutableStateOf(initial?.clientPhone ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Interior Design") }
    var budget by remember { mutableStateOf((initial?.budgetInr ?: 1500000.0).roundToInt().toString()) }
    var progress by remember { mutableFloatStateOf((initial?.progressPercent ?: 10).toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Project Site" else "Update Project Site", color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Project Name") }, singleLine = true)
                OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Client Name") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Client Phone") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Site Address") }, singleLine = true)
                OutlinedTextField(value = budget, onValueChange = { budget = it }, label = { Text("Budget (INR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Text("Progress: ${progress.roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = ChampagneGold)
                Slider(
                    value = progress,
                    onValueChange = { progress = it },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = ChampagneGold, activeTrackColor = ChampagneGold)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Interior Design", "Bespoke Carpentry", "Modular Kitchen").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val hero = when (category) {
                        "Bespoke Carpentry" -> "carpentry"
                        "Modular Kitchen" -> "kitchen"
                        else -> "living"
                    }
                    val pct = progress.roundToInt()
                    val statusText = if (pct >= 100) "Completed" else "Active"
                    onSave(
                        (initial ?: ProjectSiteEntity(
                            siteCode = nextCode,
                            name = name.trim(),
                            clientName = client.trim(),
                            clientPhone = phone.trim(),
                            address = address.trim(),
                            category = category,
                            latitude = 28.5603,
                            longitude = 77.1617,
                            geofenceRadiusMeters = 250.0,
                            budgetInr = budget.toDoubleOrNull() ?: 1000000.0,
                            progressPercent = pct,
                            status = statusText,
                            heroImageKey = hero,
                            notes = "Managed by Naim Interior Designer Pro",
                            createdAtMillis = System.currentTimeMillis()
                        )).copy(
                            name = name.trim(),
                            clientName = client.trim(),
                            clientPhone = phone.trim(),
                            address = address.trim(),
                            category = category,
                            budgetInr = budget.toDoubleOrNull() ?: 1000000.0,
                            progressPercent = pct,
                            status = statusText,
                            heroImageKey = hero
                        )
                    )
                },
                enabled = name.isNotBlank() && client.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
            ) { Text(if (initial == null) "Create Site" else "Save Changes") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddCarpentryTaskDialog(
    initial: CarpentryTaskEntity?,
    projects: List<ProjectSiteEntity>,
    workers: List<WorkerEntity>,
    onDismiss: () -> Unit,
    onSave: (CarpentryTaskEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var unitType by remember { mutableStateOf(initial?.unitType ?: "Wardrobe") }
    var materialSpec by remember { mutableStateOf(initial?.materialSpec ?: "19mm BWR Marine Ply + Veneer") }
    var dimensions by remember { mutableStateOf(initial?.dimensions ?: "10 ft x 8 ft") }
    var progress by remember { mutableFloatStateOf((initial?.completionPercent ?: 0).toFloat()) }
    var selectedProject by remember { mutableStateOf(projects.firstOrNull { it.id == initial?.projectId } ?: projects.firstOrNull()) }
    var selectedWorker by remember { mutableStateOf(workers.firstOrNull { it.id == initial?.assignedWorkerId } ?: workers.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Assign Carpentry Work" else "Update Carpentry Work", color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Work Title") }, singleLine = true)
                OutlinedTextField(value = unitType, onValueChange = { unitType = it }, label = { Text("Unit Type (Wardrobe / Kitchen)") }, singleLine = true)
                OutlinedTextField(value = materialSpec, onValueChange = { materialSpec = it }, label = { Text("Material Spec") }, singleLine = true)
                OutlinedTextField(value = dimensions, onValueChange = { dimensions = it }, label = { Text("Dimensions") }, singleLine = true)
                Text("Completion: ${progress.roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = ChampagneGold)
                Slider(
                    value = progress,
                    onValueChange = { progress = it },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = ChampagneGold, activeTrackColor = ChampagneGold)
                )
                if (workers.isNotEmpty()) {
                    Text("Assign Carpenter: ${selectedWorker?.fullName ?: "None"}", style = MaterialTheme.typography.labelMedium, color = ChampagneGold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        workers.take(3).forEach { w ->
                            FilterChip(selected = selectedWorker?.id == w.id, onClick = { selectedWorker = w }, label = { Text(w.fullName.substringBefore(" ")) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val prj = selectedProject
                    val pct = progress.roundToInt()
                    val status = when {
                        pct >= 100 -> "Completed"
                        pct >= 80 -> "Quality Check"
                        pct > 0 -> "In Progress"
                        else -> "Pending"
                    }
                    onSave(
                        (initial ?: CarpentryTaskEntity(
                            projectId = prj?.id ?: 1L,
                            projectName = prj?.name ?: "General Site",
                            title = title.trim(),
                            unitType = unitType.trim(),
                            assignedWorkerId = selectedWorker?.id,
                            assignedWorkerName = selectedWorker?.fullName ?: "Unassigned",
                            materialSpec = materialSpec.trim(),
                            dimensions = dimensions.trim(),
                            status = status,
                            completionPercent = pct,
                            woodSheetsUsed = 0,
                            dueDateLabel = "30 Dec 2026",
                            updatedAtMillis = System.currentTimeMillis()
                        )).copy(
                            projectId = prj?.id ?: 1L,
                            projectName = prj?.name ?: "General Site",
                            title = title.trim(),
                            unitType = unitType.trim(),
                            assignedWorkerId = selectedWorker?.id,
                            assignedWorkerName = selectedWorker?.fullName ?: "Unassigned",
                            materialSpec = materialSpec.trim(),
                            dimensions = dimensions.trim(),
                            status = status,
                            completionPercent = pct,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
            ) { Text(if (initial == null) "Assign Work" else "Save Work") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddQuotationDialog(nextNum: String, onDismiss: () -> Unit, onSave: (CustomerQuotationEntity) -> Unit) {
    var customer by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var material by remember { mutableStateOf("450000") }
    var labour by remember { mutableStateOf("180000") }
    var designFee by remember { mutableStateOf("95000") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Quotation ($nextNum)", color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = customer, onValueChange = { customer = it }, label = { Text("Customer Name") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Project Title") }, singleLine = true)
                OutlinedTextField(value = material, onValueChange = { material = it }, label = { Text("Material Cost (INR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = labour, onValueChange = { labour = it }, label = { Text("Carpentry & Labour (INR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = designFee, onValueChange = { designFee = it }, label = { Text("Interior Design Fee (INR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val m = material.toDoubleOrNull() ?: 0.0
                    val l = labour.toDoubleOrNull() ?: 0.0
                    val d = designFee.toDoubleOrNull() ?: 0.0
                    onSave(
                        CustomerQuotationEntity(
                            quoteNumber = nextNum,
                            customerName = customer.trim(),
                            customerPhone = phone.trim(),
                            projectTitle = title.trim(),
                            siteAddress = "Delhi NCR",
                            designScope = "Complete Interior Layout & Lighting",
                            carpentryScope = "Bespoke Modular Wardrobes & Kitchen",
                            materialCostInr = m,
                            labourCostInr = l,
                            designFeeInr = d,
                            discountInr = 0.0,
                            totalAmountInr = m + l + d,
                            status = "Sent",
                            createdAtMillis = System.currentTimeMillis()
                        )
                    )
                },
                enabled = customer.isNotBlank() && title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
            ) { Text("Save Quote") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddInventoryDialog(nextCode: String, onDismiss: () -> Unit, onSave: (MaterialInventoryEntity) -> Unit) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Plywood & Timber") }
    var unit by remember { mutableStateOf("Sheets") }
    var qty by remember { mutableStateOf("20") }
    var cost by remember { mutableStateOf("2800") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Material ($nextCode)", color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Material Name") }, singleLine = true)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit (Sheets / Pairs / Liters)") }, singleLine = true)
                OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Opening Stock") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Unit Cost (INR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        MaterialInventoryEntity(
                            itemCode = nextCode,
                            name = name.trim(),
                            category = category.trim(),
                            unit = unit.trim(),
                            quantityInStock = qty.toDoubleOrNull() ?: 0.0,
                            minReorderLevel = 10.0,
                            unitCostInr = cost.toDoubleOrNull() ?: 0.0,
                            supplierName = "Naim Approved Supplier",
                            lastUpdatedMillis = System.currentTimeMillis()
                        )
                    )
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
            ) { Text("Add Material") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddFinanceDialog(projects: List<ProjectSiteEntity>, onDismiss: () -> Unit, onSave: (BusinessFinanceEntity) -> Unit) {
    var entryType by remember { mutableStateOf("EXPENSE") }
    var category by remember { mutableStateOf("Material Purchase") }
    var description by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var selectedProject by remember { mutableStateOf(projects.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Financial Entry", color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = entryType == "EXPENSE", onClick = { entryType = "EXPENSE"; category = "Material Purchase" }, label = { Text("Expense") })
                    FilterChip(selected = entryType == "CLIENT_PAYMENT", onClick = { entryType = "CLIENT_PAYMENT"; category = "Client Receipt" }, label = { Text("Client Receipt") })
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount (INR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        BusinessFinanceEntity(
                            projectId = selectedProject?.id,
                            projectName = selectedProject?.name ?: "General Studio",
                            entryType = entryType,
                            category = category.trim(),
                            description = description.trim(),
                            amountInr = amount.toDoubleOrNull() ?: 0.0,
                            recordedAtMillis = System.currentTimeMillis()
                        )
                    )
                },
                enabled = description.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
            ) { Text("Save Entry") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
