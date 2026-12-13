package com.example.ui.worker

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.example.biometric.FaceDialogMode
import com.example.biometric.FaceVerificationDialog
import com.example.data.local.AttendanceRecordEntity
import com.example.data.local.CarpentryTaskEntity
import com.example.data.local.WorkerEntity
import com.example.data.local.WorkerPaymentEntity
import com.example.localization.AppLanguage
import com.example.ui.NaimAppViewModel
import com.example.ui.components.LuxuryFormatters
import com.example.ui.components.LuxuryKpiCard
import com.example.ui.components.LuxuryTopAppBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun WorkerDashboardScreen(
    workerId: Long,
    viewModel: NaimAppViewModel,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    val worker by viewModel.observeWorker(workerId).collectAsStateWithLifecycle(initialValue = null)
    val myAttendance by viewModel.observeWorkerAttendance(workerId).collectAsStateWithLifecycle(initialValue = emptyList())
    val myPayments by viewModel.observeWorkerPayments(workerId).collectAsStateWithLifecycle(initialValue = emptyList())
    val myTasks by viewModel.observeWorkerTasks(workerId).collectAsStateWithLifecycle(initialValue = emptyList())
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showConsentDialog by remember { mutableStateOf(false) }
    var activeFaceDialogMode by remember { mutableStateOf<FaceDialogMode?>(null) }
    var pendingLocationAction by remember { mutableStateOf<FaceDialogMode?>(null) }

    if (selectedTab != 0) {
        BackHandler { selectedTab = 0 }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.updateWorkerPhoto(workerId, uri.toString())
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            activeFaceDialogMode = pendingLocationAction
        }
        pendingLocationAction = null
    }

    fun launchFaceAndGpsAttendance(mode: FaceDialogMode) {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            activeFaceDialogMode = mode
        } else {
            pendingLocationAction = mode
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    val todayKey = viewModel.todayDateKey()
    val todayRecord = myAttendance.firstOrNull { it.dateKey == todayKey }

    Scaffold(
        topBar = {
            LuxuryTopAppBar(
                title = worker?.fullName ?: "Worker Portal",
                subtitle = "${worker?.workerCode ?: ""} • ${worker?.tradeRole ?: ""}",
                language = language,
                onToggleLanguage = onToggleLanguage,
                onToggleTheme = onToggleTheme,
                onSignOut = onSignOut
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Fingerprint, contentDescription = null) },
                    label = { Text(strings.tabToday) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                    label = { Text(strings.tabHistory) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                    label = { Text(strings.tabEarnings) }
                )
            }
        }
    ) { innerPadding ->
        val currentWorker = worker
        if (currentWorker == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ChampagneGold)
            }
        } else if (!currentWorker.isFullyVerified()) {
            LaunchedEffect(currentWorker.verificationStatus, currentWorker.isActive) {
                viewModel.openWorkerVerificationGate(currentWorker.id)
            }
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ChampagneGold)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (!statusBanner.isNullOrBlank()) {
                    Surface(
                        color = SoftGoldTint,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ChampagneGold)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(statusBanner!!, style = MaterialTheme.typography.bodyMedium, color = BrightGold, modifier = Modifier.weight(1f))
                            IconButton(onClick = viewModel::clearStatusBanner, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss banner", tint = BrightGold, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                when (selectedTab) {
                    0 -> WorkerAttendanceTab(
                        worker = currentWorker,
                        todayRecord = todayRecord,
                        myTasks = myTasks,
                        isBusy = isBusy,
                        onPickPhoto = {
                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onRequestFaceRegistration = { showConsentDialog = true },
                        onCheckIn = { launchFaceAndGpsAttendance(FaceDialogMode.VERIFY_CHECK_IN) },
                        onStartLunch = { viewModel.startWorkerLunch(currentWorker.id) },
                        onEndLunch = { viewModel.endWorkerLunch(currentWorker.id) },
                        onCheckOut = { launchFaceAndGpsAttendance(FaceDialogMode.VERIFY_CHECK_OUT) }
                    )
                    1 -> WorkerHistoryTab(records = myAttendance)
                    2 -> WorkerEarningsAndTasksTab(
                        worker = currentWorker,
                        attendance = myAttendance,
                        payments = myPayments,
                        tasks = myTasks,
                        onUpdateTask = { task, pct, status ->
                            viewModel.updateWorkerTaskProgress(task, pct, status)
                        }
                    )
                }
            }
        }
    }

    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            title = { Text(strings.biometricConsentTitle, color = ChampagneGold) },
            text = { Text(strings.biometricConsentBody, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = {
                        showConsentDialog = false
                        activeFaceDialogMode = FaceDialogMode.ENROLL
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                    modifier = Modifier.testTag("accept_face_consent_button")
                ) {
                    Text(strings.acceptConsent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) {
                    Text(strings.declineConsent)
                }
            }
        )
    }

    val mode = activeFaceDialogMode
    val w = worker
    if (mode != null && w != null) {
        FaceVerificationDialog(
            mode = mode,
            enrolledSignature = w.faceSignature,
            workerName = w.fullName,
            onDismiss = { activeFaceDialogMode = null },
            onCompleted = { sig, conf, livenessPassed ->
                activeFaceDialogMode = null
                when (mode) {
                    FaceDialogMode.ENROLL -> viewModel.enrollWorkerFace(w.id, sig)
                    FaceDialogMode.FACE_LOCK_LOGIN -> Unit
                    FaceDialogMode.VERIFY_CHECK_IN -> viewModel.performWorkerCheckIn(context, w.id, conf, livenessPassed)
                    FaceDialogMode.VERIFY_CHECK_OUT -> viewModel.performWorkerCheckOut(context, w.id, conf, livenessPassed)
                }
            }
        )
    }
}

@Composable
private fun WorkerAttendanceTab(
    worker: WorkerEntity,
    todayRecord: AttendanceRecordEntity?,
    myTasks: List<CarpentryTaskEntity>,
    isBusy: Boolean,
    onPickPhoto: () -> Unit,
    onRequestFaceRegistration: () -> Unit,
    onCheckIn: () -> Unit,
    onStartLunch: () -> Unit,
    onEndLunch: () -> Unit,
    onCheckOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Worker Identity & Face Verification Status Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.7f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.5.dp, ChampagneGold, CircleShape)
                                .clickable(onClick = onPickPhoto),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!worker.photoUri.isNullOrBlank()) {
                                Image(
                                    painter = rememberAsyncImagePainter(worker.photoUri),
                                    contentDescription = "Worker profile photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(Icons.Default.AddAPhoto, contentDescription = "Add profile photo", tint = ChampagneGold)
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(worker.fullName, style = MaterialTheme.typography.titleLarge)
                            Text("${worker.workerCode} • ${worker.phone}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            StatusPill(
                                label = if (worker.faceRegistered) strings.faceVerifiedBadge else strings.faceNotRegisteredBadge,
                                textColor = if (worker.faceRegistered) VerifiedEmerald else WarningAmber,
                                backgroundColor = if (worker.faceRegistered) VerifiedEmeraldBg else WarningAmberBg
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Assigned Site: ${worker.assignedSiteName}", style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                            Text(worker.assignedWorkDetails, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(
                            onClick = onRequestFaceRegistration,
                            modifier = Modifier.testTag("register_face_button")
                        ) {
                            Icon(Icons.Default.Face, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (worker.faceRegistered) "Re-Enroll Face" else strings.registerFace)
                        }
                    }
                }
            }
        }

        // Disclosed Work-Only Logging Notice
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(strings.disclosedTrackingBanner, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Live Attendance Action Panel
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Today's Shift Status", style = MaterialTheme.typography.titleMedium)
                        StatusPill(
                            label = todayRecord?.status ?: "Not Checked In",
                            textColor = when (todayRecord?.status) {
                                "Checked In" -> VerifiedEmerald
                                "On Lunch" -> WarningAmber
                                "Checked Out" -> ChampagneGold
                                else -> MutedTaupe
                            },
                            backgroundColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }

                    if (todayRecord != null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LuxuryKpiCard(
                                title = "Check-In",
                                value = LuxuryFormatters.formatTime(todayRecord.checkInTimeMillis),
                                icon = Icons.Default.Login,
                                modifier = Modifier.weight(1f)
                            )
                            LuxuryKpiCard(
                                title = "Check-Out",
                                value = LuxuryFormatters.formatTime(todayRecord.checkOutTimeMillis),
                                icon = Icons.Default.Logout,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LuxuryKpiCard(
                                title = strings.gpsAccuracyLabel,
                                value = "±${todayRecord.checkInGpsAccuracyMeters.roundToInt()}m",
                                icon = Icons.Default.MyLocation,
                                modifier = Modifier.weight(1f)
                            )
                            LuxuryKpiCard(
                                title = strings.calculatedWageLabel,
                                value = if (todayRecord.checkOutTimeMillis != null) LuxuryFormatters.formatInr(todayRecord.calculatedWageInr) else "In Shift",
                                icon = Icons.Default.CurrencyRupee,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = "${strings.digitalProofHashLabel}: ${todayRecord.digitalProofHash}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                    }

                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ChampagneGold)
                    }

                    // Primary Check-In / Lunch / Check-Out Buttons
                    Button(
                        onClick = onCheckIn,
                        enabled = todayRecord == null && worker.faceRegistered && !isBusy,
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("worker_check_in_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Default.CameraFront, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.checkIn, fontWeight = FontWeight.Bold)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onStartLunch,
                            enabled = todayRecord != null && todayRecord.lunchStartMillis == null && todayRecord.checkOutTimeMillis == null,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("worker_start_lunch_button")
                        ) {
                            Text(strings.startLunch)
                        }
                        OutlinedButton(
                            onClick = onEndLunch,
                            enabled = todayRecord?.lunchStartMillis != null && todayRecord.lunchEndMillis == null && todayRecord.checkOutTimeMillis == null,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("worker_end_lunch_button")
                        ) {
                            Text(strings.endLunch)
                        }
                    }

                    Button(
                        onClick = onCheckOut,
                        enabled = todayRecord != null && todayRecord.checkOutTimeMillis == null && !isBusy,
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("worker_check_out_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = TravertineBeige, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.checkOut, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (myTasks.isNotEmpty()) {
            item {
                Text(strings.assignedWorkTitle, style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
            }
            items(myTasks) { task ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(task.title, style = MaterialTheme.typography.titleMedium)
                        Text("${task.projectName} • ${task.unitType} • ${task.dimensions}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { task.completionPercent / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = ChampagneGold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${task.completionPercent}% • ${task.status} • Due ${task.dueDateLabel}", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkerHistoryTab(records: List<AttendanceRecordEntity>) {
    if (records.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("No attendance records yet. Complete a Face & GPS Check-In to create your first verified proof.", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(records, key = { it.id }) { rec ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${rec.dateKey} • ${rec.projectName}", style = MaterialTheme.typography.titleMedium)
                        StatusPill(rec.status, ChampagneGold, SoftGoldTint)
                    }
                    Text(
                        "In: ${LuxuryFormatters.formatTime(rec.checkInTimeMillis)} | Lunch: ${rec.lunchMinutes}m | Out: ${LuxuryFormatters.formatTime(rec.checkOutTimeMillis)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "GPS: ${"%.4f, %.4f".format(rec.checkInLat, rec.checkInLng)} (±${rec.checkInGpsAccuracyMeters.roundToInt()}m) • Face ${(rec.faceMatchConfidence * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Net: ${LuxuryFormatters.formatHoursMinutes(rec.totalWorkingMinutes)}", style = MaterialTheme.typography.labelLarge)
                        Text("Wage: ${LuxuryFormatters.formatInr(rec.calculatedWageInr)}", style = MaterialTheme.typography.labelLarge, color = VerifiedEmerald)
                    }
                    Text("Proof: ${rec.digitalProofHash}", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                }
            }
        }
    }
}

@Composable
private fun WorkerEarningsAndTasksTab(
    worker: WorkerEntity,
    attendance: List<AttendanceRecordEntity>,
    payments: List<WorkerPaymentEntity>,
    tasks: List<CarpentryTaskEntity>,
    onUpdateTask: (CarpentryTaskEntity, Int, String) -> Unit
) {
    val totalEarned = attendance.sumOf { it.calculatedWageInr }
    val totalPaid = payments.sumOf { it.amountInr }
    val balance = (totalEarned - totalPaid).coerceAtLeast(0.0)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LuxuryKpiCard("Total Earned", LuxuryFormatters.formatInr(totalEarned), Icons.Default.TrendingUp, VerifiedEmerald, Modifier.weight(1f))
                LuxuryKpiCard("Paid Out", LuxuryFormatters.formatInr(totalPaid), Icons.Default.Payments, ChampagneGold, Modifier.weight(1f))
            }
        }
        item {
            LuxuryKpiCard(
                title = "Pending Balance (Daily Rate: ${LuxuryFormatters.formatInr(worker.dailyWageInr)})",
                value = LuxuryFormatters.formatInr(balance),
                icon = Icons.Default.AccountBalanceWallet,
                accentColor = BrightGold,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Text("Assigned Carpentry & Interior Tasks", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
        }
        items(tasks, key = { it.id }) { task ->
            var sliderVal by remember(task.id, task.completionPercent) { mutableFloatStateOf(task.completionPercent.toFloat()) }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(task.title, style = MaterialTheme.typography.titleMedium)
                    Text("${task.projectName} • ${task.materialSpec}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = sliderVal,
                        onValueChange = { sliderVal = it },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(thumbColor = ChampagneGold, activeTrackColor = ChampagneGold)
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${sliderVal.roundToInt()}% Complete", style = MaterialTheme.typography.labelLarge)
                        Button(
                            onClick = {
                                val pct = sliderVal.roundToInt()
                                val status = if (pct >= 100) "Completed" else if (pct > 0) "In Progress" else "Pending"
                                onUpdateTask(task, pct, status)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                        ) {
                            Text("Update Work")
                        }
                    }
                }
            }
        }
        item {
            Text("Salary & Advance Payouts", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
        }
        if (payments.isEmpty()) {
            item {
                Text("No payouts recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(payments, key = { it.id }) { pay ->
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
                        Column {
                            Text("${pay.paymentType} (${pay.paymentMethod})", style = MaterialTheme.typography.titleMedium)
                            Text(LuxuryFormatters.formatDateTime(pay.paidAtMillis), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(LuxuryFormatters.formatInr(pay.amountInr), style = MaterialTheme.typography.titleMedium, color = VerifiedEmerald, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
