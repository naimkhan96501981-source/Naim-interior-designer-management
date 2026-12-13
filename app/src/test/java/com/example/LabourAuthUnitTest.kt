package com.example

import com.example.biometric.FaceVerificationEngine
import com.example.data.local.WorkerEntity
import com.example.data.security.SecurityUtils
import org.junit.Assert.*
import org.junit.Test

class LabourAuthUnitTest {

    private fun sampleWorker(
        id: Long = 1L,
        code: String = "NID-W001",
        phone: String = "9650198120",
        smsVerified: Boolean = true,
        faceRegistered: Boolean = true,
        faceSignature: String? = "0.5200,0.4100,0.7800,0.9200,0.9100,0.5500,0.9600,0.7500",
        faceConsentGranted: Boolean = true,
        faceLockEnabled: Boolean = true,
        adminVerified: Boolean = true,
        verificationStatus: String = "VERIFIED",
        isActive: Boolean = true
    ) = WorkerEntity(
        id = id,
        workerCode = code,
        fullName = "Naim",
        phone = phone,
        googleEmail = "naim@naimlabour.in",
        tradeRole = "Carpenter",
        dailyWageInr = 1400.0,
        hourlyRateInr = 175.0,
        assignedSiteId = 1L,
        assignedSiteName = "Vasant Vihar",
        assignedWorkDetails = "Paneling",
        photoUri = null,
        faceRegistered = faceRegistered,
        faceSignature = faceSignature,
        faceConsentGranted = faceConsentGranted,
        faceConsentTimestampMillis = 1000L,
        isActive = isActive,
        createdAtMillis = 1000L,
        passwordSalt = "salt",
        passwordHash = "hash",
        smsVerified = smsVerified,
        adminVerified = adminVerified,
        faceLockEnabled = faceLockEnabled,
        verificationStatus = verificationStatus,
        verificationNote = ""
    )

    @Test
    fun `phone normalization enforces consistent unique keys across +91 and 10-digit formats`() {
        assertEquals("9650198120", SecurityUtils.normalizeMobileNumber("9650198120"))
        assertEquals("9650198120", SecurityUtils.normalizeMobileNumber("+91 96501 98120"))
        assertEquals("9650198120", SecurityUtils.normalizeMobileNumber("09650198120"))
        assertEquals("+919650198120", SecurityUtils.formatE164Phone("9650198120"))
        assertTrue(SecurityUtils.isValidMobileNumber("9650198120"))
        assertFalse(SecurityUtils.isValidMobileNumber("12345"))
    }

    @Test
    fun `duplicate face signature detection prevents registering same face on second worker`() {
        val worker1 = sampleWorker(id = 1L, code = "NID-W001")
        val nearIdenticalFace = "0.5220,0.4110,0.7790,0.9210,0.9090,0.5490,0.9610,0.7520"
        val distinctFace = "0.7800,0.6200,0.9500,0.7100,0.7200,0.4100,0.7400,0.9100"

        val dup = FaceVerificationEngine.findDuplicateFaceWorker(
            liveSignature = nearIdenticalFace,
            allWorkers = listOf(worker1),
            excludeWorkerId = 2L
        )
        assertNotNull(dup)
        assertEquals(1L, dup?.id)

        val selfExcluded = FaceVerificationEngine.findDuplicateFaceWorker(
            liveSignature = nearIdenticalFace,
            allWorkers = listOf(worker1),
            excludeWorkerId = 1L
        )
        assertNull(selfExcluded)

        val distinctMatch = FaceVerificationEngine.findDuplicateFaceWorker(
            liveSignature = distinctFace,
            allWorkers = listOf(worker1),
            excludeWorkerId = 2L
        )
        assertNull(distinctMatch)
    }

    @Test
    fun `only workers passing SMS OTP, Face Lock, and Admin approval are fully verified`() {
        assertTrue(sampleWorker().isFullyVerified())
        assertFalse(sampleWorker(smsVerified = false).isFullyVerified())
        assertFalse(sampleWorker(faceRegistered = false).isFullyVerified())
        assertFalse(sampleWorker(faceLockEnabled = false).isFullyVerified())
        assertFalse(sampleWorker(adminVerified = false, verificationStatus = "PENDING_ADMIN").isFullyVerified())
        assertFalse(sampleWorker(verificationStatus = "REJECTED").isFullyVerified())
        assertFalse(sampleWorker(isActive = false).isFullyVerified())
    }
}
