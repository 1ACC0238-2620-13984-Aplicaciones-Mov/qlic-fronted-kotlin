package com.qlic.mobile.app

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qlic.mobile.SessionViewModels
import com.qlic.mobile.core.designsystem.QlicTheme
import com.qlic.mobile.core.localization.AppLanguage
import com.qlic.mobile.core.localization.LanguageRepository
import com.qlic.mobile.core.navigation.QlicNavHost
import com.qlic.mobile.feature.account.AccountUiState
import com.qlic.mobile.feature.account.AccountViewModel
import com.qlic.mobile.feature.alerts.presentation.AlertsViewModel
import com.qlic.mobile.feature.auth.domain.AccountPermission
import com.qlic.mobile.feature.auth.presentation.AuthScreen
import com.qlic.mobile.feature.auth.presentation.AccountSwitchDialog
import com.qlic.mobile.feature.auth.presentation.AuthViewModel
import com.qlic.mobile.feature.auth.presentation.AuthMode
import com.qlic.mobile.feature.auth.presentation.WelcomeScreen
import com.qlic.mobile.feature.dashboard.presentation.DashboardViewModel
import com.qlic.mobile.feature.devices.presentation.DevicesViewModel
import com.qlic.mobile.feature.consumption.presentation.ConsumptionViewModel
import com.qlic.mobile.feature.sharing.presentation.SharingViewModel
import com.qlic.mobile.feature.reports.presentation.ReportsViewModel
import com.qlic.mobile.feature.tanks.presentation.TanksViewModel
import com.qlic.mobile.feature.subscriptions.presentation.SubscriptionViewModel
import com.qlic.mobile.feature.support.presentation.SupportViewModel
import kotlinx.coroutines.launch

@Composable
internal fun QlicRoot(
    languageRepository: LanguageRepository,
    authViewModel: AuthViewModel,
    sessionModels: SessionViewModels,
    onSessionOpened: suspend () -> Unit = {},
    onSessionClosed: suspend () -> Unit = {},
) {
    val selectedLanguage by languageRepository.language.collectAsStateWithLifecycle(initialValue = null)
    val authState by authViewModel.state.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val activeLanguage = selectedLanguage ?: AppLanguage.English
    val changeLanguage: (AppLanguage) -> Unit = { language ->
        coroutineScope.launch { languageRepository.setLanguage(language) }
    }
    var showAuthForm by rememberSaveable { mutableStateOf(false) }
    val returnToWelcome: () -> Unit = {
        authViewModel.onModeChanged(AuthMode.SignIn)
        showAuthForm = false
    }

    LaunchedEffect(selectedLanguage) {
        selectedLanguage?.let { language ->
            val requestedLocales = LocaleListCompat.forLanguageTags(language.languageTag)
            if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != requestedLocales.toLanguageTags()) {
                AppCompatDelegate.setApplicationLocales(requestedLocales)
            }
        }
    }

    val sessionId = authState.sessionId
    LaunchedEffect(sessionId) {
        if (sessionId == null) sessionModels.closeSession()
        else {
            showAuthForm = false
            onSessionOpened()
        }
    }
    val showWelcome = sessionId == null && !showAuthForm
    val view = LocalView.current
    val window = (view.context as? Activity)?.window
    if (window != null && !view.isInEditMode) {
        SideEffect {
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !showWelcome
                isAppearanceLightNavigationBars = !showWelcome
            }
        }
    }
    BackHandler(enabled = sessionId == null && showAuthForm, onBack = returnToWelcome)

    if (sessionId != null) {
        key(sessionId) {
            val models = remember(sessionId) {
                sessionModels.open(sessionId, authState.permission)
            }
            QlicApp(
                selectedLanguage = activeLanguage,
                onLanguageSelected = changeLanguage,
                dashboardViewModel = models.dashboard,
                devicesViewModel = models.devices,
                alertsViewModel = models.alerts,
                subscriptionViewModel = models.subscription,
                consumptionViewModel = models.consumption,
                supportViewModel = models.support,
                sharingViewModel = models.sharing,
                accountState = AccountUiState(
                    fullName = authState.sessionFullName,
                    email = authState.sessionEmail,
                    accountId = authState.accountId,
                ),
                onSignOut = {
                    coroutineScope.launch { onSessionClosed() }
                    authViewModel.signOut()
                },
                accountViewModel = models.account,
                reportsViewModel = models.reports,
                tanksViewModel = models.tanks,
                canWrite = authState.permission.canConfigure,
                isOwner = authState.isOwner,
                requiresSignIn = authState.permission == AccountPermission.Unknown,
                onSwitchAccount = authViewModel::switchAccount,
            )
            if (authState.accountSwitch != null) {
                QlicTheme {
                    AccountSwitchDialog(
                        state = authState,
                        onDismiss = authViewModel::dismissAccountSwitch,
                        onSubmit = authViewModel::submit,
                    )
                }
            }
        }
    } else if (showAuthForm) {
        QlicTheme {
            AuthScreen(
                state = authState,
                onEmailChanged = authViewModel::onEmailChanged,
                onPasswordChanged = authViewModel::onPasswordChanged,
                onNameChanged = authViewModel::onNameChanged,
                onTermsChanged = authViewModel::onTermsChanged,
                onPasswordConfirmationChanged = authViewModel::onPasswordConfirmationChanged,
                onResetTokenChanged = authViewModel::onResetTokenChanged,
                onBeginPasswordReset = authViewModel::beginPasswordReset,
                onSubmit = authViewModel::submit,
                onModeChanged = authViewModel::onModeChanged,
                onShowTerms = authViewModel::showTerms,
                onDismissTerms = authViewModel::dismissTerms,
                selectedLanguage = activeLanguage,
                onLanguageSelected = changeLanguage,
                onBackToWelcome = returnToWelcome,
            )
        }
    } else {
        QlicTheme {
            WelcomeScreen(
                selectedLanguage = activeLanguage,
                onLanguageSelected = changeLanguage,
                onSignIn = {
                    authViewModel.onModeChanged(AuthMode.SignIn)
                    showAuthForm = true
                },
                onCreateAccount = {
                    authViewModel.onModeChanged(AuthMode.SignUp)
                    showAuthForm = true
                },
            )
        }
    }
}

@Composable
fun QlicApp(
    selectedLanguage: AppLanguage = AppLanguage.English,
    onLanguageSelected: (AppLanguage) -> Unit = {},
    dashboardViewModel: DashboardViewModel? = null,
    devicesViewModel: DevicesViewModel? = null,
    alertsViewModel: AlertsViewModel? = null,
    subscriptionViewModel: SubscriptionViewModel? = null,
    consumptionViewModel: ConsumptionViewModel? = null,
    supportViewModel: SupportViewModel? = null,
    sharingViewModel: SharingViewModel? = null,
    accountState: AccountUiState = AccountUiState("", "", ""),
    onSignOut: () -> Unit = {},
    accountViewModel: AccountViewModel? = null,
    reportsViewModel: ReportsViewModel? = null,
    tanksViewModel: TanksViewModel? = null,
    canWrite: Boolean = true,
    isOwner: Boolean = true,
    requiresSignIn: Boolean = false,
    onSwitchAccount: (String?, String?) -> Unit = { _, _ -> },
) {
    QlicTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            QlicNavHost(
                selectedLanguage = selectedLanguage,
                onLanguageSelected = onLanguageSelected,
                dashboardViewModel = dashboardViewModel,
                devicesViewModel = devicesViewModel,
                alertsViewModel = alertsViewModel,
                subscriptionViewModel = subscriptionViewModel,
                consumptionViewModel = consumptionViewModel,
                supportViewModel = supportViewModel,
                sharingViewModel = sharingViewModel,
                accountState = accountState,
                onSignOut = onSignOut,
                accountViewModel = accountViewModel,
                reportsViewModel = reportsViewModel,
                tanksViewModel = tanksViewModel,
                canWrite = canWrite,
                isOwner = isOwner,
                requiresSignIn = requiresSignIn,
                onSwitchAccount = onSwitchAccount,
            )
        }
    }
}
