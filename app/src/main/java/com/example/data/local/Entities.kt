package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "contractor_config")
data class ContractorConfigEntity(
    @PrimaryKey val id: Int = 1,
    val username: String,
    val fullName: String,
    val companyName: String,
    val passwordSalt: String,
    val passwordHash: String,
    val mustChangePassword: Boolean,
    val securityQuestion: String,
    val securityAnswerSalt: String,
    val securityAnswerHash: String,
    val recoveryEmail: String,
    val optionalOtpEnabled: Boolean,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "workers",
    indices = [
        Index(value = ["phone"], unique = true),
        Index(value = ["workerCode"], unique = true)
    ]
)
data class WorkerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val workerCode: String,
    val fullName: String,
    val phone: String,
    val googleEmail: String,
    val tradeRole: String,
    val dailyWageInr: Double,
    val hourlyRateInr: Double,
    val assignedSiteId: Long?,
    val assignedSiteName: String,
    val assignedWorkDetails: String,
    val photoUri: String?,
    val faceRegistered: Boolean,
    val faceSignature: String?,
    val faceConsentGranted: Boolean,
    val faceConsentTimestampMillis: Long?,
    val isActive: Boolean,
    val createdAtMillis: Long,
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val smsVerified: Boolean = false,
    val adminVerified: Boolean = false,
    val faceLockEnabled: Boolean = false,
    val verificationStatus: String = "PENDING_OTP",
    val verificationNote: String = ""
) {
    fun isFullyVerified(): Boolean =
        isActive &&
            smsVerified &&
            faceRegistered &&
            faceConsentGranted &&
            faceLockEnabled &&
            adminVerified &&
            verificationStatus == "VERIFIED"
}

@Entity(tableName = "sms_otp_challenges")
data class SmsOtpChallengeEntity(
    @PrimaryKey val normalizedPhone: String,
    val purpose: String,
    val otpSalt: String,
    val otpHash: String,
    val expiresAtMillis: Long,
    val lastSentAtMillis: Long,
    val resendCount: Int,
    val attemptCount: Int,
    val consumed: Boolean
)

@Entity(tableName = "project_sites")
data class ProjectSiteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val siteCode: String,
    val name: String,
    val clientName: String,
    val clientPhone: String,
    val address: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val geofenceRadiusMeters: Double,
    val budgetInr: Double,
    val progressPercent: Int,
    val status: String,
    val heroImageKey: String,
    val notes: String,
    val createdAtMillis: Long
)

@Entity(tableName = "carpentry_tasks")
data class CarpentryTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val projectName: String,
    val title: String,
    val unitType: String,
    val assignedWorkerId: Long?,
    val assignedWorkerName: String,
    val materialSpec: String,
    val dimensions: String,
    val status: String,
    val completionPercent: Int,
    val woodSheetsUsed: Int,
    val dueDateLabel: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "attendance_records")
data class AttendanceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val workerId: Long,
    val workerCode: String,
    val workerName: String,
    val projectId: Long?,
    val projectName: String,
    val dateKey: String,
    val checkInTimeMillis: Long,
    val lunchStartMillis: Long?,
    val lunchEndMillis: Long?,
    val checkOutTimeMillis: Long?,
    val checkInLat: Double,
    val checkInLng: Double,
    val checkInGpsAccuracyMeters: Float,
    val checkInDistanceFromSiteMeters: Double?,
    val checkOutLat: Double?,
    val checkOutLng: Double?,
    val checkOutGpsAccuracyMeters: Float?,
    val faceVerifiedCheckIn: Boolean,
    val faceVerifiedCheckOut: Boolean,
    val livenessVerified: Boolean,
    val faceMatchConfidence: Float,
    val totalWorkingMinutes: Int,
    val lunchMinutes: Int,
    val calculatedWageInr: Double,
    val status: String,
    val digitalProofHash: String,
    val notes: String
)

@Entity(tableName = "worker_payments")
data class WorkerPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val workerId: Long,
    val workerName: String,
    val amountInr: Double,
    val paymentType: String,
    val paymentMethod: String,
    val note: String,
    val paidAtMillis: Long
)

@Entity(tableName = "customer_quotations")
data class CustomerQuotationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val quoteNumber: String,
    val customerName: String,
    val customerPhone: String,
    val projectTitle: String,
    val siteAddress: String,
    val designScope: String,
    val carpentryScope: String,
    val materialCostInr: Double,
    val labourCostInr: Double,
    val designFeeInr: Double,
    val discountInr: Double,
    val totalAmountInr: Double,
    val status: String,
    val createdAtMillis: Long
)

@Entity(tableName = "material_inventory")
data class MaterialInventoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val itemCode: String,
    val name: String,
    val category: String,
    val unit: String,
    val quantityInStock: Double,
    val minReorderLevel: Double,
    val unitCostInr: Double,
    val supplierName: String,
    val lastUpdatedMillis: Long
)

@Entity(tableName = "business_finance")
data class BusinessFinanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long?,
    val projectName: String,
    val entryType: String, // "EXPENSE" or "CLIENT_PAYMENT"
    val category: String,
    val description: String,
    val amountInr: Double,
    val recordedAtMillis: Long
)

@Entity(tableName = "activity_proof_logs")
data class ActivityProofLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val actorRole: String,
    val actorCode: String,
    val actorName: String,
    val eventType: String,
    val summary: String,
    val gpsCoords: String,
    val gpsAccuracyMeters: Float?,
    val faceVerified: Boolean,
    val proofHash: String,
    val timestampMillis: Long
)
