package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.NaimDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.NaimBusinessRepository
import com.example.ui.AppSessionState
import com.example.ui.NaimAppViewModel
import com.example.ui.auth.ContractorOtpChallengeScreen
import com.example.ui.auth.ForcePasswordChangeScreen
import com.example.ui.auth.LabourVerificationGateScreen
import com.example.ui.auth.PortalHomeScreen
import com.example.ui.auth.WorkerFaceLockChallengeScreen
import com.example.ui.components.LuxurySplashScreen
import com.example.ui.contractor.ContractorDashboardScreen
import com.example.ui.theme.NaimLuxuryTheme
import com.example.ui.worker.WorkerDashboardScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NaimAppRoot()
        }
    }
}

@Composable
fun NaimAppRoot() {
    val viewModel: NaimAppViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = NaimDatabase.getInstance(app)
                val repo = NaimBusinessRepository(db)
                val prefs = UserPreferencesRepository(app)
                NaimAppViewModel(repo, prefs)
            }
        }
    )

    val language by viewModel.language.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val otpCooldownSeconds by viewModel.otpCooldownSeconds.collectAsStateWithLifecycle()
    val otpSentPhone by viewModel.otpSentPhone.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val workers by viewModel.workers.collectAsStateWithLifecycle()
    val contractorConfig by viewModel.contractorConfig.collectAsStateWithLifecycle()

    NaimLuxuryTheme(darkTheme = isDarkTheme, language = language) {
        when (val state = session) {
            AppSessionState.Splash -> {
                LuxurySplashScreen(onFinished = viewModel::finishSplash)
            }

            AppSessionState.PortalHome -> {
                PortalHomeScreen(
                    language = language,
                    workers = workers,
                    contractorConfig = contractorConfig,
                    isBusy = isBusy,
                    otpCooldownSeconds = otpCooldownSeconds,
                    otpSentPhone = otpSentPhone,
                    authError = authError,
                    statusBanner = statusBanner,
                    onToggleLanguage = viewModel::toggleLanguage,
                    onToggleTheme = viewModel::toggleTheme,
                    onContractorLogin = viewModel::loginContractor,
                    onRecoverAccount = viewModel::recoverContractorAccount,
                    onSendLabourOtp = viewModel::sendLabourSmsOtp,
                    onRegisterLabourWithOtp = viewModel::completeLabourRegistration,
                    onLabourPasswordLogin = viewModel::loginLabourWithPassword,
                    onLabourFaceLockLogin = viewModel::startFaceLockLogin,
                    onResetLabourPasswordWithOtp = viewModel::resetLabourPasswordWithOtp,
                    onClearError = viewModel::clearAuthError
                )
            }

            is AppSessionState.ContractorForcePasswordChange -> {
                BackHandler { viewModel.signOut() }
                ForcePasswordChangeScreen(
                    authError = authError,
                    onUpdatePassword = viewModel::completeForcePasswordChange,
                    onCancel = viewModel::signOut
                )
            }

            is AppSessionState.ContractorOtpChallenge -> {
                BackHandler { viewModel.signOut() }
                ContractorOtpChallengeScreen(
                    expectedOtp = state.expectedOtp,
                    authError = authError,
                    onVerifyOtp = viewModel::verifyContractorOtp,
                    onCancel = viewModel::signOut
                )
            }

            is AppSessionState.ContractorDashboard -> {
                BackHandler { viewModel.signOut() }
                ContractorDashboardScreen(
                    username = state.username,
                    viewModel = viewModel,
                    language = language,
                    onToggleLanguage = viewModel::toggleLanguage,
                    onToggleTheme = viewModel::toggleTheme,
                    onSignOut = viewModel::signOut
                )
            }

            is AppSessionState.WorkerVerificationGate -> {
                BackHandler { viewModel.signOut() }
                val gatedWorker by viewModel.observeWorker(state.workerId).collectAsStateWithLifecycle(initialValue = null)
                LabourVerificationGateScreen(
                    worker = gatedWorker,
                    language = language,
                    isBusy = isBusy,
                    otpCooldownSeconds = otpCooldownSeconds,
                    authError = authError,
                    statusBanner = statusBanner,
                    onToggleLanguage = viewModel::toggleLanguage,
                    onToggleTheme = viewModel::toggleTheme,
                    onSendSmsOtp = { phone -> viewModel.sendLabourSmsOtp(phone, "VERIFY_MOBILE") },
                    onVerifySmsOtp = viewModel::verifyGateWorkerOtp,
                    onSetPassword = viewModel::setGateWorkerPassword,
                    onEnrollFace = viewModel::enrollWorkerFace,
                    onUnlockWithFaceLock = { id -> viewModel.startFaceLockLogin(gatedWorker?.phone.orEmpty()) },
                    onSignOut = viewModel::signOut
                )
            }

            is AppSessionState.WorkerFaceLockChallenge -> {
                BackHandler { viewModel.signOut() }
                WorkerFaceLockChallengeScreen(
                    worker = state.worker,
                    onUnlocked = viewModel::completeFaceLockUnlock,
                    onCancel = viewModel::signOut
                )
            }

            is AppSessionState.WorkerDashboard -> {
                BackHandler { viewModel.signOut() }
                WorkerDashboardScreen(
                    workerId = state.workerId,
                    viewModel = viewModel,
                    language = language,
                    onToggleLanguage = viewModel::toggleLanguage,
                    onToggleTheme = viewModel::toggleTheme,
                    onSignOut = viewModel::signOut
                )
            }
        }
    }
}
