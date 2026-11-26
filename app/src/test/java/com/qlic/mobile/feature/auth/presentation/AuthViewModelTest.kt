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
        val viewModel = AuthViewModel(SignInUseCase(repository), SignUpUseCase(repository), store)
        try {
            advanceUntilIdle()
            val ownerSession = viewModel.state.value.sessionId

            viewModel.switchAccount("shared", "Shared account")
            viewModel.onPasswordChanged("test-password")
            viewModel.submit()
            advanceUntilIdle()

            assertEquals(SignInRequest("ana@qlic.com", "test-password", "shared"), repository.request)
            assertEquals("shared", viewModel.state.value.accountId)
            assertEquals(AccountPermission.Viewer, viewModel.state.value.permission)
            assertNotEquals(ownerSession, viewModel.state.value.sessionId)
            assertFalse(viewModel.state.value.canWrite)
            assertEquals("", viewModel.state.value.password)
            assertNull(viewModel.state.value.accountSwitch)

            viewModel.switchAccount(null)
            viewModel.onPasswordChanged("test-password")
            viewModel.submit()
            advanceUntilIdle()

            assertNull(repository.request?.accountId)
            assertEquals("own", viewModel.state.value.accountId)
            assertTrue(viewModel.state.value.isOwner)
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
        val viewModel = AuthViewModel(SignInUseCase(repository), SignUpUseCase(repository), store)
        try {
            advanceUntilIdle()
            val ownerSession = viewModel.state.value.sessionId

            viewModel.switchAccount("revoked", "Former account")
            viewModel.onPasswordChanged("test-password")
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

        override suspend fun signIn(request: SignInRequest): AuthResult<AuthSession> {
            this.request = request
            if (request.accountId == "revoked") return AuthResult.Failure(AuthError.Forbidden)
            val session = AuthSession(
                "fresh-token",
                request.accountId ?: "own",
                email = request.email,
                permission = if (request.accountId == null) AccountPermission.Owner else AccountPermission.Viewer,
            )
            store.save(session)
            return AuthResult.Success(session)
        }

        override suspend fun signUp(request: SignUpRequest): AuthResult<AuthSession> =
            error("This test signs in with an existing account")

        override suspend fun getTerms(): ApiResult<TermsOfService> = ApiResult.Empty
    }
}
