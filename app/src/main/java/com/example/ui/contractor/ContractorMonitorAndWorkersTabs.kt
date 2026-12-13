package com.example.ui.contractor

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.ui.components.LuxuryFormatters
import com.example.ui.components.LuxuryKpiCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun ContractorMonitorTab(
    todayDateKey: String,
    workers: List<WorkerEntity>,
    projects: List<ProjectSiteEntity>,
    attendance: List<AttendanceRecordEntity>,
    finance: List<BusinessFinanceEntity>,
    proofLogs: List<ActivityProofLogEntity>,
    onOpenSecurity: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showTodayOnly by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredAttendance = remember(attendance, showTodayOnly, searchQuery, todayDateKey) {
        attendance.filter { rec ->
            val dateMatch = !showTodayOnly || rec.dateKey == todayDateKey
            val q = searchQuery.trim()
            val queryMatch = q.isEmpty() ||
                rec.workerName.contains(q, ignoreCase = true) ||
                rec.workerCode.contains(q, ignoreCase = true) ||
                rec.projectName.contains(q, ignoreCase = true)
            dateMatch && queryMatch
        }
    }

    val activeCrew = workers.count { it.isActive }
    val onSiteLive = attendance.count { it.dateKey == todayDateKey && it.checkOutTimeMillis == null }
    val totalRevenue = finance.filter { it.entryType == "CLIENT_PAYMENT" }.sumOf { it.amountInr }
    val totalExpense = finance.filter { it.entryType == "EXPENSE" }.sumOf { it.amountInr }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.liveMonitoringTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = ChampagneGold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onOpenSecurity) {
                    Icon(Icons.Default.Security, contentDescription = "Security Settings", tint = ChampagneGold)
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LuxuryKpiCard(strings.activeWorkersLabel, activeCrew.toString(), Icons.Default.Groups, ChampagneGold, Modifier.weight(1f))
                LuxuryKpiCard(strings.onSiteNowLabel, onSiteLive.toString(), Icons.Default.MyLocation, VerifiedEmerald, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LuxuryKpiCard(strings.activeProjectsLabel, projects.size.toString(), Icons.Default.Architecture, TravertineBeige, Modifier.weight(1f))
                LuxuryKpiCard(strings.netProfitLabel, LuxuryFormatters.formatInr(totalRevenue - totalExpense), Icons.Default.TrendingUp, BrightGold, Modifier.weight(1f))
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.disclosedTrackingBanner, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = showTodayOnly,
                    onClick = { showTodayOnly = true },
                    label = { Text(strings.todayOnly) }
                )
                FilterChip(
                    selected = !showTodayOnly,
                    onClick = { showTodayOnly = false },
                    label = { Text(strings.allDates) }
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search worker / site") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (filteredAttendance.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No verified attendance proofs for this filter yet.", style = MaterialTheme.typography.titleMedium)
                        Text("Workers check in via Front Camera Face + GPS Verification.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(filteredAttendance, key = { it.id }) { rec ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${rec.workerName} (${rec.workerCode})", style = MaterialTheme.typography.titleMedium)
                                Text("${rec.dateKey} • ${rec.projectName}", style = MaterialTheme.typography.bodyMedium, color = ChampagneGold)
                            }
                            StatusPill(
                                label = rec.status,
                                textColor = if (rec.status == "Checked In") VerifiedEmerald else ChampagneGold,
                                backgroundColor = if (rec.status == "Checked In") VerifiedEmeraldBg else SoftGoldTint
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("In: ${LuxuryFormatters.formatTime(rec.checkInTimeMillis)}", style = MaterialTheme.typography.bodyMedium)
                            Text("Lunch: ${LuxuryFormatters.formatTime(rec.lunchStartMillis)} - ${LuxuryFormatters.formatTime(rec.lunchEndMillis)}", style = MaterialTheme.typography.bodyMedium)
                            Text("Out: ${LuxuryFormatters.formatTime(rec.checkOutTimeMillis)}", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            "GPS: ${"%.5f, %.5f".format(rec.checkInLat, rec.checkInLng)} • Accuracy: ±${rec.checkInGpsAccuracyMeters.roundToInt()}m • ${rec.notes}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(
                                label = "Face ${(rec.faceMatchConfidence * 100).roundToInt()}% • ${if (rec.livenessVerified) "Live" else "Check"}",
                                textColor = VerifiedEmerald,
                                backgroundColor = VerifiedEmeraldBg
                            )
                            Text("Hours: ${LuxuryFormatters.formatHoursMinutes(rec.totalWorkingMinutes)}", style = MaterialTheme.typography.labelLarge)
                            Text("Wage: ${LuxuryFormatters.formatInr(rec.calculatedWageInr)}", style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                        }
                        Text("Digital Proof SHA-256: ${rec.digitalProofHash}", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                    }
                }
            }
        }

        if (proofLogs.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("Disclosed Work Activity Stream", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
            }
            items(proofLogs.take(15), key = { it.id }) { log ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${log.actorName} • ${log.eventType}", style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                            Text(LuxuryFormatters.formatDateTime(log.timestampMillis), style = MaterialTheme.typography.labelSmall)
                        }
                        Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                        Text("GPS: ${log.gpsCoords} • Proof: ${log.proofHash}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun ContractorWorkersTab(
    workers: List<WorkerEntity>,
    projects: List<ProjectSiteEntity>,
    attendance: List<AttendanceRecordEntity>,
    payments: List<WorkerPaymentEntity>,
    onSaveWorker: (WorkerEntity) -> Unit,
    onToggleActive: (WorkerEntity) -> Unit,
    onVerifyWorker: (WorkerEntity, Boolean, String) -> Unit,
    onResetFaceLock: (WorkerEntity) -> Unit,
    onRecordPayment: (WorkerEntity, Double, String, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var editingWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var showAddWorkerDialog by remember { mutableStateOf(false) }
    var payTargetWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var filterMode by remember { mutableStateOf("ALL") }

    val filteredWorkers = remember(workers, filterMode) {
        when (filterMode) {
            "PENDING" -> workers.filter { !it.isFullyVerified() && it.verificationStatus != "REJECTED" }
            "VERIFIED" -> workers.filter { it.isFullyVerified() }
            "REJECTED" -> workers.filter { it.verificationStatus == "REJECTED" || !it.isActive }
            else -> workers
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "ALL" to "All (${workers.size})",
                        "PENDING" to "Pending (${workers.count { !it.isFullyVerified() && it.verificationStatus != "REJECTED" }})",
                        "VERIFIED" to "Verified (${workers.count { it.isFullyVerified() }})",
                        "REJECTED" to "Rejected"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = filterMode == key,
                            onClick = { filterMode = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("admin_worker_filter_${key.lowercase()}")
                        )
                    }
                }
            }

            items(filteredWorkers, key = { it.id }) { worker ->
                val earned = attendance.filter { it.workerId == worker.id }.sumOf { it.calculatedWageInr }
                val paid = payments.filter { it.workerId == worker.id }.sumOf { it.amountInr }
                val due = (earned - paid).coerceAtLeast(0.0)

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        when {
                            !worker.isActive || worker.verificationStatus == "REJECTED" -> CrimsonAlert.copy(alpha = 0.6f)
                            worker.isFullyVerified() -> VerifiedEmerald.copy(alpha = 0.7f)
                            else -> ChampagneGold.copy(alpha = 0.6f)
                        }
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${worker.fullName} (${worker.workerCode})", style = MaterialTheme.typography.titleMedium)
                                Text("${worker.tradeRole} • ${worker.phone}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(worker.googleEmail, style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                            }
                            StatusPill(
                                label = if (!worker.isActive) "Deactivated" else worker.verificationStatus,
                                textColor = when {
                                    !worker.isActive || worker.verificationStatus == "REJECTED" -> CrimsonAlert
                                    worker.isFullyVerified() -> VerifiedEmerald
                                    else -> WarningAmber
                                },
                                backgroundColor = when {
                                    !worker.isActive || worker.verificationStatus == "REJECTED" -> CrimsonAlertBg
                                    worker.isFullyVerified() -> VerifiedEmeraldBg
                                    else -> WarningAmberBg
                                }
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                label = if (worker.smsVerified) "SMS OTP Verified" else "SMS OTP Pending",
                                textColor = if (worker.smsVerified) VerifiedEmerald else WarningAmber,
                                backgroundColor = if (worker.smsVerified) VerifiedEmeraldBg else WarningAmberBg
                            )
                            StatusPill(
                                label = if (worker.faceRegistered && worker.faceLockEnabled) "Face Lock Active" else "Face Lock Pending",
                                textColor = if (worker.faceRegistered && worker.faceLockEnabled) VerifiedEmerald else WarningAmber,
                                backgroundColor = if (worker.faceRegistered && worker.faceLockEnabled) VerifiedEmeraldBg else WarningAmberBg
                            )
                        }

                        if (worker.verificationNote.isNotBlank()) {
                            Text(
                                text = worker.verificationNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text("Site: ${worker.assignedSiteName} — ${worker.assignedWorkDetails}", style = MaterialTheme.typography.bodyMedium)

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Daily: ${LuxuryFormatters.formatInr(worker.dailyWageInr)}", style = MaterialTheme.typography.labelLarge)
                            Text("Earned: ${LuxuryFormatters.formatInr(earned)}", style = MaterialTheme.typography.labelLarge, color = VerifiedEmerald)
                            Text("Due: ${LuxuryFormatters.formatInr(due)}", style = MaterialTheme.typography.labelLarge, color = BrightGold)
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!worker.adminVerified || worker.verificationStatus == "REJECTED") {
                                Button(
                                    onClick = { onVerifyWorker(worker, true, "") },
                                    modifier = Modifier.weight(1f).testTag("admin_approve_worker_${worker.id}"),
                                    colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald, contentColor = ObsidianBlack)
                                ) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.approveLabour, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (worker.adminVerified || worker.verificationStatus != "REJECTED") {
                                OutlinedButton(
                                    onClick = { onVerifyWorker(worker, false, "Rejected by Contractor") },
                                    border = BorderStroke(1.dp, CrimsonAlert),
                                    modifier = Modifier.weight(1f).testTag("admin_reject_worker_${worker.id}")
                                ) {
                                    Text(strings.rejectLabour, color = CrimsonAlert)
                                }
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { editingWorker = worker },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit")
                            }
                            Button(
                                onClick = { payTargetWorker = worker },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                            ) {
                                Text(strings.payWorker, fontWeight = FontWeight.Bold)
                            }
                            if (worker.faceRegistered) {
                                OutlinedButton(
                                    onClick = { onResetFaceLock(worker) },
                                    modifier = Modifier.testTag("admin_reset_face_${worker.id}")
                                ) {
                                    Text("Reset Face")
                                }
                            }
                            OutlinedButton(
                                onClick = { onToggleActive(worker) },
                                border = BorderStroke(1.dp, if (worker.isActive) CrimsonAlert else VerifiedEmerald)
                            ) {
                                Text(if (worker.isActive) "Disable" else "Enable", color = if (worker.isActive) CrimsonAlert else VerifiedEmerald)
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddWorkerDialog = true },
            containerColor = ChampagneGold,
            contentColor = ObsidianBlack,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_worker_fab")
        ) {
            Icon(Icons.Default.PersonAdd, contentDescription = strings.addWorker)
        }
    }

    if (showAddWorkerDialog || editingWorker != null) {
        WorkerFormDialog(
            initial = editingWorker,
            nextCode = "NID-W00${workers.size + 1}",
            projects = projects,
            onDismiss = {
                showAddWorkerDialog = false
                editingWorker = null
            },
            onSave = { w ->
                onSaveWorker(w)
                showAddWorkerDialog = false
                editingWorker = null
            }
        )
    }

    val payTarget = payTargetWorker
    if (payTarget != null) {
        WorkerPaymentDialog(
            worker = payTarget,
            onDismiss = { payTargetWorker = null },
            onConfirm = { amt, type, method, note ->
                onRecordPayment(payTarget, amt, type, method, note)
                payTargetWorker = null
            }
        )
    }
}

@Composable
private fun WorkerFormDialog(
    initial: WorkerEntity?,
    nextCode: String,
    projects: List<ProjectSiteEntity>,
    onDismiss: () -> Unit,
    onSave: (WorkerEntity) -> Unit
) {
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var workerCode by remember { mutableStateOf(initial?.workerCode ?: nextCode) }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.googleEmail ?: "") }
    var trade by remember { mutableStateOf(initial?.tradeRole ?: "Master Carpenter") }
    var dailyWage by remember { mutableStateOf((initial?.dailyWageInr ?: 1200.0).roundToInt().toString()) }
    var selectedSite by remember { mutableStateOf(projects.firstOrNull { it.id == initial?.assignedSiteId } ?: projects.firstOrNull()) }
    var workDetails by remember { mutableStateOf(initial?.assignedWorkDetails ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Worker Account" else "Edit Worker Account", color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, singleLine = true)
                OutlinedTextField(value = workerCode, onValueChange = { workerCode = it }, label = { Text("Worker ID (e.g. NID-W003)") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Google / Worker Email") }, singleLine = true)
                OutlinedTextField(value = trade, onValueChange = { trade = it }, label = { Text("Trade Role (Carpenter / Finisher)") }, singleLine = true)
                OutlinedTextField(value = dailyWage, onValueChange = { dailyWage = it }, label = { Text("Daily Wage (INR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                if (projects.isNotEmpty()) {
                    Text("Assigned Site: ${selectedSite?.name ?: "None"}", style = MaterialTheme.typography.labelMedium, color = ChampagneGold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        projects.take(3).forEach { p ->
                            FilterChip(
                                selected = selectedSite?.id == p.id,
                                onClick = { selectedSite = p },
                                label = { Text(p.siteCode) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = workDetails, onValueChange = { workDetails = it }, label = { Text("Assigned Work Details") })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val wageVal = dailyWage.toDoubleOrNull() ?: 1000.0
                    onSave(
                        (initial ?: WorkerEntity(
                            workerCode = workerCode,
                            fullName = fullName,
                            phone = phone,
                            googleEmail = email.ifBlank { "${workerCode.lowercase()}@naimstudio.in" },
                            tradeRole = trade,
                            dailyWageInr = wageVal,
                            hourlyRateInr = wageVal / 8.0,
                            assignedSiteId = selectedSite?.id,
                            assignedSiteName = selectedSite?.name ?: "General Site",
                            assignedWorkDetails = workDetails,
                            photoUri = null,
                            faceRegistered = false,
                            faceSignature = null,
                            faceConsentGranted = false,
                            faceConsentTimestampMillis = null,
                            isActive = true,
                            createdAtMillis = System.currentTimeMillis()
                        )).copy(
                            workerCode = workerCode.trim(),
                            fullName = fullName.trim(),
                            phone = phone.trim(),
                            googleEmail = email.trim().ifBlank { "${workerCode.lowercase()}@naimstudio.in" },
                            tradeRole = trade.trim(),
                            dailyWageInr = wageVal,
                            hourlyRateInr = wageVal / 8.0,
                            assignedSiteId = selectedSite?.id,
                            assignedSiteName = selectedSite?.name ?: "General Site",
                            assignedWorkDetails = workDetails.trim()
                        )
                    )
                },
                enabled = fullName.isNotBlank() && phone.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun WorkerPaymentDialog(
    worker: WorkerEntity,
    onDismiss: () -> Unit,
    onConfirm: (Double, String, String, String) -> Unit
) {
    var amount by remember { mutableStateOf(worker.dailyWageInr.roundToInt().toString()) }
    var type by remember { mutableStateOf("Weekly Settlement") }
    var method by remember { mutableStateOf("UPI") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pay ${worker.fullName}", color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount (INR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Daily Wage", "Weekly Settlement", "Advance").forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("UPI", "Cash", "Bank").forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Reference / Note") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amount.toDoubleOrNull() ?: 0.0, type, method, note) },
                enabled = (amount.toDoubleOrNull() ?: 0.0) > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
            ) {
                Text("Record Payout")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
