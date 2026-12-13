package com.example.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.biometric.FaceDialogMode
import com.example.biometric.FaceVerificationDialog
import com.example.data.local.WorkerEntity
import com.example.data.security.SecurityUtils
import com.example.localization.AppLanguage
import com.example.ui.components.LuxuryTopAppBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.*

private enum class LabourCardMode { LOGIN, REGISTER, FORGOT }

@Composable
fun LabourPortalCard(
    modifier: Modifier = Modifier,
    expanded: Boolean,
    workers: List<WorkerEntity>,
    isBusy: Boolean,
    otpCooldownSeconds: Int,
    otpSentPhone: String?,
    onToggleExpand: () -> Unit,
    onSendSmsOtp: (phone: String, purpose: String) -> Unit,
    onRegisterWithOtp: (fullName: String, phone: String, password: String, tradeRole: String, otpCode: String) -> Unit,
    onPasswordLogin: (phone: String, password: String) -> Unit,
    onFaceLockLogin: (phone: String) -> Unit,
    onResetPasswordWithOtp: (phone: String, otpCode: String, newPassword: String, onDone: () -> Unit) -> Unit,
    onClearError: () -> Unit
) {
    val strings = LocalAppStrings.current
    var mode by remember { mutableStateOf(LabourCardMode.LOGIN) }

    // Login state
    var loginPhone by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var loginPassVisible by remember { mutableStateOf(false) }

    // Register state
    var regName by remember { mutableStateOf("") }
    var regPhone by remember { mutableStateOf("") }
    var regTrade by remember { mutableStateOf("Carpenter") }
    var regPass by remember { mutableStateOf("") }
    var regConfirmPass by remember { mutableStateOf("") }
    var regOtp by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    // Forgot password state
    var forgotPhone by remember { mutableStateOf("") }
    var forgotOtp by remember { mutableStateOf("") }
    var forgotNewPass by remember { mutableStateOf("") }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .testTag("worker_portal_card")
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Engineering, contentDescription = null, tint = TravertineBeige)
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.workerPortalTitle, style = MaterialTheme.typography.titleLarge)
                    Text(strings.workerPortalDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Expand labour portal"
                )
            }

            if (!expanded) {
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onToggleExpand,
                    border = BorderStroke(1.2.dp, ChampagneGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_worker_login_button")
                ) {
                    Text(strings.signInWorker, color = ChampagneGold, fontWeight = FontWeight.Bold)
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            LabourCardMode.LOGIN to strings.labourLoginTab,
                            LabourCardMode.REGISTER to strings.labourRegisterTab,
                            LabourCardMode.FORGOT to strings.labourForgotTab
                        ).forEach { (tabMode, label) ->
                            FilterChip(
                                selected = mode == tabMode,
                                onClick = {
                                    mode = tabMode
                                    localError = null
                                    onClearError()
                                },
                                label = { Text(label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("labour_mode_${tabMode.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = strings.workerSignInHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!localError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CrimsonAlertBg,
                            border = BorderStroke(1.dp, CrimsonAlert),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(localError!!, color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(10.dp))
                        }
                    }

                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ChampagneGold)
                    }

                    when (mode) {
                        LabourCardMode.LOGIN -> {
                            if (workers.any { it.isActive }) {
                                workers.filter { it.isActive }.take(3).forEach { w ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                loginPhone = w.phone
                                                localError = null
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${w.fullName} (${w.workerCode})", style = MaterialTheme.typography.labelLarge)
                                                Text(
                                                    "${w.phone} • ${w.verificationStatus}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (w.isFullyVerified()) VerifiedEmerald else ChampagneGold
                                                )
                                            }
                                            Icon(Icons.Default.ArrowForward, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = loginPhone,
                                onValueChange = { loginPhone = it; localError = null },
                                label = { Text(strings.workerPhoneDigits) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth().testTag("worker_phone_input")
                            )
                            OutlinedTextField(
                                value = loginPassword,
                                onValueChange = { loginPassword = it; localError = null },
                                label = { Text(strings.password) },
                                singleLine = true,
                                visualTransformation = if (loginPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { loginPassVisible = !loginPassVisible }) {
                                        Icon(
                                            if (loginPassVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "Toggle password visibility"
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("labour_login_password_input")
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(
                                    onClick = {
                                        forgotPhone = loginPhone
                                        mode = LabourCardMode.FORGOT
                                        localError = null
                                        onClearError()
                                    },
                                    modifier = Modifier.testTag("labour_forgot_link")
                                ) {
                                    Text(strings.forgotPassword, color = ChampagneGold)
                                }
                            }
                            Button(
                                onClick = { onPasswordLogin(loginPhone, loginPassword) },
                                enabled = !isBusy && loginPhone.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("worker_submit_login_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = TravertineBeige, contentColor = ObsidianBlack)
                            ) {
                                Text(strings.login, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onFaceLockLogin(loginPhone) },
                                enabled = !isBusy && loginPhone.isNotBlank(),
                                border = BorderStroke(1.2.dp, ChampagneGold),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("labour_face_lock_login_button")
                            ) {
                                Icon(Icons.Default.Face, contentDescription = null, tint = ChampagneGold)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.unlockWithFaceLock, color = ChampagneGold, fontWeight = FontWeight.Bold)
                            }
                        }

                        LabourCardMode.REGISTER -> {
                            OutlinedTextField(
                                value = regName,
                                onValueChange = { regName = it; localError = null },
                                label = { Text(strings.labourFullName) },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth().testTag("labour_reg_name_input")
                            )
                            OutlinedTextField(
                                value = regPhone,
                                onValueChange = { regPhone = it; localError = null },
                                label = { Text(strings.labourMobileLabel) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                leadingIcon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth().testTag("labour_reg_phone_input")
                            )
                            OutlinedTextField(
                                value = regTrade,
                                onValueChange = { regTrade = it },
                                label = { Text(strings.labourTradeRole) },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Default.Handyman, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth().testTag("labour_reg_trade_input")
                            )
                            OutlinedTextField(
                                value = regPass,
                                onValueChange = { regPass = it; localError = null },
                                label = { Text("${strings.password} (min 6 chars)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth().testTag("labour_reg_password_input")
                            )
                            OutlinedTextField(
                                value = regConfirmPass,
                                onValueChange = { regConfirmPass = it; localError = null },
                                label = { Text(strings.confirmPassword) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                leadingIcon = { Icon(Icons.Default.LockReset, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth().testTag("labour_reg_confirm_input")
                            )

                            val normRegPhone = SecurityUtils.normalizeMobileNumber(regPhone)
                            val otpRequestedForReg = otpSentPhone != null && otpSentPhone == normRegPhone

                            OutlinedButton(
                                onClick = {
                                    when {
                                        regName.trim().length < 2 -> localError = "Enter your full name."
                                        !SecurityUtils.isValidMobileNumber(regPhone) -> localError = "Enter a valid 10-digit mobile number."
                                        regPass.length < 6 -> localError = "Password must be at least 6 characters."
                                        regPass != regConfirmPass -> localError = "Passwords do not match."
                                        else -> {
                                            localError = null
                                            onSendSmsOtp(regPhone, "REGISTER")
                                        }
                                    }
                                },
                                enabled = !isBusy && otpCooldownSeconds == 0,
                                border = BorderStroke(1.2.dp, ChampagneGold),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("labour_reg_send_otp_button")
                            ) {
                                Icon(Icons.Default.Sms, contentDescription = null, tint = ChampagneGold)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        otpCooldownSeconds > 0 -> "${strings.resendSmsOtp} (${otpCooldownSeconds}s)"
                                        otpRequestedForReg -> strings.resendSmsOtp
                                        else -> strings.sendSmsOtp
                                    },
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedTextField(
                                value = regOtp,
                                onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) regOtp = it },
                                label = { Text(strings.enterOtpCode) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                leadingIcon = { Icon(Icons.Default.Pin, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth().testTag("labour_reg_otp_input")
                            )
                            Button(
                                onClick = {
                                    when {
                                        regPass != regConfirmPass -> localError = "Passwords do not match."
                                        else -> {
                                            localError = null
                                            onRegisterWithOtp(regName, regPhone, regPass, regTrade, regOtp)
                                        }
                                    }
                                },
                                enabled = !isBusy && regOtp.length == 6,
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("labour_reg_submit_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                            ) {
                                Text(strings.verifyAndRegister, fontWeight = FontWeight.Bold)
                            }
                        }

                        LabourCardMode.FORGOT -> {
                            OutlinedTextField(
                                value = forgotPhone,
                                onValueChange = { forgotPhone = it; localError = null },
                                label = { Text(strings.workerPhoneDigits) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth().testTag("labour_forgot_phone_input")
                            )
                            val normForgot = SecurityUtils.normalizeMobileNumber(forgotPhone)
                            val otpSentForForgot = otpSentPhone != null && otpSentPhone == normForgot
                            OutlinedButton(
                                onClick = { onSendSmsOtp(forgotPhone, "FORGOT_PASSWORD") },
                                enabled = !isBusy && otpCooldownSeconds == 0 && forgotPhone.isNotBlank(),
                                border = BorderStroke(1.2.dp, ChampagneGold),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("labour_forgot_send_otp_button")
                            ) {
                                Icon(Icons.Default.Sms, contentDescription = null, tint = ChampagneGold)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        otpCooldownSeconds > 0 -> "${strings.resendSmsOtp} (${otpCooldownSeconds}s)"
                                        otpSentForForgot -> strings.resendSmsOtp
                                        else -> strings.sendSmsOtp
                                    },
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedTextField(
                                value = forgotOtp,
                                onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) forgotOtp = it },
                                label = { Text(strings.enterOtpCode) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth().testTag("labour_forgot_otp_input")
                            )
                            OutlinedTextField(
                                value = forgotNewPass,
                                onValueChange = { forgotNewPass = it },
                                label = { Text("New Password (min 6 chars)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth().testTag("labour_forgot_new_password_input")
                            )
                            Button(
                                onClick = {
                                    onResetPasswordWithOtp(forgotPhone, forgotOtp, forgotNewPass) {
                                        loginPhone = forgotPhone
                                        forgotOtp = ""
                                        forgotNewPass = ""
                                        mode = LabourCardMode.LOGIN
                                    }
                                },
                                enabled = !isBusy && forgotOtp.length == 6 && forgotNewPass.length >= 6,
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("labour_forgot_submit_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                            ) {
                                Text(strings.resetPassword, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LabourVerificationGateScreen(
    worker: WorkerEntity?,
    language: AppLanguage,
    isBusy: Boolean,
    otpCooldownSeconds: Int,
    authError: String?,
    statusBanner: String?,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onSendSmsOtp: (String) -> Unit,
    onVerifySmsOtp: (String, String) -> Unit,
    onSetPassword: (Long, String) -> Unit,
    onEnrollFace: (Long, String) -> Unit,
    onUnlockWithFaceLock: (Long) -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    var otpInput by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var showConsentDialog by remember { mutableStateOf(false) }
    var showEnrollScanner by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            LuxuryTopAppBar(
                title = worker?.fullName ?: "Labour Verification",
                subtitle = "${worker?.workerCode ?: ""} • ${worker?.phone ?: ""}",
                language = language,
                onToggleLanguage = onToggleLanguage,
                onToggleTheme = onToggleTheme,
                onSignOut = onSignOut
            )
        }
    ) { innerPadding ->
        if (worker == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ChampagneGold)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(strings.verificationGateTitle, style = MaterialTheme.typography.headlineSmall, color = ChampagneGold)
                Text(strings.verificationGateSubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                StatusPill(
                    label = "Status: ${worker.verificationStatus}",
                    textColor = when (worker.verificationStatus) {
                        "VERIFIED" -> VerifiedEmerald
                        "REJECTED" -> CrimsonAlert
                        else -> WarningAmber
                    },
                    backgroundColor = when (worker.verificationStatus) {
                        "VERIFIED" -> VerifiedEmeraldBg
                        "REJECTED" -> CrimsonAlertBg
                        else -> WarningAmberBg
                    }
                )

                if (!statusBanner.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = SoftGoldTint, border = BorderStroke(1.dp, ChampagneGold), modifier = Modifier.fillMaxWidth()) {
                        Text(statusBanner, style = MaterialTheme.typography.bodyMedium, color = BrightGold, modifier = Modifier.padding(12.dp))
                    }
                }
                if (!authError.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = CrimsonAlertBg, border = BorderStroke(1.dp, CrimsonAlert), modifier = Modifier.fillMaxWidth()) {
                        Text(authError, style = MaterialTheme.typography.bodyMedium, color = CrimsonAlert, modifier = Modifier.padding(12.dp))
                    }
                }
                if (isBusy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ChampagneGold)
                }

                // Step 1: Mobile SMS OTP
                GateStepCard(title = strings.stepSmsOtpTitle, completed = worker.smsVerified) {
                    if (worker.smsVerified) {
                        Text("Mobile ${worker.phone} verified via real SMS OTP.", style = MaterialTheme.typography.bodyMedium, color = VerifiedEmerald)
                    } else {
                        Text("Verify mobile ${worker.phone} using a real SMS OTP before registering Face Lock.", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onSendSmsOtp(worker.phone) },
                            enabled = !isBusy && otpCooldownSeconds == 0,
                            border = BorderStroke(1.dp, ChampagneGold),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("gate_send_otp_button")
                        ) {
                            Text(
                                if (otpCooldownSeconds > 0) "${strings.resendSmsOtp} (${otpCooldownSeconds}s)" else strings.sendSmsOtp,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = otpInput,
                            onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) otpInput = it },
                            label = { Text(strings.enterOtpCode) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("gate_otp_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onVerifySmsOtp(worker.phone, otpInput) },
                            enabled = !isBusy && otpInput.length == 6,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("gate_verify_otp_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                        ) {
                            Text(strings.verifyOtp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (worker.smsVerified && worker.passwordHash.isBlank()) {
                    GateStepCard(title = "Account Password Setup", completed = false) {
                        Text("Set a password to pair with Face Lock for your labour account.", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { newPassword = it },
                            label = { Text("Password (min 6 chars)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("gate_password_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onSetPassword(worker.id, newPassword) },
                            enabled = newPassword.length >= 6,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("gate_set_password_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                        ) {
                            Text("Save Password", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Step 2: Unique Face Lock
                GateStepCard(title = strings.stepFaceLockTitle, completed = worker.faceRegistered && worker.faceLockEnabled) {
                    if (worker.faceRegistered && worker.faceLockEnabled) {
                        Text("Unique facial signature enrolled & Face Lock enabled.", style = MaterialTheme.typography.bodyMedium, color = VerifiedEmerald)
                    } else {
                        Text("Front-camera liveness verification creates a unique Face Lock identity (duplicate faces across accounts are blocked).", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { showConsentDialog = true },
                            enabled = worker.smsVerified,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("gate_enroll_face_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                        ) {
                            Icon(Icons.Default.Face, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.registerFace, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Step 3: Admin Approval
                GateStepCard(title = strings.stepAdminApproveTitle, completed = worker.adminVerified && worker.isActive) {
                    Text(
                        text = when {
                            !worker.isActive -> "Your labour account is deactivated. Contact Naim Contractor."
                            worker.verificationStatus == "REJECTED" -> "Verification Rejected: ${worker.verificationNote}"
                            worker.adminVerified -> "Approved by Naim Contractor & Admin."
                            else -> "Waiting for Contractor / Admin verification in the Admin Portal."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (worker.adminVerified && worker.isActive) VerifiedEmerald else MaterialTheme.colorScheme.onSurface
                    )
                }

                if (worker.isFullyVerified()) {
                    Button(
                        onClick = { onUnlockWithFaceLock(worker.id) },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("gate_enter_portal_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald, contentColor = Color.White)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.enterVerifiedPortal, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onSignOut,
                    border = BorderStroke(1.dp, CrimsonAlert),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("gate_secure_logout_button")
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null, tint = CrimsonAlert)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.secureLogout, color = CrimsonAlert, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showConsentDialog && worker != null) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            title = { Text(strings.biometricConsentTitle, color = ChampagneGold) },
            text = { Text(strings.biometricConsentBody, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = {
                        showConsentDialog = false
                        showEnrollScanner = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                ) {
                    Text(strings.acceptConsent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) { Text(strings.declineConsent) }
            }
        )
    }

    if (showEnrollScanner && worker != null) {
        FaceVerificationDialog(
            mode = FaceDialogMode.ENROLL,
            enrolledSignature = worker.faceSignature,
            workerName = worker.fullName,
            onDismiss = { showEnrollScanner = false },
            onCompleted = { sig, _, _ ->
                showEnrollScanner = false
                onEnrollFace(worker.id, sig)
            }
        )
    }
}

@Composable
fun WorkerFaceLockChallengeScreen(
    worker: WorkerEntity,
    onUnlocked: (Long) -> Unit,
    onCancel: () -> Unit
) {
    FaceVerificationDialog(
        mode = FaceDialogMode.FACE_LOCK_LOGIN,
        enrolledSignature = worker.faceSignature,
        workerName = "${worker.fullName} (${worker.phone})",
        onDismiss = onCancel,
        onCompleted = { _, _, _ ->
            onUnlocked(worker.id)
        }
    )
}

@Composable
private fun GateStepCard(
    title: String,
    completed: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (completed) VerifiedEmerald.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Icon(
                    imageVector = if (completed) Icons.Default.CheckCircle else Icons.Default.Pending,
                    contentDescription = null,
                    tint = if (completed) VerifiedEmerald else WarningAmber
                )
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}
