package com.example.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ContractorConfigEntity
import com.example.data.local.WorkerEntity
import com.example.localization.AppLanguage
import com.example.ui.components.LuxuryTopAppBar
import com.example.ui.theme.*

@Composable
fun PortalHomeScreen(
    language: AppLanguage,
    workers: List<WorkerEntity>,
    contractorConfig: ContractorConfigEntity?,
    isBusy: Boolean,
    otpCooldownSeconds: Int,
    otpSentPhone: String?,
    authError: String?,
    statusBanner: String?,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onContractorLogin: (String, String) -> Unit,
    onRecoverAccount: (String, String, String, () -> Unit) -> Unit,
    onSendLabourOtp: (String, String) -> Unit,
    onRegisterLabourWithOtp: (String, String, String, String, String) -> Unit,
    onLabourPasswordLogin: (String, String) -> Unit,
    onLabourFaceLockLogin: (String) -> Unit,
    onResetLabourPasswordWithOtp: (String, String, String, () -> Unit) -> Unit,
    onClearError: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showContractorForm by remember { mutableStateOf(false) }
    var showWorkerForm by remember { mutableStateOf(false) }
    var showRecoveryDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            LuxuryTopAppBar(
                title = strings.brandTitle,
                subtitle = strings.portalTagline,
                language = language,
                onToggleLanguage = onToggleLanguage,
                onToggleTheme = onToggleTheme
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWide = maxWidth >= 700.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(modifier = Modifier.widthIn(max = 900.dp)) {
                    // Luxury Architectural Hero Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, ChampagneGold.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_luxury_living_hero),
                            contentDescription = "Naim Luxury Interior Architecture",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.25f),
                                            ObsidianBlack.copy(alpha = 0.90f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(18.dp)
                        ) {
                            Text(
                                text = strings.brandTitle,
                                style = MaterialTheme.typography.headlineLarge,
                                color = ChampagneGold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.brandSubtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmIvory
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Offline Mode Transparency Pill
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WarningAmberBg,
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.localModeNotice,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (!statusBanner.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VerifiedEmeraldBg,
                            border = BorderStroke(1.dp, VerifiedEmerald),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusBanner,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VerifiedEmerald,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (!authError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CrimsonAlertBg,
                            border = BorderStroke(1.dp, CrimsonAlert),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = authError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrimsonAlert,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            ContractorLoginCard(
                                modifier = Modifier.weight(1f),
                                expanded = showContractorForm,
                                onToggleExpand = {
                                    onClearError()
                                    showContractorForm = !showContractorForm
                                },
                                contractorConfig = contractorConfig,
                                onLogin = onContractorLogin,
                                onForgotPassword = { showRecoveryDialog = true }
                            )
                            LabourPortalCard(
                                modifier = Modifier.weight(1f),
                                expanded = showWorkerForm,
                                workers = workers,
                                isBusy = isBusy,
                                otpCooldownSeconds = otpCooldownSeconds,
                                otpSentPhone = otpSentPhone,
                                onToggleExpand = {
                                    onClearError()
                                    showWorkerForm = !showWorkerForm
                                },
                                onSendSmsOtp = onSendLabourOtp,
                                onRegisterWithOtp = onRegisterLabourWithOtp,
                                onPasswordLogin = onLabourPasswordLogin,
                                onFaceLockLogin = onLabourFaceLockLogin,
                                onResetPasswordWithOtp = onResetLabourPasswordWithOtp,
                                onClearError = onClearError
                            )
                        }
                    } else {
                        ContractorLoginCard(
                            modifier = Modifier.fillMaxWidth(),
                            expanded = showContractorForm,
                            onToggleExpand = {
                                onClearError()
                                showContractorForm = !showContractorForm
                                if (showContractorForm) showWorkerForm = false
                            },
                            contractorConfig = contractorConfig,
                            onLogin = onContractorLogin,
                            onForgotPassword = { showRecoveryDialog = true }
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        LabourPortalCard(
                            modifier = Modifier.fillMaxWidth(),
                            expanded = showWorkerForm,
                            workers = workers,
                            isBusy = isBusy,
                            otpCooldownSeconds = otpCooldownSeconds,
                            otpSentPhone = otpSentPhone,
                            onToggleExpand = {
                                onClearError()
                                showWorkerForm = !showWorkerForm
                                if (showWorkerForm) showContractorForm = false
                            },
                            onSendSmsOtp = onSendLabourOtp,
                            onRegisterWithOtp = onRegisterLabourWithOtp,
                            onPasswordLogin = onLabourPasswordLogin,
                            onFaceLockLogin = onLabourFaceLockLogin,
                            onResetPasswordWithOtp = onResetLabourPasswordWithOtp,
                            onClearError = onClearError
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    if (showRecoveryDialog) {
        ContractorRecoveryDialog(
            securityQuestion = contractorConfig?.securityQuestion ?: "What is your workshop city?",
            onDismiss = { showRecoveryDialog = false },
            onRecover = { user, ans, newPass ->
                onRecoverAccount(user, ans, newPass) {
                    showRecoveryDialog = false
                }
            }
        )
    }
}

@Composable
private fun ContractorLoginCard(
    modifier: Modifier = Modifier,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    contractorConfig: ContractorConfigEntity?,
    onLogin: (String, String) -> Unit,
    onForgotPassword: () -> Unit
) {
    val strings = LocalAppStrings.current
    var username by remember { mutableStateOf("naim_admin") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, ChampagneGold)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .testTag("contractor_portal_card")
            ) {
                Surface(
                    shape = CircleShape,
                    color = SoftGoldTint,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = ChampagneGold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.contractorPortalTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = ChampagneGold
                    )
                    Text(
                        text = strings.contractorPortalDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Expand contractor login",
                    tint = ChampagneGold
                )
            }

            if (!expanded) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onToggleExpand,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_contractor_login_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChampagneGold,
                        contentColor = ObsidianBlack
                    )
                ) {
                    Text(strings.signInContractor, fontWeight = FontWeight.Bold)
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    if (contractorConfig?.mustChangePassword == true) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SoftGoldTint,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.firstTimeSetupHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrightGold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text(strings.username) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contractor_username_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(strings.password) },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle password visibility"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contractor_password_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onForgotPassword,
                            modifier = Modifier.testTag("forgot_password_button")
                        ) {
                            Text(strings.forgotPassword, color = ChampagneGold)
                        }
                    }
                    Button(
                        onClick = { onLogin(username, password) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("contractor_submit_login_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampagneGold,
                            contentColor = ObsidianBlack
                        )
                    ) {
                        Text(strings.login, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ForcePasswordChangeScreen(
    authError: String?,
    onUpdatePassword: (String, String) -> Unit,
    onCancel: () -> Unit
) {
    val strings = LocalAppStrings.current
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var securityAnswer by remember { mutableStateOf("Delhi") }
    var localError by remember { mutableStateOf<String?>(null) }

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 460.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ChampagneGold)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Icon(Icons.Default.VpnKey, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(strings.forcePasswordChangeTitle, style = MaterialTheme.typography.headlineMedium, color = ChampagneGold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(strings.forcePasswordChangeDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it; localError = null },
                        label = { Text(strings.newPassword) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("force_new_password_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; localError = null },
                        label = { Text(strings.confirmPassword) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("force_confirm_password_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = securityAnswer,
                        onValueChange = { securityAnswer = it },
                        label = { Text("Recovery Answer (Workshop City)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val err = localError ?: authError
                    if (!err.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(err, color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium)
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = {
                            when {
                                newPassword.length < 8 -> localError = "Password must be at least 8 characters."
                                newPassword != confirmPassword -> localError = "Passwords do not match."
                                else -> onUpdatePassword(newPassword, securityAnswer)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("force_password_submit_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                    ) {
                        Text(strings.updatePassword, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(strings.cancel)
                    }
                }
            }
        }
    }
}

@Composable
fun ContractorOtpChallengeScreen(
    expectedOtp: String,
    authError: String?,
    onVerifyOtp: (String) -> Unit,
    onCancel: () -> Unit
) {
    val strings = LocalAppStrings.current
    var otpInput by remember { mutableStateOf("") }

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 440.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ChampagneGold)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(strings.otpVerificationTitle, style = MaterialTheme.typography.headlineMedium, color = ChampagneGold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(strings.otpVerificationDesc, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SoftGoldTint,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Generated Security OTP: $expectedOtp",
                            style = MaterialTheme.typography.labelLarge,
                            color = BrightGold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = otpInput,
                        onValueChange = { if (it.length <= 6) otpInput = it },
                        label = { Text(strings.enterOtpCode) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("otp_code_input")
                    )
                    if (!authError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(authError, color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = { onVerifyOtp(otpInput) },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("verify_otp_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                    ) {
                        Text(strings.verifyOtp, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(strings.cancel)
                    }
                }
            }
        }
    }
}

@Composable
private fun ContractorRecoveryDialog(
    securityQuestion: String,
    onDismiss: () -> Unit,
    onRecover: (String, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var username by remember { mutableStateOf("naim_admin") }
    var answer by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.recoverAccountTitle, color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(securityQuestion, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(strings.username) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    label = { Text(strings.securityAnswer) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text(strings.newPassword) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onRecover(username, answer, newPassword) },
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
            ) {
                Text(strings.resetPassword)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
