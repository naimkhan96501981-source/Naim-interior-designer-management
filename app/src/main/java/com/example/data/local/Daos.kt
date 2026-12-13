package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ContractorConfigDao {
    @Query("SELECT * FROM contractor_config WHERE id = 1")
    fun observeConfig(): Flow<ContractorConfigEntity?>

    @Query("SELECT * FROM contractor_config WHERE id = 1")
    suspend fun getConfig(): ContractorConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: ContractorConfigEntity)
}

@Dao
interface WorkerDao {
    @Query("SELECT * FROM workers ORDER BY isActive DESC, fullName ASC")
    fun observeAllWorkers(): Flow<List<WorkerEntity>>

    @Query("SELECT * FROM workers ORDER BY isActive DESC, fullName ASC")
    suspend fun getAllWorkersList(): List<WorkerEntity>

    @Query("SELECT * FROM workers WHERE id = :workerId")
    fun observeWorkerById(workerId: Long): Flow<WorkerEntity?>

    @Query("SELECT * FROM workers WHERE id = :workerId")
    suspend fun getWorkerById(workerId: Long): WorkerEntity?

    @Query("SELECT * FROM workers WHERE phone = :normalizedPhone LIMIT 1")
    suspend fun findByPhone(normalizedPhone: String): WorkerEntity?

    @Query("SELECT * FROM workers WHERE LOWER(workerCode) = LOWER(:identifier) OR LOWER(googleEmail) = LOWER(:identifier) OR phone = :identifier LIMIT 1")
    suspend fun findByCodeOrEmail(identifier: String): WorkerEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWorker(worker: WorkerEntity): Long

    @Update
    suspend fun updateWorker(worker: WorkerEntity)
}

@Dao
interface SmsOtpChallengeDao {
    @Query("SELECT * FROM sms_otp_challenges WHERE normalizedPhone = :normalizedPhone LIMIT 1")
    suspend fun getChallenge(normalizedPhone: String): SmsOtpChallengeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChallenge(challenge: SmsOtpChallengeEntity)

    @Query("DELETE FROM sms_otp_challenges WHERE normalizedPhone = :normalizedPhone")
    suspend fun deleteChallenge(normalizedPhone: String)
}

@Dao
interface ProjectSiteDao {
    @Query("SELECT * FROM project_sites ORDER BY createdAtMillis DESC")
    fun observeAllProjects(): Flow<List<ProjectSiteEntity>>

    @Query("SELECT * FROM project_sites WHERE id = :projectId")
    suspend fun getProjectById(projectId: Long): ProjectSiteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectSiteEntity): Long

    @Update
    suspend fun updateProject(project: ProjectSiteEntity)
}

@Dao
interface CarpentryTaskDao {
    @Query("SELECT * FROM carpentry_tasks ORDER BY updatedAtMillis DESC")
    fun observeAllTasks(): Flow<List<CarpentryTaskEntity>>

    @Query("SELECT * FROM carpentry_tasks WHERE assignedWorkerId = :workerId ORDER BY updatedAtMillis DESC")
    fun observeTasksForWorker(workerId: Long): Flow<List<CarpentryTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: CarpentryTaskEntity): Long

    @Update
    suspend fun updateTask(task: CarpentryTaskEntity)
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance_records ORDER BY checkInTimeMillis DESC")
    fun observeAllAttendance(): Flow<List<AttendanceRecordEntity>>

    @Query("SELECT * FROM attendance_records WHERE dateKey = :dateKey ORDER BY checkInTimeMillis DESC")
    fun observeAttendanceByDate(dateKey: String): Flow<List<AttendanceRecordEntity>>

    @Query("SELECT * FROM attendance_records WHERE workerId = :workerId ORDER BY checkInTimeMillis DESC")
    fun observeAttendanceForWorker(workerId: Long): Flow<List<AttendanceRecordEntity>>

    @Query("SELECT * FROM attendance_records WHERE workerId = :workerId AND dateKey = :dateKey LIMIT 1")
    suspend fun getAttendanceForWorkerOnDate(workerId: Long, dateKey: String): AttendanceRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(record: AttendanceRecordEntity): Long

    @Update
    suspend fun updateAttendance(record: AttendanceRecordEntity)
}

@Dao
interface WorkerPaymentDao {
    @Query("SELECT * FROM worker_payments ORDER BY paidAtMillis DESC")
    fun observeAllPayments(): Flow<List<WorkerPaymentEntity>>

    @Query("SELECT * FROM worker_payments WHERE workerId = :workerId ORDER BY paidAtMillis DESC")
    fun observePaymentsForWorker(workerId: Long): Flow<List<WorkerPaymentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: WorkerPaymentEntity): Long
}

@Dao
interface CustomerQuotationDao {
    @Query("SELECT * FROM customer_quotations ORDER BY createdAtMillis DESC")
    fun observeAllQuotations(): Flow<List<CustomerQuotationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuotation(quotation: CustomerQuotationEntity): Long

    @Update
    suspend fun updateQuotation(quotation: CustomerQuotationEntity)
}

@Dao
interface MaterialInventoryDao {
    @Query("SELECT * FROM material_inventory ORDER BY category ASC, name ASC")
    fun observeAllInventory(): Flow<List<MaterialInventoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: MaterialInventoryEntity): Long

    @Update
    suspend fun updateItem(item: MaterialInventoryEntity)
}

@Dao
interface BusinessFinanceDao {
    @Query("SELECT * FROM business_finance ORDER BY recordedAtMillis DESC")
    fun observeAllFinanceEntries(): Flow<List<BusinessFinanceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: BusinessFinanceEntity): Long
}

@Dao
interface ActivityProofLogDao {
    @Query("SELECT * FROM activity_proof_logs ORDER BY timestampMillis DESC LIMIT 120")
    fun observeAllLogs(): Flow<List<ActivityProofLogEntity>>

    @Query("SELECT * FROM activity_proof_logs WHERE actorCode = :workerCode ORDER BY timestampMillis DESC LIMIT 60")
    fun observeLogsForWorker(workerCode: String): Flow<List<ActivityProofLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ActivityProofLogEntity): Long
}
