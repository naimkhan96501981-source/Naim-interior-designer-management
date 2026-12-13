package com.example.ui.contractor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.AppLanguage
import com.example.ui.NaimAppViewModel
import com.example.ui.components.LuxuryTopAppBar
import com.example.ui.theme.*

@Composable
fun ContractorDashboardScreen(
    username: String,
    viewModel: NaimAppViewModel,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val contractorConfig by viewModel.contractorConfig.collectAsStateWithLifecycle()
    val workers by viewModel.workers.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val tasks by viewModel.carpentryTasks.collectAsStateWithLifecycle()
    val attendance by viewModel.attendanceRecords.collectAsStateWithLifecycle()
    val payments by viewModel.workerPayments.collectAsStateWithLifecycle()
    val quotations by viewModel.quotations.collectAsStateWithLifecycle()
    val inventory by viewModel.inventory.collectAsStateWithLifecycle()
    val finance by viewModel.financeEntries.collectAsStateWithLifecycle()
    val proofLogs by viewModel.proofLogs.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSecurityDialog by remember { mutableStateOf(false) }

    if (selectedTab != 0) {
        BackHandler { selectedTab = 0 }
    }

    val navItems = listOf(
        Triple(strings.tabMonitor, Icons.Default.VerifiedUser, "nav_monitor"),
        Triple(strings.tabWorkers, Icons.Default.Groups, "nav_workers"),
        Triple(strings.tabProjects, Icons.Default.Architecture, "nav_projects"),
        Triple(strings.tabBusiness, Icons.Default.BusinessCenter, "nav_business")
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        Scaffold(
            topBar = {
                LuxuryTopAppBar(
                    title = "Naim Contractor Admin",
                    subtitle = "@$username • Control Center",
                    language = language,
                    onToggleLanguage = onToggleLanguage,
                    onToggleTheme = onToggleTheme,
                    onSignOut = onSignOut
                )
            },
            bottomBar = {
                if (!isWide) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEachIndexed { idx, (label, icon, tag) ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWide) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEachIndexed { idx, (label, icon, tag) ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = { showSecurityDialog = true }) {
                            Icon(Icons.Default.Security, contentDescription = "Admin Security", tint = ChampagneGold)
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (!statusBanner.isNullOrBlank()) {
                        Surface(
                            color = SoftGoldTint,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ChampagneGold),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(statusBanner!!, style = MaterialTheme.typography.bodyMedium, color = BrightGold, modifier = Modifier.weight(1f))
                                IconButton(onClick = viewModel::clearStatusBanner, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = BrightGold, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    when (selectedTab) {
                        0 -> ContractorMonitorTab(
                            todayDateKey = viewModel.todayDateKey(),
                            workers = workers,
                            projects = projects,
                            attendance = attendance,
                            finance = finance,
                            proofLogs = proofLogs,
                            onOpenSecurity = { showSecurityDialog = true }
                        )
                        1 -> ContractorWorkersTab(
                            workers = workers,
                            projects = projects,
                            attendance = attendance,
                            payments = payments,
                            onSaveWorker = viewModel::saveWorker,
                            onToggleActive = viewModel::toggleWorkerActive,
                            onVerifyWorker = viewModel::verifyWorkerByAdmin,
                            onResetFaceLock = viewModel::resetWorkerFaceByAdmin,
                            onRecordPayment = viewModel::recordWorkerPayment
                        )
                        2 -> ContractorProjectsAndCarpentryTab(
                            projects = projects,
                            tasks = tasks,
                            workers = workers,
                            onSaveProject = viewModel::saveProject,
                            onSaveTask = viewModel::saveCarpentryTask
                        )
                        3 -> ContractorBusinessTab(
                            projects = projects,
                            quotations = quotations,
                            inventory = inventory,
                            finance = finance,
                            attendance = attendance,
                            onSaveQuotation = viewModel::saveQuotation,
                            onSaveInventory = viewModel::saveInventoryItem,
                            onAdjustInventory = viewModel::adjustInventory,
                            onAddFinance = viewModel::addFinanceEntry,
                            buildReportText = viewModel::buildAuditReportText
                        )
                    }
                }
            }
        }
    }

    if (showSecurityDialog) {
        val otpEnabled = contractorConfig?.optionalOtpEnabled ?: false
        AlertDialog(
            onDismissRequest = { showSecurityDialog = false },
            title = { Text("Contractor Security Controls", color = ChampagneGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Optional 2-Step OTP Login", style = MaterialTheme.typography.titleMedium)
                            Text("Require 6-digit verification code after password", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = otpEnabled,
                            onCheckedChange = { viewModel.toggleOptionalOtp(it) }
                        )
                    }
                    HorizontalDivider()
                    Text("Account: ${contractorConfig?.username ?: "naim_admin"}", style = MaterialTheme.typography.bodyMedium)
                    Text("Recovery Email: ${contractorConfig?.recoveryEmail ?: ""}", style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = { showSecurityDialog = false }) { Text("Done") }
            }
        )
    }
}
