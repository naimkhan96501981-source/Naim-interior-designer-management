package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.security.SecurityUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ContractorConfigEntity::class,
        WorkerEntity::class,
        ProjectSiteEntity::class,
        CarpentryTaskEntity::class,
        AttendanceRecordEntity::class,
        WorkerPaymentEntity::class,
        CustomerQuotationEntity::class,
        MaterialInventoryEntity::class,
        BusinessFinanceEntity::class,
        ActivityProofLogEntity::class,
        SmsOtpChallengeEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class NaimDatabase : RoomDatabase() {
    abstract fun contractorConfigDao(): ContractorConfigDao
    abstract fun workerDao(): WorkerDao
    abstract fun smsOtpChallengeDao(): SmsOtpChallengeDao
    abstract fun projectSiteDao(): ProjectSiteDao
    abstract fun carpentryTaskDao(): CarpentryTaskDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun workerPaymentDao(): WorkerPaymentDao
    abstract fun customerQuotationDao(): CustomerQuotationDao
    abstract fun materialInventoryDao(): MaterialInventoryDao
    abstract fun businessFinanceDao(): BusinessFinanceDao
    abstract fun activityProofLogDao(): ActivityProofLogDao

    companion object {
        @Volatile
        private var INSTANCE: NaimDatabase? = null

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE contractor_config SET fullName = 'Naim'")
                db.execSQL("DELETE FROM workers")
                val now = System.currentTimeMillis()
                db.execSQL(
                    """
                    INSERT INTO workers (
                        id, workerCode, fullName, phone, googleEmail, tradeRole,
                        dailyWageInr, hourlyRateInr, assignedSiteId, assignedSiteName,
                        assignedWorkDetails, photoUri, faceRegistered, faceSignature,
                        faceConsentGranted, faceConsentTimestampMillis, isActive, createdAtMillis
                    ) VALUES (
                        1, 'NID-W001', 'Naim', '9650198120', 'naimkhan96501981@gmail.com',
                        'Master Interior & Carpenter', 1400.0, 175.0, 1,
                        'Vasant Vihar Penthouse',
                        'Fluted walnut living room wall paneling & bespoke carpentry',
                        NULL, 0, NULL, 0, NULL, 1, $now
                    )
                    """.trimIndent()
                )
                db.execSQL("UPDATE carpentry_tasks SET assignedWorkerId = 1, assignedWorkerName = 'Naim'")
            }
        }

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val salt = SecurityUtils.generateSalt()
                val hash = SecurityUtils.hashWithSalt("NAIM844851", salt)
                val now = System.currentTimeMillis()
                db.execSQL(
                    "UPDATE contractor_config SET passwordSalt = ?, passwordHash = ?, mustChangePassword = 0, updatedAtMillis = ? WHERE id = 1",
                    arrayOf<Any>(salt, hash, now)
                )
            }
        }

        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workers ADD COLUMN passwordSalt TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE workers ADD COLUMN passwordHash TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE workers ADD COLUMN smsVerified INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workers ADD COLUMN adminVerified INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workers ADD COLUMN faceLockEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workers ADD COLUMN verificationStatus TEXT NOT NULL DEFAULT 'PENDING_OTP'")
                db.execSQL("ALTER TABLE workers ADD COLUMN verificationNote TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_workers_phone ON workers(phone)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_workers_workerCode ON workers(workerCode)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sms_otp_challenges (
                        normalizedPhone TEXT NOT NULL PRIMARY KEY,
                        purpose TEXT NOT NULL,
                        otpSalt TEXT NOT NULL,
                        otpHash TEXT NOT NULL,
                        expiresAtMillis INTEGER NOT NULL,
                        lastSentAtMillis INTEGER NOT NULL,
                        resendCount INTEGER NOT NULL,
                        attemptCount INTEGER NOT NULL,
                        consumed INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): NaimDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): NaimDatabase {
            return Room.databaseBuilder(
                context,
                NaimDatabase::class.java,
                "naim_interior_designer_pro.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialBusinessData(getInstance(context))
                        }
                    }
                })
                .build()
        }

        private suspend fun seedInitialBusinessData(database: NaimDatabase) {
            if (database.contractorConfigDao().getConfig() != null) return

            val now = System.currentTimeMillis()
            val pwdSalt = SecurityUtils.generateSalt()
            val ansSalt = SecurityUtils.generateSalt()

            database.contractorConfigDao().upsertConfig(
                ContractorConfigEntity(
                    id = 1,
                    username = "naim_admin",
                    fullName = "Naim",
                    companyName = "NAIM INTERIOR DESIGNER PRO",
                    passwordSalt = pwdSalt,
                    passwordHash = SecurityUtils.hashWithSalt("NAIM844851", pwdSalt),
                    mustChangePassword = false,
                    securityQuestion = "What is your workshop city?",
                    securityAnswerSalt = ansSalt,
                    securityAnswerHash = SecurityUtils.hashWithSalt("delhi", ansSalt),
                    recoveryEmail = "naimkhan96501981@gmail.com",
                    optionalOtpEnabled = false,
                    updatedAtMillis = now
                )
            )

            val site1Id = database.projectSiteDao().insertProject(
                ProjectSiteEntity(
                    siteCode = "PRJ-101",
                    name = "Vasant Vihar Penthouse",
                    clientName = "Mr. Aarav Malhotra",
                    clientPhone = "9811045210",
                    address = "B-14 Vasant Vihar, New Delhi",
                    category = "Interior Design",
                    latitude = 28.5603,
                    longitude = 77.1617,
                    geofenceRadiusMeters = 250.0,
                    budgetInr = 2850000.0,
                    progressPercent = 68,
                    status = "Active",
                    heroImageKey = "living",
                    notes = "Walnut fluted wall paneling, Italian travertine island & cove lighting.",
                    createdAtMillis = now - 86_400_000L * 14
                )
            )

            val site2Id = database.projectSiteDao().insertProject(
                ProjectSiteEntity(
                    siteCode = "PRJ-102",
                    name = "DLF Camellias Bespoke Suite",
                    clientName = "Mrs. Meera Kapoor",
                    clientPhone = "9820118834",
                    address = "Golf Course Road, Gurugram",
                    category = "Bespoke Carpentry",
                    latitude = 28.4426,
                    longitude = 77.0958,
                    geofenceRadiusMeters = 300.0,
                    budgetInr = 1940000.0,
                    progressPercent = 45,
                    status = "Active",
                    heroImageKey = "carpentry",
                    notes = "Full-height teak & white oak walk-in wardrobes with brass inlay.",
                    createdAtMillis = now - 86_400_000L * 9
                )
            )

            val site3Id = database.projectSiteDao().insertProject(
                ProjectSiteEntity(
                    siteCode = "PRJ-103",
                    name = "South Ex Noir Kitchen",
                    clientName = "Dr. Rohan Sethi",
                    clientPhone = "9910077211",
                    address = "South Extension Part II, New Delhi",
                    category = "Modular Kitchen",
                    latitude = 28.5672,
                    longitude = 77.2236,
                    geofenceRadiusMeters = 250.0,
                    budgetInr = 1280000.0,
                    progressPercent = 85,
                    status = "Active",
                    heroImageKey = "kitchen",
                    notes = "Matte obsidian lacquered cabinetry with Calacatta gold waterfall counter.",
                    createdAtMillis = now - 86_400_000L * 5
                )
            )

            val worker1Id = database.workerDao().insertWorker(
                WorkerEntity(
                    workerCode = "NID-W001",
                    fullName = "Naim",
                    phone = "9650198120",
                    googleEmail = "naimkhan96501981@gmail.com",
                    tradeRole = "Master Interior & Carpenter",
                    dailyWageInr = 1400.0,
                    hourlyRateInr = 175.0,
                    assignedSiteId = site1Id,
                    assignedSiteName = "Vasant Vihar Penthouse",
                    assignedWorkDetails = "Fluted walnut living room wall paneling & bespoke carpentry",
                    photoUri = null,
                    faceRegistered = false,
                    faceSignature = null,
                    faceConsentGranted = false,
                    faceConsentTimestampMillis = null,
                    isActive = true,
                    createdAtMillis = now - 86_400_000L * 15,
                    passwordSalt = "",
                    passwordHash = "",
                    smsVerified = false,
                    adminVerified = false,
                    faceLockEnabled = false,
                    verificationStatus = "PENDING_OTP",
                    verificationNote = "Awaiting real SMS OTP & Face Lock verification"
                )
            )

            database.carpentryTaskDao().insertTask(
                CarpentryTaskEntity(
                    projectId = site1Id,
                    projectName = "Vasant Vihar Penthouse",
                    title = "Living Room Fluted Walnut Wall & Brass Strip",
                    unitType = "Wall Paneling",
                    assignedWorkerId = worker1Id,
                    assignedWorkerName = "Naim",
                    materialSpec = "19mm BWR Marine Ply + Natural Walnut Veneer",
                    dimensions = "18 ft x 10.5 ft",
                    status = "In Progress",
                    completionPercent = 72,
                    woodSheetsUsed = 14,
                    dueDateLabel = "18 Dec 2026",
                    updatedAtMillis = now - 3_600_000L * 4
                )
            )

            database.carpentryTaskDao().insertTask(
                CarpentryTaskEntity(
                    projectId = site2Id,
                    projectName = "DLF Camellias Bespoke Suite",
                    title = "Master Walk-In Wardrobe & LED Profiles",
                    unitType = "Wardrobe",
                    assignedWorkerId = worker1Id,
                    assignedWorkerName = "Naim",
                    materialSpec = "HDHMR 18mm + White Oak Veneer + Hettich Soft-Close",
                    dimensions = "14 ft x 9 ft",
                    status = "In Progress",
                    completionPercent = 50,
                    woodSheetsUsed = 19,
                    dueDateLabel = "24 Dec 2026",
                    updatedAtMillis = now - 3_600_000L * 2
                )
            )

            database.materialInventoryDao().insertItem(
                MaterialInventoryEntity(
                    itemCode = "MAT-01",
                    name = "Century 19mm BWR Marine Plywood",
                    category = "Plywood & Timber",
                    unit = "Sheets",
                    quantityInStock = 48.0,
                    minReorderLevel = 15.0,
                    unitCostInr = 2950.0,
                    supplierName = "Kirti Nagar Timber Mart",
                    lastUpdatedMillis = now
                )
            )

            database.materialInventoryDao().insertItem(
                MaterialInventoryEntity(
                    itemCode = "MAT-02",
                    name = "American Walnut Natural Veneer",
                    category = "Laminate & Veneer",
                    unit = "Sheets",
                    quantityInStock = 12.0,
                    minReorderLevel = 15.0,
                    unitCostInr = 4600.0,
                    supplierName = "Royal Veneers Delhi",
                    lastUpdatedMillis = now
                )
            )

            database.materialInventoryDao().insertItem(
                MaterialInventoryEntity(
                    itemCode = "MAT-03",
                    name = "Hettich Soft-Close Concealed Hinges",
                    category = "Hardware & Hinges",
                    unit = "Pairs",
                    quantityInStock = 85.0,
                    minReorderLevel = 25.0,
                    unitCostInr = 420.0,
                    supplierName = "Apex Architectural Hardware",
                    lastUpdatedMillis = now
                )
            )

            database.customerQuotationDao().insertQuotation(
                CustomerQuotationEntity(
                    quoteNumber = "QT-2026-108",
                    customerName = "Mr. Vikramaditya Oberoi",
                    customerPhone = "9811990044",
                    projectTitle = "Jor Bagh Residence Drawing & Dining",
                    siteAddress = "Block 12, Jor Bagh, New Delhi",
                    designScope = "3D Architectural Layout, Ceiling & Cove Lighting",
                    carpentryScope = "Custom Teak Bar Unit, Crockery Cabinet & Wall Louvers",
                    materialCostInr = 680000.0,
                    labourCostInr = 240000.0,
                    designFeeInr = 125000.0,
                    discountInr = 25000.0,
                    totalAmountInr = 1020000.0,
                    status = "Sent",
                    createdAtMillis = now - 86_400_000L * 2
                )
            )

            database.businessFinanceDao().insertEntry(
                BusinessFinanceEntity(
                    projectId = site1Id,
                    projectName = "Vasant Vihar Penthouse",
                    entryType = "CLIENT_PAYMENT",
                    category = "Milestone Advance",
                    description = "Second milestone tranche received via RTGS",
                    amountInr = 950000.0,
                    recordedAtMillis = now - 86_400_000L * 3
                )
            )

            database.businessFinanceDao().insertEntry(
                BusinessFinanceEntity(
                    projectId = site1Id,
                    projectName = "Vasant Vihar Penthouse",
                    entryType = "EXPENSE",
                    category = "Material Purchase",
                    description = "Walnut veneer, marine ply & brass inlays",
                    amountInr = 315000.0,
                    recordedAtMillis = now - 86_400_000L * 2
                )
            )

            database.businessFinanceDao().insertEntry(
                BusinessFinanceEntity(
                    projectId = site2Id,
                    projectName = "DLF Camellias Bespoke Suite",
                    entryType = "CLIENT_PAYMENT",
                    category = "Booking Advance",
                    description = "Initial carpentry & design retainer",
                    amountInr = 600000.0,
                    recordedAtMillis = now - 86_400_000L * 6
                )
            )
        }
    }
}
