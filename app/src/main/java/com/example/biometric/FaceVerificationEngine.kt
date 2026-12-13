package com.example.biometric

import android.graphics.PointF
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

data class FaceAnalysisSnapshot(
    val faceDetected: Boolean = false,
    val multipleFaces: Boolean = false,
    val faceCentered: Boolean = false,
    val livenessBlinkSeen: Boolean = false,
    val livenessHeadMoveSeen: Boolean = false,
    val livenessPassed: Boolean = false,
    val confidenceScore: Float = 0f,
    val extractedSignature: String? = null,
    val guidanceText: String = "Align your face inside the golden frame"
)

object FaceVerificationEngine {

    fun createDetectorOptions(): FaceDetectorOptions {
        return FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(0.22f)
            .enableTracking()
            .build()
    }

    /**
     * Builds a normalized, scale-invariant facial landmark signature from ML Kit landmarks
     * normalized by inter-ocular distance so camera distance variations do not break matching.
     */
    fun extractNormalizedSignature(face: Face): String? {
        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position ?: return null
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position ?: return null
        val nose = face.getLandmark(FaceLandmark.NOSE_BASE)?.position ?: return null
        val mouthLeft = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position ?: return null
        val mouthRight = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position ?: return null
        val mouthBottom = face.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position ?: return null

        val eyeDist = dist(leftEye, rightEye)
        if (eyeDist < 12f) return null

        val eyeMid = PointF((leftEye.x + rightEye.x) / 2f, (leftEye.y + rightEye.y) / 2f)
        val mouthMid = PointF((mouthLeft.x + mouthRight.x) / 2f, (mouthLeft.y + mouthRight.y) / 2f)

        val features = listOf(
            dist(eyeMid, nose) / eyeDist,
            dist(nose, mouthMid) / eyeDist,
            dist(mouthLeft, mouthRight) / eyeDist,
            dist(leftEye, mouthLeft) / eyeDist,
            dist(rightEye, mouthRight) / eyeDist,
            dist(nose, mouthBottom) / eyeDist,
            dist(eyeMid, mouthBottom) / eyeDist,
            (face.boundingBox.width().toFloat() / max(1, face.boundingBox.height()))
        )

        return features.joinToString(",") { "%.4f".format(it) }
    }

    fun compareSignatures(enrolled: String?, live: String?): Float {
        if (enrolled.isNullOrBlank() || live.isNullOrBlank()) return 0f
        val a = enrolled.split(",").mapNotNull { it.toFloatOrNull() }
        val b = live.split(",").mapNotNull { it.toFloatOrNull() }
        if (a.size != b.size || a.isEmpty()) return 0f

        var sumSqDiff = 0f
        for (i in a.indices) {
            val d = a[i] - b[i]
            sumSqDiff += d * d
        }
        val rmse = kotlin.math.sqrt(sumSqDiff / a.size)
        // Map RMSE (0.0 -> 1.0, 0.25 -> ~0.5) cleanly into confidence score
        return (1f - (rmse / 0.38f)).coerceIn(0f, 0.99f)
    }

    const val VERIFY_MATCH_THRESHOLD = 0.62f
    const val DUPLICATE_FACE_THRESHOLD = 0.82f

    fun findDuplicateFaceWorker(
        liveSignature: String?,
        allWorkers: List<com.example.data.local.WorkerEntity>,
        excludeWorkerId: Long? = null
    ): com.example.data.local.WorkerEntity? {
        if (liveSignature.isNullOrBlank()) return null
        return allWorkers.firstOrNull { candidate ->
            candidate.id != excludeWorkerId &&
                candidate.faceRegistered &&
                !candidate.faceSignature.isNullOrBlank() &&
                compareSignatures(candidate.faceSignature, liveSignature) >= DUPLICATE_FACE_THRESHOLD
        }
    }

    private fun dist(p1: PointF, p2: PointF): Float {
        return hypot(p1.x - p2.x, p1.y - p2.y)
    }

    fun isHeadPoseFrontFacing(face: Face): Boolean {
        return abs(face.headEulerAngleY) < 18f && abs(face.headEulerAngleZ) < 16f
    }
}
