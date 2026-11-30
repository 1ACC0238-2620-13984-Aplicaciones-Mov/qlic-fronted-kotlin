package com.qlic.mobile

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.qlic.mobile.app.QlicRoot
import com.qlic.mobile.feature.account.AccountViewModel
import com.qlic.mobile.feature.alerts.presentation.AlertsViewModel
import com.qlic.mobile.feature.auth.presentation.AuthViewModel
import com.qlic.mobile.feature.auth.domain.AccountPermission
import com.qlic.mobile.feature.dashboard.presentation.DashboardViewModel
import com.qlic.mobile.feature.devices.presentation.DevicesViewModel
import com.qlic.mobile.feature.consumption.presentation.ConsumptionViewModel
import com.qlic.mobile.feature.sharing.presentation.SharingViewModel
import com.qlic.mobile.feature.reports.presentation.ReportsViewModel
import com.qlic.mobile.feature.tanks.presentation.TanksViewModel
import com.qlic.mobile.feature.subscriptions.presentation.SubscriptionViewModel
import com.qlic.mobile.feature.support.presentation.SupportViewModel

class MainActivity : AppCompatActivity() {
    private val app get() = application as QlicApplication

    private val authViewModel: AuthViewModel by viewModels {
        AuthViewModel.Factory(
            app.signInUseCase,
            app.signUpUseCase,
            app.switchAccountUseCase,
            app.sessionStore,
            app.authRepository::getTerms,
            app.authRepository::requestPasswordReset,
            app.authRepository::confirmPasswordReset,
        )
    }

    private val sessionModels: SessionViewModels by viewModels {
        QlicViewModelFactory { SessionViewModels(app) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QlicRoot(
                languageRepository = app.languageRepository,
                authViewModel = authViewModel,
                sessionModels = sessionModels,
                onSessionOpened = app::registerPushToken,
                onSessionClosed = app::unregisterPushToken,
            )
        }
    }
}

internal class SessionViewModels(private val app: QlicApplication) : ViewModel() {
    private var active: QlicSession? = null

    fun open(id: String, permission: AccountPermission): QlicSession {
        active?.takeIf { it.id == id }?.let { return it }
        closeSession()
        return QlicSession(id, app, permission).also { active = it }
    }

    fun closeSession() {
        active?.let {
            it.clear(clearCache = true)
        }
        active = null
    }

    override fun onCleared() {
        active?.clear()
    }
}

internal class QlicSession(
    val id: String,
    app: QlicApplication,
    private val permission: AccountPermission,
) {
    private val canConfigure = permission.canConfigure
    private val canHandleIncidents = permission.canHandleIncidents
    private val canManageSubscription = permission.canManageSubscription
    private val canManageMembers = permission.canManageMembers
    private val store = ViewModelStore()
    private val api = app.apiForSession(id)

    val dashboard by lazy { model {
        DashboardViewModel(
            deviceRepository = api.deviceRepository,
            alertRepository = api.alertRepository,
            subscriptionRepository = api.subscriptionRepository,
            monitoringRepository = api.monitoringRepository,
        )
    } }
    val devices by lazy { model {
        DevicesViewModel(api.deviceRepository, monitoringRepository = api.monitoringRepository, canWrite = canConfigure)
    } }
    val alerts by lazy { model { AlertsViewModel(api.alertRepository, canWrite = canHandleIncidents) } }
    val subscription by lazy { model { SubscriptionViewModel(api.subscriptionRepository, canWrite = canManageSubscription) } }
    val consumption by lazy { model { ConsumptionViewModel(api.consumptionRepository, canWrite = canConfigure) } }
    val support by lazy { model {
        SupportViewModel(
            repository = api.supportRepository,
            canWrite = canHandleIncidents,
            getDevices = { api.deviceRepository.getDevices() },
            getWaterPoints = { api.monitoringRepository.getWaterPoints() },
        )
    } }
    val sharing by lazy { model { SharingViewModel(api.sharingRepository, canManage = canManageMembers) } }
    val account by lazy { model { AccountViewModel(api.accounts) } }
    val reports by lazy { model { ReportsViewModel(api.reportsApi) } }
    val tanks by lazy { model {
        TanksViewModel(
            api = api.tanksApi,
            canWrite = canConfigure,
            locations = api.monitoringRepository::getLocations,
            devices = { api.deviceRepository.getDevices() },
        )
    } }

    fun clear(clearCache: Boolean = false) {
        store.clear()
        if (clearCache) api.monitoringRepository.clearCache()
    }

    private inline fun <reified T : ViewModel> model(noinline create: () -> T): T =
        ViewModelProvider.create(store, QlicViewModelFactory(create))[T::class]
}

private class QlicViewModelFactory<T : ViewModel>(
    private val create: () -> T,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <M : ViewModel> create(modelClass: Class<M>): M = create() as M
}
