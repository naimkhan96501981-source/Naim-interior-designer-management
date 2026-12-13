package com.example.data.repository

import com.example.biometric.FaceVerificationEngine
import com.example.data.local.*
import com.example.data.remote.SmsDispatchResult
import com.example.data.remote.SmsOtpService
import com.example.data.remote.TwilioSmsOtpService
import com.example.data.security.SecurityUtils
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

sealed interface ContractorAuthResult {
    data class Success(val config: ContractorConfigEntity, val requiresPasswordChange: Boolean, val requiresOtp: Boolean, val generatedOtp: String?) : ContractorAuthResult
    data class Error(val message: String) : ContractorAuthResult
}

sealed interface LabourAuthResult {
    data class FaceLockRequired(val worker: WorkerEntity) : LabourAuthResult
    data class VerificationRequired(val worker: WorkerEntity, val message: String) : LabourAuthResult
    data class PasswordSetupRequired(val worker: WorkerEntity) : LabourAuthResult
    data class Error(val message: String) : LabourAuthResult
}

sealed interface AttendanceActionResult {
    data class Success(val record: AttendanceRecordEntity, val message: String) : AttendanceActionResult
    data class Error(val message: String) : AttendanceActionResult
}

class NaimBusinessRepository(
    private val db: NaimDatabase,
    private val smsOtpService: SmsOtpService = TwilioSmsOtpService(),
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    companion object {
        const val OTP_EXPIRY_MILLIS = 5 * 60 * 1000L
        const val OTP_RESEND_COOLDOWN_SECONDS = 45
        const val MAX_OTP_ATTEMPTS = 5
    }

    fun observeContractorConfig(): Flow<ContractorConfigEntity?> = db.contractorConfigDao().observeConfig()
    fun observeAllWorkers(): Flow<List<WorkerEntity>> = db.workerDao().observeAllWorkers()
    fun observeWorker(workerId: Long): Flow<WorkerEntity?> = db.workerDao().observeWorkerById(workerId)
    fun observeAllProjects(): Flow<List<ProjectSiteEntity>> = db.projectSiteDao().observeAllProjects()
    fun observeAllTasks(): Flow<List<CarpentryTaskEntity>> = db.carpentryTaskDao().observeAllTasks()
    fun observeWorkerTasks(workerId: Long): Flow<List<CarpentryTaskEntity>> = db.carpentryTaskDao().observeTasksForWorker(workerId)
    fun observeAllAttendance(): Flow<List<AttendanceRecordEntity>> = db.attendanceDao().observeAllAttendance()
    fun observeAttendanceByDate(dateKey: String): Flow<List<AttendanceRecordEntity>> = db.attendanceDao().observeAttendanceByDate(dateKey)
    fun observeWorkerAttendance(workerId: Long): Flow<List<AttendanceRecordEntity>> = db.attendanceDao().observeAttendanceForWorker(workerId)
    fun observeAllPayments(): Flow<List<WorkerPaymentEntity>> = db.workerPaymentDao().observeAllPayments()
    fun observeWorkerPayments(workerId: Long): Flow<List<WorkerPaymentEntity>> = db.workerPaymentDao().observePaymentsForWorker(workerId)
    fun observeAllQuotations(): Flow<List<CustomerQuotationEntity>> = db.customerQuotationDao().observeAllQuotations()
    fun observeAllInventory(): Flow<List<MaterialInventoryEntity>> = db.materialInventoryDao().observeAllInventory()
    fun observeAllFinance(): Flow<List<BusinessFinanceEntity>> = db.businessFinanceDao().observeAllFinanceEntries()
    fun observeAllProofLogs(): Flow<List<ActivityProofLogEntity>> = db.activityProofLogDao().observeAllLogs()
    fun observeWorkerProofLogs(workerCode: String): Flow<List<ActivityProofLogEntity>> = db.activityProofLogDao().observeLogsForWorker(workerCode)

    fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(clockMillis()))

    fun isSmsGatewayConfigured(): Boolean = smsOtpService.isGatewayConfigured()

    suspend fun authenticateContractor(username: String, password: String): ContractorAuthResult {
        val config = db.contractorConfigDao().getConfig()
            ?: return ContractorAuthResult.Error("Contractor account not initialized.")
        if (!config.username.equals(username.trim(), ignoreCase = true)) {
            return ContractorAuthResult.Error("Invalid contractor username.")
        }
        if (!SecurityUtils.verifySaltedHash(password, config.passwordSalt, config.passwordHash)) {
            return ContractorAuthResult.Error("Incorrect contractor password.")
        }
        val otp = if (config.optionalOtpEnabled) SecurityUtils.generateSixDigitOtp() else null
        return ContractorAuthResult.Success(
            config = config,
            requiresPasswordChange = config.mustChangePassword,
            requiresOtp = config.optionalOtpEnabled,
            generatedOtp = otp
        )
    }

    suspend fun updateContractorPassword(newPassword: String, securityQuestion: String? = null, securityAnswer: String? = null): Result<Unit> {
        val config = db.contractorConfigDao().getConfig() ?: return Result.failure(IllegalStateException("Missing config"))
        if (newPassword.length < 8) {
            return Result.failure(IllegalArgumentException("Password must be at least 8 characters."))
        }
        val newSalt = SecurityUtils.generateSalt()
        val newHash = SecurityUtils.hashWithSalt(newPassword, newSalt)
        val ansSalt = if (!securityAnswer.isNullOrBlank()) SecurityUtils.generateSalt() else config.securityAnswerSalt
        val ansHash = if (!securityAnswer.isNullOrBlank()) SecurityUtils.hashWithSalt(securityAnswer.trim().lowercase(), ansSalt) else config.securityAnswerHash

        db.contractorConfigDao().upsertConfig(
            config.copy(
                passwordSalt = newSalt,
                passwordHash = newHash,
                mustChangePassword = false,
                securityQuestion = securityQuestion?.takeIf { it.isNotBlank() } ?: config.securityQuestion,
                securityAnswerSalt = ansSalt,
                securityAnswerHash = ansHash,
                updatedAtMillis = clockMillis()
            )
        )
        return Result.success(Unit)
    }

    suspend fun verifyRecoveryAnswerAndReset(username: String, answer: String, newPassword: String): Result<Unit> {
        val config = db.contractorConfigDao().getConfig() ?: return Result.failure(IllegalStateException("Account not found"))
        if (!config.username.equals(username.trim(), ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Username not found"))
        }
        if (!SecurityUtils.verifySaltedHash(answer.trim().lowercase(), config.securityAnswerSalt, config.securityAnswerHash)) {
            return Result.failure(IllegalArgumentException("Security answer did not match"))
        }
        return updateContractorPassword(newPassword)
    }

    suspend fun toggleOptionalOtp(enabled: Boolean) {
        val config = db.contractorConfigDao().getConfig() ?: return
        db.contractorConfigDao().upsertConfig(config.copy(optionalOtpEnabled = enabled, updatedAtMillis = clockMillis()))
    }

    // --- Labour Registration, SMS OTP, Password, Forgot Password & Face Lock ---

    fun computeVerificationStatus(worker: WorkerEntity): String {
        if (worker.verificationStatus == "REJECTED" && !worker.adminVerified) {
            return "REJECTED"
        }
        return when {
            !worker.smsVerified -> "PENDING_OTP"
            !worker.faceRegistered || !worker.faceConsentGranted || !worker.faceLockEnabled -> "PENDING_FACE"
            !worker.adminVerified -> "PENDING_ADMIN"
            else -> "VERIFIED"
        }
    }

    suspend fun sendLabourSmsOtp(rawPhone: String, purpose: String): Result<Int> {
        if (!SecurityUtils.isValidMobileNumber(rawPhone)) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit mobile number."))
        }
        val normalizedPhone = SecurityUtils.normalizeMobileNumber(rawPhone)
        val existingWorker = db.workerDao().findByPhone(normalizedPhone)

        when (purpose) {
            "REGISTER" -> {
                if (existingWorker != null) {
                    return Result.failure(
                        IllegalStateException("Mobile number $normalizedPhone is already registered. Please sign in or use Forgot Password.")
                    )
                }
            }
            "VERIFY_MOBILE", "FORGOT_PASSWORD" -> {
                if (existingWorker == null) {
                    return Result.failure(IllegalArgumentException("No labour account found for mobile $normalizedPhone."))
                }
                if (!existingWorker.isActive) {
                    return Result.failure(IllegalStateException("This labour account has been deactivated by the contractor."))
                }
            }
        }

        val now = clockMillis()
        val prevChallenge = db.smsOtpChallengeDao().getChallenge(normalizedPhone)
        if (prevChallenge != null && !prevChallenge.consumed) {
            val elapsedSec = ((now - prevChallenge.lastSentAtMillis) / 1000L).toInt()
            if (elapsedSec in 0 until OTP_RESEND_COOLDOWN_SECONDS) {
                val waitSec = OTP_RESEND_COOLDOWN_SECONDS - elapsedSec
                return Result.failure(IllegalStateException("Please wait ${waitSec}s before requesting another SMS OTP."))
            }
        }

        val otpCode = SecurityUtils.generateSixDigitOtp()
        val e164 = SecurityUtils.formatE164Phone(rawPhone)
        val purposeLabel = when (purpose) {
            "REGISTER" -> "Labour Registration"
            "FORGOT_PASSWORD" -> "Password Reset"
            else -> "Mobile Verification"
        }

        when (val dispatch = smsOtpService.sendOtpSms(e164, otpCode, purposeLabel)) {
            is SmsDispatchResult.Failure -> {
                return Result.failure(IllegalStateException(dispatch.reason))
            }
            is SmsDispatchResult.Sent -> {
                val otpSalt = SecurityUtils.generateSalt()
                val otpHash = SecurityUtils.hashWithSalt(otpCode, otpSalt)
                db.smsOtpChallengeDao().upsertChallenge(
                    SmsOtpChallengeEntity(
                        normalizedPhone = normalizedPhone,
                        purpose = purpose,
                        otpSalt = otpSalt,
                        otpHash = otpHash,
                        expiresAtMillis = now + OTP_EXPIRY_MILLIS,
                        lastSentAtMillis = now,
                        resendCount = (prevChallenge?.resendCount ?: 0) + 1,
                        attemptCount = 0,
                        consumed = false
                    )
                )
                db.activityProofLogDao().insertLog(
                    ActivityProofLogEntity(
                        actorRole = "LABOUR",
                        actorCode = existingWorker?.workerCode ?: normalizedPhone,
                        actorName = existingWorker?.fullName ?: normalizedPhone,
                        eventType = "SMS_OTP_DISPATCHED",
                        summary = "Real SMS OTP dispatched for $purposeLabel (Ref: ${dispatch.providerMessageId.take(12)})",
                        gpsCoords = "SMS Gateway",
                        gpsAccuracyMeters = null,
                        faceVerified = false,
                        proofHash = SecurityUtils.generateDigitalProofHash("$normalizedPhone|OTP|$purpose|$now"),
                        timestampMillis = now
                    )
                )
                return Result.success(OTP_RESEND_COOLDOWN_SECONDS)
            }
        }
    }

    private suspend fun validateAndConsumeOtp(normalizedPhone: String, expectedPurpose: String?, otpCode: String): Result<Unit> {
        val cleanOtp = otpCode.trim()
        if (cleanOtp.length != 6 || !cleanOtp.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Enter the 6-digit OTP received via SMS."))
        }
        val challenge = db.smsOtpChallengeDao().getChallenge(normalizedPhone)
            ?: return Result.failure(IllegalStateException("No active SMS OTP found. Tap Send / Resend OTP first."))

        if (challenge.consumed) {
            return Result.failure(IllegalStateException("This OTP has already been used. Request a new OTP."))
        }
        if (expectedPurpose != null && challenge.purpose != expectedPurpose) {
            return Result.failure(IllegalStateException("OTP purpose mismatch. Please request a fresh OTP."))
        }
        val now = clockMillis()
        if (now > challenge.expiresAtMillis) {
            return Result.failure(IllegalStateException("SMS OTP has expired. Please tap Resend OTP."))
        }
        if (challenge.attemptCount >= MAX_OTP_ATTEMPTS) {
            return Result.failure(IllegalStateException("Too many wrong OTP attempts. Please request a new OTP."))
        }

        if (!SecurityUtils.verifySaltedHash(cleanOtp, challenge.otpSalt, challenge.otpHash)) {
            val nextAttempts = challenge.attemptCount + 1
            db.smsOtpChallengeDao().upsertChallenge(challenge.copy(attemptCount = nextAttempts))
            val remaining = (MAX_OTP_ATTEMPTS - nextAttempts).coerceAtLeast(0)
            return Result.failure(IllegalArgumentException("Incorrect SMS OTP. $remaining attempts remaining."))
        }

        db.smsOtpChallengeDao().upsertChallenge(challenge.copy(consumed = true))
        return Result.success(Unit)
    }

    suspend fun completeLabourRegistrationWithOtp(
        fullName: String,
        rawPhone: String,
        password: String,
        tradeRole: String,
        otpCode: String
    ): Result<WorkerEntity> {
        val cleanName = fullName.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Enter your full name."))
        }
        if (!SecurityUtils.isValidMobileNumber(rawPhone)) {
            return Result.failure(IllegalArgumentException("Enter a valid mobile number."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        val normalizedPhone = SecurityUtils.normalizeMobileNumber(rawPhone)
        if (db.workerDao().findByPhone(normalizedPhone) != null) {
            return Result.failure(IllegalStateException("Mobile number $normalizedPhone is already registered."))
        }

        validateAndConsumeOtp(normalizedPhone, "REGISTER", otpCode).onFailure { return Result.failure(it) }

        val existingCount = db.workerDao().getAllWorkersList().size
        var candidateNumber = existingCount + 1
        var workerCode = "NID-W%03d".format(Locale.US, candidateNumber)
        while (db.workerDao().findByCodeOrEmail(workerCode) != null) {
            candidateNumber++
            workerCode = "NID-W%03d".format(Locale.US, candidateNumber)
        }

        val defaultSite = db.projectSiteDao().observeAllProjects().let { null }
        val now = clockMillis()
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashWithSalt(password, salt)

        val entity = WorkerEntity(
            workerCode = workerCode,
            fullName = cleanName,
            phone = normalizedPhone,
            googleEmail = "${normalizedPhone}@naimlabour.in",
            tradeRole = tradeRole.trim().ifBlank { "Skilled Labour" },
            dailyWageInr = 950.0,
            hourlyRateInr = 118.75,
            assignedSiteId = null,
            assignedSiteName = "Pending Site Assignment",
            assignedWorkDetails = "Registered via SMS OTP — awaiting Face Lock & Admin verification",
            photoUri = null,
            faceRegistered = false,
            faceSignature = null,
            faceConsentGranted = false,
            faceConsentTimestampMillis = null,
            isActive = true,
            createdAtMillis = now,
            passwordSalt = salt,
            passwordHash = hash,
            smsVerified = true,
            adminVerified = false,
            faceLockEnabled = false,
            verificationStatus = "PENDING_FACE",
            verificationNote = "SMS OTP verified. Register unique Face ID to proceed."
        )

        val insertedId = db.workerDao().insertWorker(entity)
        val saved = entity.copy(id = insertedId)
        db.activityProofLogDao().insertLog(
            ActivityProofLogEntity(
                actorRole = "LABOUR",
                actorCode = saved.workerCode,
                actorName = saved.fullName,
                eventType = "LABOUR_REGISTERED",
                summary = "Labour registered with verified mobile $normalizedPhone (awaiting Face Lock & Admin approval)",
                gpsCoords = "SMS Verified",
                gpsAccuracyMeters = null,
                faceVerified = false,
                proofHash = SecurityUtils.generateDigitalProofHash("${saved.workerCode}|REG|$normalizedPhone|$now"),
                timestampMillis = now
            )
        )
        return Result.success(saved)
    }

    suspend fun verifyExistingWorkerSmsOtp(rawPhone: String, otpCode: String): Result<WorkerEntity> {
        val normalizedPhone = SecurityUtils.normalizeMobileNumber(rawPhone)
        val worker = db.workerDao().findByPhone(normalizedPhone)
            ?: return Result.failure(IllegalArgumentException("Labour account not found for mobile $normalizedPhone."))

        validateAndConsumeOtp(normalizedPhone, null, otpCode).onFailure { return Result.failure(it) }

        val updated = worker.copy(
            smsVerified = true,
            verificationStatus = computeVerificationStatus(worker.copy(smsVerified = true)),
            verificationNote = if (worker.faceRegistered) "SMS & Face verified — awaiting Contractor verification." else "SMS verified. Enroll unique Face ID next."
        )
        db.workerDao().updateWorker(updated)
        return Result.success(updated)
    }

    suspend fun setPasswordAfterOtpVerification(workerId: Long, newPassword: String): Result<WorkerEntity> {
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        val worker = db.workerDao().getWorkerById(workerId)
            ?: return Result.failure(IllegalArgumentException("Labour account not found."))
        if (!worker.smsVerified) {
            return Result.failure(IllegalStateException("Verify your mobile number via SMS OTP before setting a password."))
        }
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashWithSalt(newPassword, salt)
        val updated = worker.copy(passwordSalt = salt, passwordHash = hash)
        db.workerDao().updateWorker(updated)
        return Result.success(updated)
    }

    suspend fun resetLabourPasswordWithOtp(rawPhone: String, otpCode: String, newPassword: String): Result<WorkerEntity> {
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        val normalizedPhone = SecurityUtils.normalizeMobileNumber(rawPhone)
        val worker = db.workerDao().findByPhone(normalizedPhone)
            ?: return Result.failure(IllegalArgumentException("No labour account registered with $normalizedPhone."))
        if (!worker.isActive) {
            return Result.failure(IllegalStateException("This labour account has been deactivated by the contractor."))
        }

        validateAndConsumeOtp(normalizedPhone, "FORGOT_PASSWORD", otpCode).onFailure { return Result.failure(it) }

        val now = clockMillis()
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashWithSalt(newPassword, salt)
        val nextSmsVerified = true
        val updatedBase = worker.copy(
            passwordSalt = salt,
            passwordHash = hash,
            smsVerified = nextSmsVerified
        )
        val updated = updatedBase.copy(verificationStatus = computeVerificationStatus(updatedBase))
        db.workerDao().updateWorker(updated)

        db.activityProofLogDao().insertLog(
            ActivityProofLogEntity(
                actorRole = "LABOUR",
                actorCode = updated.workerCode,
                actorName = updated.fullName,
                eventType = "LABOUR_PASSWORD_RESET",
                summary = "Labour password reset after real SMS OTP verification",
                gpsCoords = "SMS Verified",
                gpsAccuracyMeters = null,
                faceVerified = false,
                proofHash = SecurityUtils.generateDigitalProofHash("${updated.workerCode}|PWD_RESET|$now"),
                timestampMillis = now
            )
        )
        return Result.success(updated)
    }

    suspend fun authenticateLabourWithPassword(rawPhone: String, password: String): LabourAuthResult {
        if (!SecurityUtils.isValidMobileNumber(rawPhone)) {
            return LabourAuthResult.Error("Enter a valid registered mobile number.")
        }
        val normalizedPhone = SecurityUtils.normalizeMobileNumber(rawPhone)
        val worker = db.workerDao().findByPhone(normalizedPhone)
            ?: return LabourAuthResult.Error("No labour account found for mobile $normalizedPhone. Register first.")
        if (!worker.isActive) {
            return LabourAuthResult.Error("This labour account has been deactivated by the contractor.")
        }

        if (!worker.smsVerified) {
            return LabourAuthResult.VerificationRequired(
                worker = worker,
                message = "Mobile OTP verification required before accessing labour features."
            )
        }

        if (worker.passwordHash.isBlank()) {
            return LabourAuthResult.PasswordSetupRequired(worker)
        }

        if (!SecurityUtils.verifySaltedHash(password, worker.passwordSalt, worker.passwordHash)) {
            return LabourAuthResult.Error("Incorrect password for mobile $normalizedPhone.")
        }

        if (!worker.isFullyVerified()) {
            val msg = when (worker.verificationStatus) {
                "PENDING_FACE" -> "Please enroll your unique Face ID & Face Lock to continue."
                "PENDING_ADMIN" -> "Account is pending Contractor/Admin verification."
                "REJECTED" -> worker.verificationNote.ifBlank { "Account verification was rejected by Contractor." }
                else -> "Complete all verification steps to unlock labour features."
            }
            return LabourAuthResult.VerificationRequired(worker, msg)
        }

        return LabourAuthResult.FaceLockRequired(worker)
    }

    suspend fun prepareFaceLockLogin(rawPhone: String): Result<WorkerEntity> {
        if (!SecurityUtils.isValidMobileNumber(rawPhone)) {
            return Result.failure(IllegalArgumentException("Enter a valid registered mobile number."))
        }
        val normalizedPhone = SecurityUtils.normalizeMobileNumber(rawPhone)
        val worker = db.workerDao().findByPhone(normalizedPhone)
            ?: return Result.failure(IllegalArgumentException("No labour account found for mobile $normalizedPhone."))
        if (!worker.isActive) {
            return Result.failure(IllegalStateException("This labour account has been deactivated by the contractor."))
        }
        if (!worker.smsVerified) {
            return Result.failure(IllegalStateException("Complete SMS OTP verification before using Face Lock."))
        }
        if (!worker.faceRegistered || !worker.faceLockEnabled || worker.faceSignature.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Face Lock is not yet enrolled on this account. Sign in to complete setup."))
        }
        if (!worker.adminVerified || worker.verificationStatus != "VERIFIED") {
            return Result.failure(IllegalStateException("Your account must be approved by the Contractor before Face Lock login."))
        }
        return Result.success(worker)
    }

    suspend fun registerWorkerFace(
        workerId: Long,
        faceSignature: String
    ): Result<WorkerEntity> {
        val worker = db.workerDao().getWorkerById(workerId)
            ?: return Result.failure(IllegalArgumentException("Worker not found"))
        if (!worker.smsVerified) {
            return Result.failure(IllegalStateException("Verify your mobile number via SMS OTP before registering Face Lock."))
        }

        val allWorkers = db.workerDao().getAllWorkersList()
        val duplicateOwner = FaceVerificationEngine.findDuplicateFaceWorker(
            liveSignature = faceSignature,
            allWorkers = allWorkers,
            excludeWorkerId = workerId
        )
        val now = clockMillis()
        if (duplicateOwner != null) {
            db.activityProofLogDao().insertLog(
                ActivityProofLogEntity(
                    actorRole = "SECURITY",
                    actorCode = worker.workerCode,
                    actorName = worker.fullName,
                    eventType = "DUPLICATE_FACE_BLOCKED",
                    summary = "Blocked duplicate face registration matching ${duplicateOwner.workerCode} (${duplicateOwner.fullName})",
                    gpsCoords = "On-Device",
                    gpsAccuracyMeters = null,
                    faceVerified = false,
                    proofHash = SecurityUtils.generateDigitalProofHash("${worker.workerCode}|DUP_FACE|$now"),
                    timestampMillis = now
                )
            )
            return Result.failure(
                IllegalStateException("Duplicate face identity detected! This face is already linked to another labour account (${duplicateOwner.workerCode}). Each labour worker must have a unique face identity.")
            )
        }

        val candidate = worker.copy(
            faceRegistered = true,
            faceSignature = faceSignature,
            faceConsentGranted = true,
            faceConsentTimestampMillis = now,
            faceLockEnabled = true
        )
        val nextStatus = computeVerificationStatus(candidate)
        val updated = candidate.copy(
            verificationStatus = nextStatus,
            verificationNote = if (nextStatus == "VERIFIED") "Fully verified & Face Lock active" else "Face Lock active — awaiting Contractor verification"
        )
        db.workerDao().updateWorker(updated)
        db.activityProofLogDao().insertLog(
            ActivityProofLogEntity(
                actorRole = "WORKER",
                actorCode = worker.workerCode,
                actorName = worker.fullName,
                eventType = "FACE_ENROLLMENT",
                summary = "Registered unique Face ID & enabled Face Lock with explicit consent",
                gpsCoords = "On-Device",
                gpsAccuracyMeters = null,
                faceVerified = true,
                proofHash = SecurityUtils.generateDigitalProofHash("${worker.workerCode}|ENROLL|$now"),
                timestampMillis = now
            )
        )
        return Result.success(updated)
    }

    suspend fun adminVerifyWorker(workerId: Long, approve: Boolean, note: String = ""): Result<WorkerEntity> {
        val worker = db.workerDao().getWorkerById(workerId)
            ?: return Result.failure(IllegalArgumentException("Worker not found."))
        val now = clockMillis()
        val updated = if (approve) {
            val base = worker.copy(
                adminVerified = true,
                isActive = true,
                verificationStatus = "PENDING_ADMIN"
            )
            val computed = computeVerificationStatus(base)
            base.copy(
                verificationStatus = computed,
                verificationNote = note.ifBlank {
                    when (computed) {
                        "VERIFIED" -> "Approved by Contractor — full labour access active"
                        "PENDING_OTP" -> "Pre-approved by Contractor — awaiting worker SMS OTP & Face Lock"
                        else -> "Pre-approved by Contractor — awaiting worker Face Lock setup"
                    }
                }
            )
        } else {
            worker.copy(
                adminVerified = false,
                verificationStatus = "REJECTED",
                verificationNote = note.ifBlank { "Verification revoked/rejected by Contractor" }
            )
        }
        db.workerDao().updateWorker(updated)
        db.activityProofLogDao().insertLog(
            ActivityProofLogEntity(
                actorRole = "CONTRACTOR",
                actorCode = updated.workerCode,
                actorName = updated.fullName,
                eventType = if (approve) "ADMIN_VERIFY_LABOUR" else "ADMIN_REJECT_LABOUR",
                summary = if (approve) "Contractor verified labour account (${updated.verificationStatus})" else "Contractor rejected/revoked verification: ${updated.verificationNote}",
                gpsCoords = "Admin Portal",
                gpsAccuracyMeters = null,
                faceVerified = updated.faceRegistered,
                proofHash = SecurityUtils.generateDigitalProofHash("${updated.workerCode}|ADMIN_VERIFY|$approve|$now"),
                timestampMillis = now
            )
        )
        return Result.success(updated)
    }

    suspend fun adminResetWorkerFace(workerId: Long): Result<WorkerEntity> {
        val worker = db.workerDao().getWorkerById(workerId)
            ?: return Result.failure(IllegalArgumentException("Worker not found."))
        val base = worker.copy(
            faceRegistered = false,
            faceSignature = null,
            faceConsentGranted = false,
            faceConsentTimestampMillis = null,
            faceLockEnabled = false
        )
        val updated = base.copy(
            verificationStatus = computeVerificationStatus(base),
            verificationNote = "Face Lock reset by Contractor — re-enrollment required"
        )
        db.workerDao().updateWorker(updated)
        return Result.success(updated)
    }

    suspend fun updateWorkerPhoto(workerId: Long, photoUri: String) {
        val worker = db.workerDao().getWorkerById(workerId) ?: return
        db.workerDao().updateWorker(worker.copy(photoUri = photoUri))
    }

    suspend fun performCheckIn(
        workerId: Long,
        latitude: Double,
        longitude: Double,
        gpsAccuracyMeters: Float,
        faceConfidence: Float,
        livenessVerified: Boolean
    ): AttendanceActionResult {
        val worker = db.workerDao().getWorkerById(workerId)
            ?: return AttendanceActionResult.Error("Worker profile missing.")
        if (!worker.isFullyVerified()) {
            return AttendanceActionResult.Error("Only fully verified labour workers (SMS OTP + Face Lock + Admin verified) can check in.")
        }
        val dateKey = todayDateKey()
        val existing = db.attendanceDao().getAttendanceForWorkerOnDate(workerId, dateKey)
        if (existing != null) {
            return AttendanceActionResult.Error("Duplicate check-in prevented: already checked in today ($dateKey).")
        }

        val site = worker.assignedSiteId?.let { db.projectSiteDao().getProjectById(it) }
        val distanceMeters = site?.let {
            SecurityUtils.haversineDistanceMeters(latitude, longitude, it.latitude, it.longitude)
        }
        val now = clockMillis()
        val proofHash = SecurityUtils.generateDigitalProofHash(
            "${worker.workerCode}|CHECK_IN|$dateKey|$now|$latitude|$longitude|$faceConfidence"
        )

        val record = AttendanceRecordEntity(
            workerId = worker.id,
            workerCode = worker.workerCode,
            workerName = worker.fullName,
            projectId = worker.assignedSiteId,
            projectName = worker.assignedSiteName.ifBlank { "General Site" },
            dateKey = dateKey,
            checkInTimeMillis = now,
            lunchStartMillis = null,
            lunchEndMillis = null,
            checkOutTimeMillis = null,
            checkInLat = latitude,
            checkInLng = longitude,
            checkInGpsAccuracyMeters = gpsAccuracyMeters,
            checkInDistanceFromSiteMeters = distanceMeters,
            checkOutLat = null,
            checkOutLng = null,
            checkOutGpsAccuracyMeters = null,
            faceVerifiedCheckIn = true,
            faceVerifiedCheckOut = false,
            livenessVerified = livenessVerified,
            faceMatchConfidence = faceConfidence,
            totalWorkingMinutes = 0,
            lunchMinutes = 0,
            calculatedWageInr = 0.0,
            status = "Checked In",
            digitalProofHash = proofHash,
            notes = if (distanceMeters != null && site != null && distanceMeters > site.geofenceRadiusMeters) {
                "Off-site radius (${distanceMeters.roundToInt()}m from site)"
            } else {
                "Verified On-Site"
            }
        )

        val insertedId = db.attendanceDao().insertAttendance(record)
        val saved = record.copy(id = insertedId)

        db.activityProofLogDao().insertLog(
            ActivityProofLogEntity(
                actorRole = "WORKER",
                actorCode = worker.workerCode,
                actorName = worker.fullName,
                eventType = "CHECK_IN",
                summary = "Face-verified check-in at ${saved.projectName} (${saved.notes})",
                gpsCoords = "%.5f, %.5f".format(Locale.US, latitude, longitude),
                gpsAccuracyMeters = gpsAccuracyMeters,
                faceVerified = true,
                proofHash = proofHash,
                timestampMillis = now
            )
        )
        return AttendanceActionResult.Success(saved, "Checked in successfully with Face & GPS proof.")
    }

    suspend fun startLunch(workerId: Long): AttendanceActionResult {
        val worker = db.workerDao().getWorkerById(workerId)
            ?: return AttendanceActionResult.Error("Worker profile missing.")
        if (!worker.isFullyVerified()) {
            return AttendanceActionResult.Error("Only verified labour workers can log lunch breaks.")
        }
        val dateKey = todayDateKey()
        val record = db.attendanceDao().getAttendanceForWorkerOnDate(workerId, dateKey)
            ?: return AttendanceActionResult.Error("You must check in before starting lunch.")
        if (record.checkOutTimeMillis != null) {
            return AttendanceActionResult.Error("Cannot start lunch after check-out.")
        }
        if (record.lunchStartMillis != null) {
            return AttendanceActionResult.Error("Lunch already recorded for today.")
        }
        val now = clockMillis()
        val updated = record.copy(lunchStartMillis = now, status = "On Lunch")
        db.attendanceDao().updateAttendance(updated)
        db.activityProofLogDao().insertLog(
            ActivityProofLogEntity(
                actorRole = "WORKER",
                actorCode = record.workerCode,
                actorName = record.workerName,
                eventType = "LUNCH_START",
                summary = "Disclosed lunch break started at ${record.projectName}",
                gpsCoords = "%.5f, %.5f".format(Locale.US, record.checkInLat, record.checkInLng),
                gpsAccuracyMeters = record.checkInGpsAccuracyMeters,
                faceVerified = record.faceVerifiedCheckIn,
                proofHash = SecurityUtils.generateDigitalProofHash("${record.workerCode}|LUNCH_START|$now"),
                timestampMillis = now
            )
        )
        return AttendanceActionResult.Success(updated, "Lunch break started.")
    }

    suspend fun endLunch(workerId: Long): AttendanceActionResult {
        val worker = db.workerDao().getWorkerById(workerId)
            ?: return AttendanceActionResult.Error("Worker profile missing.")
        if (!worker.isFullyVerified()) {
            return AttendanceActionResult.Error("Only verified labour workers can log lunch breaks.")
        }
        val dateKey = todayDateKey()
        val record = db.attendanceDao().getAttendanceForWorkerOnDate(workerId, dateKey)
            ?: return AttendanceActionResult.Error("No active check-in found.")
        val start = record.lunchStartMillis
            ?: return AttendanceActionResult.Error("Lunch has not started yet.")
        if (record.lunchEndMillis != null) {
            return AttendanceActionResult.Error("Lunch already ended today.")
        }
        val now = clockMillis()
        val lunchMins = max(1, ((now - start) / 60_000L).toInt())
        val updated = record.copy(
            lunchEndMillis = now,
            lunchMinutes = lunchMins,
            status = "Checked In"
        )
        db.attendanceDao().updateAttendance(updated)
        db.activityProofLogDao().insertLog(
            ActivityProofLogEntity(
                actorRole = "WORKER",
                actorCode = record.workerCode,
                actorName = record.workerName,
                eventType = "LUNCH_END",
                summary = "Lunch break ended ($lunchMins mins) at ${record.projectName}",
                gpsCoords = "%.5f, %.5f".format(Locale.US, record.checkInLat, record.checkInLng),
                gpsAccuracyMeters = record.checkInGpsAccuracyMeters,
                faceVerified = record.faceVerifiedCheckIn,
                proofHash = SecurityUtils.generateDigitalProofHash("${record.workerCode}|LUNCH_END|$now"),
                timestampMillis = now
            )
        )
        return AttendanceActionResult.Success(updated, "Lunch ended ($lunchMins min). Back on duty.")
    }

    suspend fun performCheckOut(
        workerId: Long,
        latitude: Double,
        longitude: Double,
        gpsAccuracyMeters: Float,
        faceConfidence: Float,
        livenessVerified: Boolean
    ): AttendanceActionResult {
        val worker = db.workerDao().getWorkerById(workerId)
            ?: return AttendanceActionResult.Error("Worker profile missing.")
        if (!worker.isFullyVerified()) {
            return AttendanceActionResult.Error("Only verified labour workers can check out.")
        }
        val dateKey = todayDateKey()
        val record = db.attendanceDao().getAttendanceForWorkerOnDate(workerId, dateKey)
            ?: return AttendanceActionResult.Error("Check-in required before checking out.")
        if (record.checkOutTimeMillis != null) {
            return AttendanceActionResult.Error("Already checked out today.")
        }

        val now = clockMillis()
        val resolvedLunchEnd = if (record.lunchStartMillis != null && record.lunchEndMillis == null) now else record.lunchEndMillis
        val lunchMins = if (record.lunchStartMillis != null && resolvedLunchEnd != null) {
            max(0, ((resolvedLunchEnd - record.lunchStartMillis) / 60_000L).toInt())
        } else {
            record.lunchMinutes
        }

        val grossMins = max(1, ((now - record.checkInTimeMillis) / 60_000L).toInt())
        val netWorkingMins = max(1, grossMins - lunchMins)
        val hoursWorked = netWorkingMins / 60.0
        val wageEarned = if (hoursWorked >= 7.5) {
            worker.dailyWageInr
        } else {
            (hoursWorked * worker.hourlyRateInr).coerceAtMost(worker.dailyWageInr * 1.25)
        }

        val finalProofHash = SecurityUtils.generateDigitalProofHash(
            "${worker.workerCode}|CHECK_OUT|$dateKey|$now|$latitude|$longitude|$netWorkingMins|$wageEarned"
        )

        val updated = record.copy(
            lunchEndMillis = resolvedLunchEnd,
            lunchMinutes = lunchMins,
            checkOutTimeMillis = now,
            checkOutLat = latitude,
            checkOutLng = longitude,
            checkOutGpsAccuracyMeters = gpsAccuracyMeters,
            faceVerifiedCheckOut = true,
            livenessVerified = record.livenessVerified && livenessVerified,
            faceMatchConfidence = (record.faceMatchConfidence + faceConfidence) / 2f,
            totalWorkingMinutes = netWorkingMins,
            calculatedWageInr = (wageEarned * 100.0).roundToInt() / 100.0,
            status = "Checked Out",
            digitalProofHash = finalProofHash
        )
        db.attendanceDao().updateAttendance(updated)

        db.activityProofLogDao().insertLog(
            ActivityProofLogEntity(
                actorRole = "WORKER",
                actorCode = worker.workerCode,
                actorName = worker.fullName,
                eventType = "CHECK_OUT",
                summary = "Face-verified check-out (${netWorkingMins}m net, ₹${updated.calculatedWageInr.roundToInt()})",
                gpsCoords = "%.5f, %.5f".format(Locale.US, latitude, longitude),
                gpsAccuracyMeters = gpsAccuracyMeters,
                faceVerified = true,
                proofHash = finalProofHash,
                timestampMillis = now
            )
        )
        return AttendanceActionResult.Success(updated, "Checked out! Wage recorded: ₹${updated.calculatedWageInr.roundToInt()}")
    }

    suspend fun saveWorker(worker: WorkerEntity): Result<Long> {
        if (!SecurityUtils.isValidMobileNumber(worker.phone)) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit mobile number."))
        }
        val normalizedPhone = SecurityUtils.normalizeMobileNumber(worker.phone)
        val existingByPhone = db.workerDao().findByPhone(normalizedPhone)
        if (existingByPhone != null && existingByPhone.id != worker.id) {
            return Result.failure(IllegalStateException("Mobile number $normalizedPhone is already used by ${existingByPhone.fullName}."))
        }
        val normalizedWorker = worker.copy(
            phone = normalizedPhone,
            verificationStatus = computeVerificationStatus(worker)
        )
        return if (normalizedWorker.id == 0L) {
            Result.success(db.workerDao().insertWorker(normalizedWorker))
        } else {
            db.workerDao().updateWorker(normalizedWorker)
            Result.success(normalizedWorker.id)
        }
    }

    suspend fun toggleWorkerActive(worker: WorkerEntity) {
        db.workerDao().updateWorker(worker.copy(isActive = !worker.isActive))
    }

    suspend fun saveProject(project: ProjectSiteEntity): Long {
        return if (project.id == 0L) db.projectSiteDao().insertProject(project)
        else {
            db.projectSiteDao().updateProject(project)
            project.id
        }
    }

    suspend fun saveCarpentryTask(task: CarpentryTaskEntity): Long {
        return if (task.id == 0L) db.carpentryTaskDao().insertTask(task)
        else {
            db.carpentryTaskDao().updateTask(task)
            task.id
        }
    }

    suspend fun updateTaskProgressByWorker(task: CarpentryTaskEntity, newPercent: Int, newStatus: String) {
        val worker = task.assignedWorkerId?.let { db.workerDao().getWorkerById(it) }
        if (worker != null && !worker.isFullyVerified()) return
        val now = clockMillis()
        db.carpentryTaskDao().updateTask(
            task.copy(completionPercent = newPercent.coerceIn(0, 100), status = newStatus, updatedAtMillis = now)
        )
        db.activityProofLogDao().insertLog(
            ActivityProofLogEntity(
                actorRole = "WORKER",
                actorCode = "TASK-${task.id}",
                actorName = task.assignedWorkerName,
                eventType = "WORK_UPDATE",
                summary = "Updated '${task.title}' to $newPercent% ($newStatus)",
                gpsCoords = task.projectName,
                gpsAccuracyMeters = null,
                faceVerified = false,
                proofHash = SecurityUtils.generateDigitalProofHash("TASK|${task.id}|$newPercent|$now"),
                timestampMillis = now
            )
        )
    }

    suspend fun recordWorkerPayment(payment: WorkerPaymentEntity) {
        db.workerPaymentDao().insertPayment(payment)
        db.businessFinanceDao().insertEntry(
            BusinessFinanceEntity(
                projectId = null,
                projectName = "Payroll",
                entryType = "EXPENSE",
                category = "Labour Payout",
                description = "${payment.paymentType} to ${payment.workerName} (${payment.paymentMethod})",
                amountInr = payment.amountInr,
                recordedAtMillis = payment.paidAtMillis
            )
        )
    }

    suspend fun saveQuotation(quote: CustomerQuotationEntity): Long {
        return if (quote.id == 0L) db.customerQuotationDao().insertQuotation(quote)
        else {
            db.customerQuotationDao().updateQuotation(quote)
            quote.id
        }
    }

    suspend fun saveInventoryItem(item: MaterialInventoryEntity): Long {
        return if (item.id == 0L) db.materialInventoryDao().insertItem(item)
        else {
            db.materialInventoryDao().updateItem(item)
            item.id
        }
    }

    suspend fun adjustInventoryStock(item: MaterialInventoryEntity, delta: Double) {
        val nextQty = (item.quantityInStock + delta).coerceAtLeast(0.0)
        db.materialInventoryDao().updateItem(
            item.copy(quantityInStock = nextQty, lastUpdatedMillis = clockMillis())
        )
    }

    suspend fun addFinanceEntry(entry: BusinessFinanceEntity) {
        db.businessFinanceDao().insertEntry(entry)
    }
}
