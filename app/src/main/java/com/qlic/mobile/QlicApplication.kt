package com.qlic.mobile

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.qlic.mobile.core.network.ApiClientFactory
import com.qlic.mobile.core.network.SessionSnapshot
import com.qlic.mobile.core.localization.DataStoreLanguageRepository
import com.qlic.mobile.core.localization.LanguageRepository
import com.qlic.mobile.feature.account.AccountApi
import com.qlic.mobile.feature.account.AccountRepositoryImpl
import com.qlic.mobile.feature.auth.data.AndroidKeystoreTokenCipher
import com.qlic.mobile.feature.auth.data.AuthApi
import com.qlic.mobile.feature.auth.data.AccountSessionApi
import com.qlic.mobile.feature.auth.data.AuthRepositoryImpl
import com.qlic.mobile.feature.auth.data.EncryptedSessionStore
import com.qlic.mobile.feature.auth.data.SessionStore
import com.qlic.mobile.feature.auth.domain.AuthRepository
import com.qlic.mobile.feature.auth.domain.SignInUseCase
import com.qlic.mobile.feature.auth.domain.SignUpUseCase
import com.qlic.mobile.feature.auth.domain.SwitchAccountUseCase
import com.qlic.mobile.feature.alerts.data.AlertApi
import com.qlic.mobile.feature.alerts.data.AlertRepositoryImpl
import com.qlic.mobile.feature.consumption.data.ConsumptionApi
import com.qlic.mobile.feature.consumption.data.ConsumptionRepositoryImpl
import com.qlic.mobile.feature.devices.data.DeviceApi
import com.qlic.mobile.feature.dashboard.data.MonitoringApi
import com.qlic.mobile.feature.dashboard.data.MonitoringRepository
import com.qlic.mobile.feature.reports.data.ReportsApi
import com.qlic.mobile.feature.notifications.data.DeviceTokenRequest
import com.qlic.mobile.feature.notifications.data.NotificationsApi
import com.qlic.mobile.feature.tanks.data.TanksApi
import com.qlic.mobile.feature.sharing.data.SharingApi
import com.qlic.mobile.feature.sharing.data.SharingRepositoryImpl
import com.qlic.mobile.feature.support.data.SupportApi
import com.qlic.mobile.feature.support.data.SupportRepositoryImpl
import com.qlic.mobile.feature.devices.data.DeviceRepositoryImpl
import com.qlic.mobile.feature.subscriptions.data.SubscriptionApi
import com.qlic.mobile.feature.subscriptions.data.PlanCatalogApi
import com.qlic.mobile.feature.subscriptions.data.SubscriptionRepositoryImpl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import com.qlic.mobile.core.network.apiCall

private val Context.languageDataStore by preferencesDataStore(name = "language_preferences")
private val Context.sessionDataStore by preferencesDataStore(name = "secure_session_preferences")

class QlicApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val sessionSnapshot: SessionSnapshot by lazy { SessionSnapshot() }

    val languageRepository: LanguageRepository by lazy {
        DataStoreLanguageRepository(languageDataStore)
    }

    val sessionStore: SessionStore by lazy {
        EncryptedSessionStore(
            dataStore = sessionDataStore,
            tokenCipher = AndroidKeystoreTokenCipher(),
            onSessionChanged = sessionSnapshot::updateSession,
        )
    }

    private val publicRetrofit by lazy { ApiClientFactory.createPublicRetrofit(sessionSnapshot) }

    val authRepository: AuthRepository by lazy {
        AuthRepositoryImpl(
            api = publicRetrofit.create(AuthApi::class.java),
            sessionStore = sessionStore,
            accountSessionApi = accountSwitchRetrofit.create(AccountSessionApi::class.java),
        )
    }

    private val accountSwitchRetrofit by lazy {
        ApiClientFactory.createAuthenticatedRetrofit(
            sessionSnapshot = sessionSnapshot,
            onUnauthorized = { expired -> applicationScope.launch { sessionStore.clearIfCurrent(expired.sessionId) } },
        )
    }

    val signInUseCase: SignInUseCase by lazy { SignInUseCase(authRepository) }
    val signUpUseCase: SignUpUseCase by lazy { SignUpUseCase(authRepository) }
    val switchAccountUseCase: SwitchAccountUseCase by lazy { SwitchAccountUseCase(authRepository) }

    private val notificationsApi by lazy {
        ApiClientFactory.createAuthenticatedRetrofit(
            sessionSnapshot = sessionSnapshot,
            onUnauthorized = { expired -> applicationScope.launch { sessionStore.clearIfCurrent(expired.sessionId) } },
        ).create(NotificationsApi::class.java)
    }

    suspend fun registerPushToken() {
        val token = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()?.trim().orEmpty()
        if (token.isNotEmpty()) apiCall { notificationsApi.register(DeviceTokenRequest(token)) }
    }

    suspend fun unregisterPushToken() {
        val token = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()?.trim().orEmpty()
        if (token.isNotEmpty()) apiCall { notificationsApi.unregister(token) }
    }

    internal fun apiForSession(sessionId: String) = QlicSessionApi(
        context = this,
        sessionSnapshot = sessionSnapshot,
        authenticatedRetrofit = ApiClientFactory.createAuthenticatedRetrofit(
            sessionSnapshot = sessionSnapshot,
            expectedSessionId = sessionId,
            onUnauthorized = { expired ->
                applicationScope.launch { sessionStore.clearIfCurrent(expired.sessionId) }
            },
        ),
        planCatalog = publicRetrofit.create(PlanCatalogApi::class.java),
    )

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            languageRepository.language.collectLatest { language ->
                sessionSnapshot.updateLanguageTag(language.languageTag)
            }
        }
    }
}

internal class QlicSessionApi(
    private val context: Context,
    private val sessionSnapshot: SessionSnapshot,
    private val authenticatedRetrofit: Retrofit,
    private val planCatalog: PlanCatalogApi,
) {
    val monitoringRepository by lazy {
        MonitoringRepository(authenticatedRetrofit.create(MonitoringApi::class.java), sessionSnapshot, context)
    }
    val accounts by lazy {
        AccountRepositoryImpl(authenticatedRetrofit.create(AccountApi::class.java))
    }
    val reportsApi by lazy { authenticatedRetrofit.create(ReportsApi::class.java) }
    val tanksApi by lazy { authenticatedRetrofit.create(TanksApi::class.java) }

    val deviceRepository by lazy {
        DeviceRepositoryImpl(
            api = authenticatedRetrofit.create(DeviceApi::class.java),
            sessionSnapshot = sessionSnapshot,
        )
    }

    val alertRepository by lazy {
        AlertRepositoryImpl(
            api = authenticatedRetrofit.create(AlertApi::class.java),
            sessionSnapshot = sessionSnapshot,
        )
    }

    val subscriptionRepository by lazy {
        SubscriptionRepositoryImpl(
            api = authenticatedRetrofit.create(SubscriptionApi::class.java),
            sessionSnapshot = sessionSnapshot,
            catalogApi = planCatalog,
        )
    }

    val consumptionRepository by lazy {
        ConsumptionRepositoryImpl(authenticatedRetrofit.create(ConsumptionApi::class.java))
    }

    val supportRepository by lazy {
        SupportRepositoryImpl(authenticatedRetrofit.create(SupportApi::class.java))
    }

    val sharingRepository by lazy {
        SharingRepositoryImpl(authenticatedRetrofit.create(SharingApi::class.java))
    }

}
