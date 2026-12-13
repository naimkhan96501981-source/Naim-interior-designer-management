package com.example.biometric

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.VerifiedEmerald
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import java.util.concurrent.Executors
import kotlin.math.abs

enum class FaceDialogMode {
    ENROLL,
    FACE_LOCK_LOGIN,
    VERIFY_CHECK_IN,
    VERIFY_CHECK_OUT
}

@OptIn(ExperimentalGetImage::class)
@Composable
fun FaceVerificationDialog(
    mode: FaceDialogMode,
    enrolledSignature: String?,
    workerName: String,
    onDismiss: () -> Unit,
    onCompleted: (signature: String, confidence: Float, livenessPassed: Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var snapshot by remember { mutableStateOf(FaceAnalysisSnapshot()) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var eyesWereClosed by remember { mutableStateOf(false) }
    var blinkDetected by remember { mutableStateOf(false) }
    var headMoved by remember { mutableStateOf(false) }
    var latestSignature by remember { mutableStateOf<String?>(null) }
    var bestConfidence by remember { mutableFloatStateOf(0f) }

    val detector = remember { FaceDetection.getClient(FaceVerificationEngine.createDetectorOptions()) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            detector.close()
            analysisExecutor.shutdown()
        }
    }

    val ringColor by animateColorAsState(
        targetValue = when {
            snapshot.livenessPassed && (mode == FaceDialogMode.ENROLL || snapshot.confidenceScore >= 0.62f) -> VerifiedEmerald
            snapshot.faceDetected -> ChampagneGold
            else -> MaterialTheme.colorScheme.outline
        },
        label = "ringColor"
    )

    val titleText = when (mode) {
        FaceDialogMode.ENROLL -> "Face ID & Lock Enrollment"
        FaceDialogMode.FACE_LOCK_LOGIN -> "Face Lock Security Login"
        FaceDialogMode.VERIFY_CHECK_IN -> "Check-In Face & Liveness Verification"
        FaceDialogMode.VERIFY_CHECK_OUT -> "Check-Out Face & Liveness Verification"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = workerName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_face_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close face verification"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (!hasCameraPermission) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.CameraFront,
                                contentDescription = "Camera permission required",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Front camera access is required for live face verification and liveness check.",
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                                Text("Grant Camera Permission")
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(ObsidianBlack),
                        contentAlignment = Alignment.Center
                    ) {
                        if (cameraError == null) {
                            AndroidView(
                                factory = { ctx ->
                                    val previewView = PreviewView(ctx).apply {
                                        scaleType = PreviewView.ScaleType.FILL_CENTER
                                    }
                                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                                    providerFuture.addListener({
                                        try {
                                            val cameraProvider = providerFuture.get()
                                            val preview = Preview.Builder().build().also {
                                                it.surfaceProvider = previewView.surfaceProvider
                                            }
                                            val analysis = ImageAnalysis.Builder()
                                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                                .build()
                                                .also { imageAnalysis ->
                                                    imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                                        val mediaImage = imageProxy.image
                                                        if (mediaImage == null) {
                                                            imageProxy.close()
                                                            return@setAnalyzer
                                                        }
                                                        val inputImage = InputImage.fromMediaImage(
                                                            mediaImage,
                                                            imageProxy.imageInfo.rotationDegrees
                                                        )
                                                        detector.process(inputImage)
                                                            .addOnSuccessListener { faces ->
                                                                if (faces.isEmpty()) {
                                                                    snapshot = FaceAnalysisSnapshot(
                                                                        faceDetected = false,
                                                                        livenessBlinkSeen = blinkDetected,
                                                                        livenessHeadMoveSeen = headMoved,
                                                                        livenessPassed = blinkDetected || headMoved,
                                                                        guidanceText = "No face detected. Position your face in front of camera."
                                                                    )
                                                                } else if (faces.size > 1) {
                                                                    snapshot = snapshot.copy(
                                                                        faceDetected = true,
                                                                        multipleFaces = true,
                                                                        guidanceText = "Multiple faces detected. Only one worker at a time."
                                                                    )
                                                                } else {
                                                                    val face = faces.first()
                                                                    val leftOpen = face.leftEyeOpenProbability ?: 1f
                                                                    val rightOpen = face.rightEyeOpenProbability ?: 1f
                                                                    if (leftOpen < 0.35f && rightOpen < 0.35f) {
                                                                        eyesWereClosed = true
                                                                    } else if (eyesWereClosed && leftOpen > 0.65f && rightOpen > 0.65f) {
                                                                        blinkDetected = true
                                                                    }
                                                                    if (abs(face.headEulerAngleY) > 7f) {
                                                                        headMoved = true
                                                                    }
                                                                    val livenessOk = blinkDetected || headMoved
                                                                    val sig = FaceVerificationEngine.extractNormalizedSignature(face)
                                                                    if (sig != null && FaceVerificationEngine.isHeadPoseFrontFacing(face)) {
                                                                        latestSignature = sig
                                                                    }
                                                                    val conf = if (mode == FaceDialogMode.ENROLL) {
                                                                        if (sig != null) 0.98f else 0f
                                                                    } else {
                                                                        val score = FaceVerificationEngine.compareSignatures(enrolledSignature, sig ?: latestSignature)
                                                                        if (score > bestConfidence) bestConfidence = score
                                                                        maxOf(score, bestConfidence)
                                                                    }
                                                                    val msg = when {
                                                                        sig == null -> "Look straight at camera for facial landmarks"
                                                                        !livenessOk -> "Liveness check: Blink once or gently turn head"
                                                                        mode != FaceDialogMode.ENROLL && conf < 0.62f ->
                                                                            "Verifying identity (${(conf * 100).toInt()}%) — look straight"
                                                                        else -> "Verified! Ready to confirm (${(conf * 100).toInt()}%)"
                                                                    }
                                                                    snapshot = FaceAnalysisSnapshot(
                                                                        faceDetected = true,
                                                                        multipleFaces = false,
                                                                        faceCentered = sig != null,
                                                                        livenessBlinkSeen = blinkDetected,
                                                                        livenessHeadMoveSeen = headMoved,
                                                                        livenessPassed = livenessOk,
                                                                        confidenceScore = conf,
                                                                        extractedSignature = sig ?: latestSignature,
                                                                        guidanceText = msg
                                                                    )
                                                                }
                                                            }
                                                            .addOnCompleteListener {
                                                                imageProxy.close()
                                                            }
                                                    }
                                                }

                                            val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                                                CameraSelector.DEFAULT_FRONT_CAMERA
                                            } else {
                                                CameraSelector.DEFAULT_BACK_CAMERA
                                            }

                                            cameraProvider.unbindAll()
                                            cameraProvider.bindToLifecycle(
                                                lifecycleOwner,
                                                selector,
                                                preview,
                                                analysis
                                            )
                                        } catch (e: Exception) {
                                            cameraError = e.localizedMessage ?: "Front camera unavailable on this device."
                                        }
                                    }, ContextCompat.getMainExecutor(ctx))
                                    previewView
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Face,
                                    contentDescription = "Camera unavailable",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Camera initialization failed: $cameraError",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Luxury Circular Scanner Ring Overlay
                        Box(
                            modifier = Modifier
                                .size(220.dp)
                                .border(3.dp, ringColor, CircleShape)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Live Verification Telemetry Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusChip(
                            label = if (snapshot.faceCentered) "Face Locked" else "Scanning Face",
                            active = snapshot.faceCentered,
                            modifier = Modifier.weight(1f)
                        )
                        StatusChip(
                            label = if (snapshot.livenessPassed) "Liveness Passed" else "Blink / Turn",
                            active = snapshot.livenessPassed,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = snapshot.guidanceText,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    val canSubmit = latestSignature != null &&
                        snapshot.livenessPassed &&
                        !snapshot.multipleFaces &&
                        (mode == FaceDialogMode.ENROLL || bestConfidence >= 0.62f)

                    Button(
                        onClick = {
                            val sig = latestSignature ?: return@Button
                            onCompleted(sig, if (mode == FaceDialogMode.ENROLL) 0.99f else bestConfidence, true)
                        },
                        enabled = canSubmit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("confirm_face_verification_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampagneGold,
                            contentColor = ObsidianBlack
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (mode) {
                                FaceDialogMode.ENROLL -> "Save Registered Face Lock"
                                FaceDialogMode.FACE_LOCK_LOGIN -> "Unlock Labour Account"
                                FaceDialogMode.VERIFY_CHECK_IN -> "Confirm Verified Check-In"
                                FaceDialogMode.VERIFY_CHECK_OUT -> "Confirm Verified Check-Out"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (active) Color(0x262E9E68) else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (active) VerifiedEmerald else MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = if (active) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
