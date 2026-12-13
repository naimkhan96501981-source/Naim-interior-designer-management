package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AttendanceActionResult
import com.example.data.repository.ContractorAuthResult
import com.example.data.repository.LabourAuthResult
import com.example.data.repository.NaimBusinessRepository
import com.example.data.security.SecurityUtils
import com.example.localization.AppLanguage
import com.example.location.LocationCaptureHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

sealed interface AppSessionState {
    data object Splash : AppSessionState
    data object PortalHome : AppSessionState
    data class ContractorForcePasswordChange(val config: ContractorConfigEntity) : AppSessionState
    data class ContractorOtpChallenge(val config: ContractorConfigEntity, val expectedOtp: String) : AppSessionState
    data class ContractorDashboard(val username: String) : AppSessionState
    data class WorkerVerificationGate(val workerId: Long) : AppSessionState
    data class WorkerFaceLockChallenge(val worker: WorkerEntity) : AppSessionState
    data class WorkerDashboard(val workerId: Long) : AppSessionState
}

class NaimAppViewModel(
    private val repository: NaimBusinessRepository,
    private val prefs: UserPreferencesRepository
) : ViewModel() {

    private val _session = MutableStateFlow<AppSessionState>(AppSessionState.Splash)
    val session: StateFlow<AppSessionState> = _session.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _otpCooldownSeconds = MutableStateFlow(0)
    val otpCooldownSeconds: StateFlow<Int> = _otpCooldownSeconds.asStateFlow()

    private val _otpSentPhone = MutableStateFlow<String?>(null)
    val otpSentPhone: StateFlow<String?> = _otpSentPhone.asStateFlow()

    private var cooldownJob: Job? = null

    val language: StateFlow<AppLanguage> = prefs.languageFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), AppLanguage.ENGLISH
    )

    val isDarkTheme: StateFlow<Boolean> = prefs.darkThemeFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), true
    )

    val contractorConfig: StateFlow<ContractorConfigEntity?> = repository.observeContractorConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val workers: StateFlow<List<WorkerEntity>> = repository.observeAllWorkers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<ProjectSiteEntity>> = repository.observeAllProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val carpentryTasks: StateFlow<List<CarpentryTaskEntity>> = repository.observeAllTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attendanceRecords: StateFlow<List<AttendanceRecordEntity>> = repository.observeAllAttendance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val workerPayments: StateFlow<List<WorkerPaymentEntity>> = repository.observeAllPayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quotations: StateFlow<List<CustomerQuotationEntity>> = repository.observeAllQuotations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inventory: StateFlow<List<MaterialInventoryEntity>> = repository.observeAllInventory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val financeEntries: StateFlow<List<BusinessFinanceEntity>> = repository.observeAllFinance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val proofLogs: StateFlow<List<ActivityProofLogEntity>> = repository.observeAllProofLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun isSmsGatewayConfigured(): Boolean = repository.isSmsGatewayConfigured()

    fun finishSplash() {
        if (_session.value is AppSessionState.Splash) {
            _session.value = AppSessionState.PortalHome
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun resetOtpSessionState() {
        cooldownJob?.cancel()
        _otpCooldownSeconds.value = 0
        _otpSentPhone.value = null
        _authError.value = null
    }

    private fun startResendCountdown(seconds: Int) {
        cooldownJob?.cancel()
        _otpCooldownSeconds.value = seconds
        cooldownJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _otpCooldownSeconds.value = remaining
            }
        }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (language.value == AppLanguage.ENGLISH) AppLanguage.HINDI else AppLanguage.ENGLISH
            prefs.setLanguage(next)
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            prefs.setDarkTheme(!isDarkTheme.value)
        }
    }

    fun signOut() {
        resetOtpSessionState()
        _statusBanner.value = null
        _session.value = AppSessionState.PortalHome
    }

    // --- Contractor Auth ---

    fun loginContractor(username: String, password: String) {
        viewModelScope.launch {
            _authError.value = null
            when (val res = repository.authenticateContractor(username, password)) {
                is ContractorAuthResult.Error -> _authError.value = res.message
                is ContractorAuthResult.Success -> {
                    when {
                        res.requiresPasswordChange -> {
                            _session.value = AppSessionState.ContractorForcePasswordChange(res.config)
                        }
                        res.requiresOtp && res.generatedOtp != null -> {
                            _session.value = AppSessionState.ContractorOtpChallenge(res.config, res.generatedOtp)
                        }
                        else -> {
                            _session.value = AppSessionState.ContractorDashboard(res.config.username)
                        }
                    }
                }
            }
        }
    }

    fun completeForcePasswordChange(newPassword: String, securityAnswer: String) {
        viewModelScope.launch {
            _authError.value = null
            val res = repository.updateContractorPassword(
                newPassword = newPassword,
                securityAnswer = securityAnswer.takeIf { it.isNotBlank() }
            )
            res.onSuccess {
                val cfg = contractorConfig.value
                _statusBanner.value = "Contractor password updated securely."
                _session.value = AppSessionState.ContractorDashboard(cfg?.username ?: "naim_admin")
            }.onFailure { err ->
                _authError.value = err.message ?: "Unable to update password."
            }
        }
    }

    fun verifyContractorOtp(enteredOtp: String) {
        val current = _session.value as? AppSessionState.ContractorOtpChallenge ?: return
        if (enteredOtp.trim() == current.expectedOtp) {
            _authError.value = null
            _session.value = AppSessionState.ContractorDashboard(current.config.username)
        } else {
            _authError.value = "Invalid 6-digit OTP code. Please try again."
        }
    }

    fun recoverContractorAccount(username: String, securityAnswer: String, newPassword: String, onRecovered: () -> Unit) {
        viewModelScope.launch {
            _authError.value = null
            val res = repository.verifyRecoveryAnswerAndReset(username, securityAnswer, newPassword)
            res.onSuccess {
                _statusBanner.value = "Account recovered and password reset successfully."
                onRecovered()
            }.onFailure { err ->
                _authError.value = err.message ?: "Account recovery failed."
            }
        }
    }

    fun toggleOptionalOtp(enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleOptionalOtp(enabled)
            _statusBanner.value = if (enabled) "2-Step OTP Verification enabled" else "2-Step OTP Verification disabled"
        }
    }

    // --- Labour Registration, Real SMS OTP, Face Lock & Forgot Password ---

    fun sendLabourSmsOtp(phone: String, purpose: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _authError.value = null
            repository.sendLabourSmsOtp(phone, purpose)
                .onSuccess { cooldown ->
                    _otpSentPhone.value = SecurityUtils.normalizeMobileNumber(phone)
                    _statusBanner.value = "Real SMS OTP sent to ${SecurityUtils.formatE164Phone(phone)}."
                    startResendCountdown(cooldown)
                }
                .onFailure { err ->
                    _authError.value = err.message ?: "Failed to send SMS OTP."
                }
            _isBusy.value = false
        }
    }

    fun completeLabourRegistration(
        fullName: String,
        phone: String,
        password: String,
        tradeRole: String,
        otpCode: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _authError.value = null
            repository.completeLabourRegistrationWithOtp(fullName, phone, password, tradeRole, otpCode)
                .onSuccess { worker ->
                    resetOtpSessionState()
                    _statusBanner.value = "Mobile verified via SMS OTP! Enroll your unique Face Lock next."
                    _session.value = AppSessionState.WorkerVerificationGate(worker.id)
                }
                .onFailure { err ->
                    _authError.value = err.message ?: "Registration verification failed."
                }
            _isBusy.value = false
        }
    }

    fun loginLabourWithPassword(phone: String, password: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _authError.value = null
            when (val res = repository.authenticateLabourWithPassword(phone, password)) {
                is LabourAuthResult.Error -> _authError.value = res.message
                is LabourAuthResult.PasswordSetupRequired -> {
                    _statusBanner.value = "Complete SMS OTP & Face Lock verification to activate your account."
                    _session.value = AppSessionState.WorkerVerificationGate(res.worker.id)
                }
                is LabourAuthResult.VerificationRequired -> {
                    _statusBanner.value = res.message
                    _session.value = AppSessionState.WorkerVerificationGate(res.worker.id)
                }
                is LabourAuthResult.FaceLockRequired -> {
                    _session.value = AppSessionState.WorkerFaceLockChallenge(res.worker)
                }
            }
            _isBusy.value = false
        }
    }

    fun startFaceLockLogin(phone: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _authError.value = null
            repository.prepareFaceLockLogin(phone)
                .onSuccess { worker ->
                    _session.value = AppSessionState.WorkerFaceLockChallenge(worker)
                }
                .onFailure { err ->
                    _authError.value = err.message ?: "Unable to unlock with Face Lock."
                }
            _isBusy.value = false
        }
    }

    fun completeFaceLockUnlock(workerId: Long) {
        viewModelScope.launch {
            val worker = repository.observeWorker(workerId).firstOrNull()
            if (worker != null && worker.isFullyVerified()) {
                _authError.value = null
                _statusBanner.value = "Face Lock verified. Welcome, ${worker.fullName}."
                _session.value = AppSessionState.WorkerDashboard(worker.id)
            } else {
                _authError.value = "Account verification status is no longer active."
                _session.value = AppSessionState.WorkerVerificationGate(workerId)
            }
        }
    }

    fun verifyGateWorkerOtp(phone: String, otpCode: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _authError.value = null
            repository.verifyExistingWorkerSmsOtp(phone, otpCode)
                .onSuccess {
                    resetOtpSessionState()
                    _statusBanner.value = "Mobile number verified via SMS OTP."
                }
                .onFailure { err ->
                    _authError.value = err.message ?: "OTP verification failed."
                }
            _isBusy.value = false
        }
    }

    fun setGateWorkerPassword(workerId: Long, newPassword: String) {
        viewModelScope.launch {
            _authError.value = null
            repository.setPasswordAfterOtpVerification(workerId, newPassword)
                .onSuccess {
                    _statusBanner.value = "Labour account password saved."
                }
                .onFailure { err ->
                    _authError.value = err.message ?: "Unable to save password."
                }
        }
    }

    fun resetLabourPasswordWithOtp(
        phone: String,
        otpCode: String,
        newPassword: String,
        onResetSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _authError.value = null
            repository.resetLabourPasswordWithOtp(phone, otpCode, newPassword)
                .onSuccess {
                    resetOtpSessionState()
                    _statusBanner.value = "Password reset successfully after SMS OTP verification."
                    onResetSuccess()
                }
                .onFailure { err ->
                    _authError.value = err.message ?: "Password reset failed."
                }
            _isBusy.value = false
        }
    }

    fun openWorkerVerificationGate(workerId: Long) {
        _authError.value = null
        _session.value = AppSessionState.WorkerVerificationGate(workerId)
    }

    fun observeWorker(workerId: Long): Flow<WorkerEntity?> = repository.observeWorker(workerId)
    fun observeWorkerAttendance(workerId: Long): Flow<List<AttendanceRecordEntity>> = repository.observeWorkerAttendance(workerId)
    fun observeWorkerPayments(workerId: Long): Flow<List<WorkerPaymentEntity>> = repository.observeWorkerPayments(workerId)
    fun observeWorkerTasks(workerId: Long): Flow<List<CarpentryTaskEntity>> = repository.observeWorkerTasks(workerId)

    fun enrollWorkerFace(workerId: Long, signature: String) {
        viewModelScope.launch {
            _authError.value = null
            repository.registerWorkerFace(workerId, signature)
                .onSuccess { updated ->
                    _statusBanner.value = if (updated.isFullyVerified()) {
                        "Unique Face Lock enrolled! Your labour account is verified."
                    } else {
                        "Unique Face Lock enrolled! Awaiting Contractor verification."
                    }
                }
                .onFailure { err ->
                    val msg = err.message ?: "Face registration rejected."
                    _authError.value = msg
                    _statusBanner.value = msg
                }
        }
    }

    fun updateWorkerPhoto(workerId: Long, uri: String) {
        viewModelScope.launch {
            repository.updateWorkerPhoto(workerId, uri)
            _statusBanner.value = "Profile photo updated."
        }
    }

    fun performWorkerCheckIn(
        context: Context,
        workerId: Long,
        faceConfidence: Float,
        livenessPassed: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val locResult = LocationCaptureHelper.captureCurrentLocation(context)
            locResult.onSuccess { loc ->
                when (val res = repository.performCheckIn(
                    workerId = workerId,
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    gpsAccuracyMeters = loc.accuracyMeters,
                    faceConfidence = faceConfidence,
                    livenessVerified = livenessPassed
                )) {
                    is AttendanceActionResult.Success -> _statusBanner.value = res.message
                    is AttendanceActionResult.Error -> _statusBanner.value = res.message
                }
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "GPS capture failed."
            }
            _isBusy.value = false
        }
    }

    fun startWorkerLunch(workerId: Long) {
        viewModelScope.launch {
            when (val res = repository.startLunch(workerId)) {
                is AttendanceActionResult.Success -> _statusBanner.value = res.message
                is AttendanceActionResult.Error -> _statusBanner.value = res.message
            }
        }
    }

    fun endWorkerLunch(workerId: Long) {
        viewModelScope.launch {
            when (val res = repository.endLunch(workerId)) {
                is AttendanceActionResult.Success -> _statusBanner.value = res.message
                is AttendanceActionResult.Error -> _statusBanner.value = res.message
            }
        }
    }

    fun performWorkerCheckOut(
        context: Context,
        workerId: Long,
        faceConfidence: Float,
        livenessPassed: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val locResult = LocationCaptureHelper.captureCurrentLocation(context)
            locResult.onSuccess { loc ->
                when (val res = repository.performCheckOut(
                    workerId = workerId,
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    gpsAccuracyMeters = loc.accuracyMeters,
                    faceConfidence = faceConfidence,
                    livenessVerified = livenessPassed
                )) {
                    is AttendanceActionResult.Success -> _statusBanner.value = res.message
                    is AttendanceActionResult.Error -> _statusBanner.value = res.message
                }
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "GPS capture failed."
            }
            _isBusy.value = false
        }
    }

    fun updateWorkerTaskProgress(task: CarpentryTaskEntity, percent: Int, status: String) {
        viewModelScope.launch {
            repository.updateTaskProgressByWorker(task, percent, status)
            _statusBanner.value = "Task progress saved & synced to contractor."
        }
    }

    // --- Contractor / Admin Controls ---

    fun saveWorker(worker: WorkerEntity) {
        viewModelScope.launch {
            repository.saveWorker(worker)
                .onSuccess { _statusBanner.value = "Worker profile saved." }
                .onFailure { err -> _statusBanner.value = err.message ?: "Unable to save worker." }
        }
    }

    fun toggleWorkerActive(worker: WorkerEntity) {
        viewModelScope.launch {
            repository.toggleWorkerActive(worker)
            _statusBanner.value = if (worker.isActive) "${worker.fullName} deactivated." else "${worker.fullName} reactivated."
        }
    }

    fun verifyWorkerByAdmin(worker: WorkerEntity, approve: Boolean, note: String = "") {
        viewModelScope.launch {
            repository.adminVerifyWorker(worker.id, approve, note)
                .onSuccess { updated ->
                    _statusBanner.value = if (approve) {
                        "${updated.fullName} verification status: ${updated.verificationStatus}"
                    } else {
                        "${updated.fullName} verification rejected/revoked."
                    }
                }
                .onFailure { err -> _statusBanner.value = err.message }
        }
    }

    fun resetWorkerFaceByAdmin(worker: WorkerEntity) {
        viewModelScope.launch {
            repository.adminResetWorkerFace(worker.id)
                .onSuccess {
                    _statusBanner.value = "Face Lock reset for ${worker.fullName}. Re-enrollment required."
                }
                .onFailure { err -> _statusBanner.value = err.message }
        }
    }

    fun recordWorkerPayment(worker: WorkerEntity, amount: Double, type: String, method: String, note: String) {
        viewModelScope.launch {
            repository.recordWorkerPayment(
                WorkerPaymentEntity(
                    workerId = worker.id,
                    workerName = worker.fullName,
                    amountInr = amount,
                    paymentType = type,
                    paymentMethod = method,
                    note = note,
                    paidAtMillis = System.currentTimeMillis()
                )
            )
            _statusBanner.value = "Payment ₹${amount.roundToInt()} recorded for ${worker.fullName}."
        }
    }

    fun saveProject(project: ProjectSiteEntity) {
        viewModelScope.launch {
            repository.saveProject(project)
            _statusBanner.value = "Project site saved."
        }
    }

    fun saveCarpentryTask(task: CarpentryTaskEntity) {
        viewModelScope.launch {
            repository.saveCarpentryTask(task)
            _statusBanner.value = "Carpentry work order saved."
        }
    }

    fun saveQuotation(quote: CustomerQuotationEntity) {
        viewModelScope.launch {
            repository.saveQuotation(quote)
            _statusBanner.value = "Quotation ${quote.quoteNumber} saved."
        }
    }

    fun saveInventoryItem(item: MaterialInventoryEntity) {
        viewModelScope.launch {
            repository.saveInventoryItem(item)
            _statusBanner.value = "Inventory item saved."
        }
    }

    fun adjustInventory(item: MaterialInventoryEntity, delta: Double) {
        viewModelScope.launch {
            repository.adjustInventoryStock(item, delta)
        }
    }

    fun addFinanceEntry(entry: BusinessFinanceEntity) {
        viewModelScope.launch {
            repository.addFinanceEntry(entry)
            _statusBanner.value = "Financial entry recorded."
        }
    }

    fun todayDateKey(): String = repository.todayDateKey()

    fun buildAuditReportText(): String {
        val formatter = NumberFormat.getNumberInstance(Locale("en", "IN"))
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
        val totalIncome = financeEntries.value.filter { it.entryType == "CLIENT_PAYMENT" }.sumOf { it.amountInr }
        val totalExpense = financeEntries.value.filter { it.entryType == "EXPENSE" }.sumOf { it.amountInr }
        val netProfit = totalIncome - totalExpense
        val todayLogs = attendanceRecords.value.filter { it.dateKey == todayDateKey() }
        val sb = StringBuilder()
        sb.appendLine("NAIM INTERIOR DESIGNER PRO — BUSINESS & DIGITAL PROOF AUDIT")
        sb.appendLine("Generated: $dateStr")
        sb.appendLine("--------------------------------------------------")
        sb.appendLine("Active Sites: ${projects.value.size} | Verified Crew: ${workers.value.count { it.isFullyVerified() }}")
        sb.appendLine("Gross Client Receipts: ₹${formatter.format(totalIncome.roundToInt())}")
        sb.appendLine("Total Business Expenses: ₹${formatter.format(totalExpense.roundToInt())}")
        sb.appendLine("Net Profit: ₹${formatter.format(netProfit.roundToInt())}")
        sb.appendLine()
        sb.appendLine("TODAY'S VERIFIED ATTENDANCE (${todayDateKey()}):")
        if (todayLogs.isEmpty()) {
            sb.appendLine("No attendance logs recorded yet today.")
        } else {
            todayLogs.forEach { r ->
                sb.appendLine("• ${r.workerName} (${r.workerCode}) @ ${r.projectName}")
                sb.appendLine("  Status: ${r.status} | Face: ${if (r.faceVerifiedCheckIn) "Verified" else "Pending"} | GPS Acc: ${r.checkInGpsAccuracyMeters.roundToInt()}m")
                sb.appendLine("  Hours: ${r.totalWorkingMinutes}m | Wage: ₹${r.calculatedWageInr.roundToInt()} | Proof: ${r.digitalProofHash}")
            }
        }
        return sb.toString()
    }
}
