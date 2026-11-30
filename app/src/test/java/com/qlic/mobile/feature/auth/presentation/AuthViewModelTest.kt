package com.qlic.mobile.feature.auth.presentation

import androidx.lifecycle.viewModelScope
import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.feature.auth.data.SessionStore
import com.qlic.mobile.feature.auth.domain.AccountPermission
import com.qlic.mobile.feature.auth.domain.AuthError
import com.qlic.mobile.feature.auth.domain.AuthRepository
import com.qlic.mobile.feature.auth.domain.AuthResult
import com.qlic.mobile.feature.auth.domain.AuthSession
import com.qlic.mobile.feature.auth.domain.SignInRequest
import com.qlic.mobile.feature.auth.domain.SignInUseCase
import com.qlic.mobile.feature.auth.domain.SignUpRequest
import com.qlic.mobile.feature.auth.domain.SignUpUseCase
import com.qlic.mobile.feature.auth.domain.SwitchAccountUseCase
import com.qlic.mobile.feature.auth.domain.TermsOfService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    @Test
    fun `switching accounts uses the subscriber email and replaces the role and session`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = FakeSessionStore()
        val repository = FakeAuthRepository(store)
        val viewModel = AuthViewModel(SignInUseCase(repository), SignUpUseCase(repository), SwitchAccountUseCase(repository), store, requestPasswordReset = repository::requestPasswordReset, confirmPasswordReset = repository::confirmPasswordReset)
        try {
            advanceUntilIdle()
            val ownerSession = viewModel.state.value.sessionId

            viewModel.switchAccount("shared", "Shared account")
            viewModel.submit()
            advanceUntilIdle()

            assertEquals("shared", repository.switchRequest)
            assertEquals("shared", viewModel.state.value.accountId)
            assertEquals(AccountPermission.Viewer, viewModel.state.value.permission)
            assertNotEquals(ownerSession, viewModel.state.value.sessionId)
            assertFalse(viewModel.state.value.canWrite)
            assertNull(viewModel.state.value.accountSwitch)
        } finally {
            viewModel.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `rejected access keeps the current session until the user successfully switches`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = FakeSessionStore()
        val repository = FakeAuthRepository(store)
        val viewModel = AuthViewModel(SignInUseCase(repository), SignUpUseCase(repository), SwitchAccountUseCase(repository), store, requestPasswordReset = repository::requestPasswordReset, confirmPasswordReset = repository::confirmPasswordReset)
        try {
            advanceUntilIdle()
            val ownerSession = viewModel.state.value.sessionId

            viewModel.switchAccount("revoked", "Former account")
            viewModel.submit()
            advanceUntilIdle()

            assertEquals(AuthError.Forbidden, viewModel.state.value.error)
            assertEquals(ownerSession, viewModel.state.value.sessionId)
            assertTrue(viewModel.state.value.isOwner)
        } finally {
            viewModel.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `password reset request reports neutral success and confirmation returns to sign in`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = FakeSessionStore().also { it.clear() }
        val repository = FakeAuthRepository(store)
        val viewModel = AuthViewModel(SignInUseCase(repository), SignUpUseCase(repository), SwitchAccountUseCase(repository), store, requestPasswordReset = repository::requestPasswordReset, confirmPasswordReset = repository::confirmPasswordReset)
        try {
            advanceUntilIdle()
            viewModel.beginPasswordReset()
            viewModel.onEmailChanged("ana@qlic.com")
            viewModel.submit()
            advanceUntilIdle()

            assertEquals("ana@qlic.com", repository.resetEmail)
            assertEquals(AuthMode.ResetConfirm, viewModel.state.value.mode)
            assertTrue(viewModel.state.value.resetRequested)

            viewModel.onResetTokenChanged("single-use-token")
            viewModel.onPasswordChanged("NuevaClave2026!")
            viewModel.onPasswordConfirmationChanged("NuevaClave2026!")
            viewModel.submit()
            advanceUntilIdle()

            assertEquals("single-use-token", repository.resetToken)
            assertEquals(AuthMode.SignIn, viewModel.state.value.mode)
        } finally {
            viewModel.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `invalid reset confirmation does not call the repository`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = FakeSessionStore().also { it.clear() }
        val repository = FakeAuthRepository(store)
        val viewModel = AuthViewModel(SignInUseCase(repository), SignUpUseCase(repository), SwitchAccountUseCase(repository), store, requestPasswordReset = repository::requestPasswordReset, confirmPasswordReset = repository::confirmPasswordReset)
        try {
            advanceUntilIdle()
            viewModel.beginPasswordReset()
            viewModel.onEmailChanged("ana@qlic.com")
            viewModel.submit()
            advanceUntilIdle()
            viewModel.onResetTokenChanged("token")
            viewModel.onPasswordChanged("short")
            viewModel.onPasswordConfirmationChanged("different")
            viewModel.submit()
            advanceUntilIdle()

            assertNull(repository.resetToken)
            assertEquals(AuthError.InvalidPassword, viewModel.state.value.error)
        } finally {
            viewModel.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    private class FakeSessionStore : SessionStore {
        override val session = MutableStateFlow<AuthSession?>(
            AuthSession("owner-token", "own", email = "ana@qlic.com", permission = AccountPermission.Owner),
        )

        override suspend fun save(session: AuthSession) {
            this.session.value = session
        }

        override suspend fun clear() {
            session.value = null
        }

        override suspend fun clearIfCurrent(sessionId: String) {
            if (session.value?.sessionId == sessionId) clear()
        }
    }

    private class FakeAuthRepository(private val store: SessionStore) : AuthRepository {
        var request: SignInRequest? = null
        var switchRequest: String? = null
        var resetEmail: String? = null
        var resetToken: String? = null

        override suspend fun signIn(request: SignInRequest): AuthResult<AuthSession> {
            this.request = request
            val session = AuthSession(
                "fresh-token",
                "own",
                email = request.email,
                permission = AccountPermission.Owner,
            )
            store.save(session)
            return AuthResult.Success(session)
        }

        override suspend fun signUp(request: SignUpRequest): AuthResult<AuthSession> =
            error("This test signs in with an existing account")

        override suspend fun switchAccount(accountId: String): AuthResult<AuthSession> {
            switchRequest = accountId
            if (accountId == "revoked") return AuthResult.Failure(AuthError.Forbidden)
            val session = AuthSession(
                "fresh-token",
                accountId,
                email = "ana@qlic.com",
                permission = AccountPermission.Viewer,
            )
            store.save(session)
            return AuthResult.Success(session)
        }

        override suspend fun getTerms(): ApiResult<TermsOfService> = ApiResult.Empty

        override suspend fun requestPasswordReset(email: String): AuthResult<Unit> {
            resetEmail = email
            return AuthResult.Success(Unit)
        }

        override suspend fun confirmPasswordReset(token: String, newPassword: String): AuthResult<Unit> {
            resetToken = token
            return AuthResult.Success(Unit)
        }
    }
}
