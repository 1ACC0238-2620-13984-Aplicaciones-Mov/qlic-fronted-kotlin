package com.qlic.mobile.feature.auth.data

import com.qlic.mobile.feature.auth.domain.AccountPermission
import com.qlic.mobile.feature.auth.domain.AuthResult
import com.qlic.mobile.feature.auth.domain.AuthSession
import com.qlic.mobile.feature.auth.domain.SignInRequest
import com.qlic.mobile.feature.auth.domain.SignUpRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import retrofit2.Response

class AuthRepositoryImplTest {
    @Test
    fun `sign in maps backend response and stores session`() = runBlocking {
        val sessionStore = FakeSessionStore()
        val repository = AuthRepositoryImpl(FakeAuthApi(), sessionStore)

        val result = repository.signIn(SignInRequest("ana@qlic.com", "valid-pass"))

        assertTrue(result is AuthResult.Success<*>)
        val session = (result as AuthResult.Success<AuthSession>).value
        assertEquals("account-uuid", session.accountId)
        assertEquals("ana@qlic.com", session.email)
        assertEquals("Ana Ruiz", session.fullName)
        assertEquals("Bearer", session.tokenType)
        assertEquals("2026-12-01T00:00:00Z", session.expiresAt)
        assertEquals("jwt-token", sessionStore.savedSession?.accessToken)
    }

    @Test
    fun `sign up creates account then signs in to establish session`() = runBlocking {
        val api = FakeAuthApi()
        val repository = AuthRepositoryImpl(api, FakeSessionStore())

        val result = repository.signUp(
            SignUpRequest("Ana Ruiz", "ana@qlic.com", "valid-pass", acceptedTerms = true),
        )

        assertTrue(result is AuthResult.Success<*>)
        assertTrue(api.signUpCalled)
        assertTrue(api.signInCalled)
    }

    @Test
    fun `shared account session replaces the token and persists backend permission`() = runBlocking {
        val api = FakeAuthApi()
        val store = FakeSessionStore()
        val sessions = FakeAccountSessionApi()
        val repository = AuthRepositoryImpl(api, store, sessions)

        repository.switchAccount("shared-account")

        assertEquals("shared-account", sessions.requestedAccountId)
        assertEquals("shared-account", store.savedSession?.accountId)
        assertEquals(AccountPermission.Viewer, store.savedSession?.permission)
    }

    @Test
    fun `sign in preserves coroutine cancellation`() {
        assertThrows(CancellationException::class.java) {
            runBlocking {
                val repository = AuthRepositoryImpl(
                    api = object : AuthApi by FakeAuthApi() {
                        override suspend fun signIn(request: SignInDto): Response<AuthenticationDto> {
                            throw CancellationException("cancelled")
                        }
                    },
                    sessionStore = FakeSessionStore(),
                )

                repository.signIn(SignInRequest("ana@qlic.com", "valid-pass"))
            }
        }
    }

    private class FakeAuthApi : AuthApi {
        var signUpCalled = false
        var signInCalled = false
        var lastSignIn: SignInDto? = null

        override suspend fun getTerms(): Response<TermsOfServiceDto> = Response.success(
            TermsOfServiceDto("1.0", "en", "Terms", "Service terms", "2026-11-10"),
        )

        override suspend fun signIn(request: SignInDto): Response<AuthenticationDto> {
            signInCalled = true
            lastSignIn = request
            return Response.success(
                AuthenticationDto(
                    subscriberId = "subscriber-uuid",
                    accountId = "account-uuid",
                    email = request.email,
                    fullName = "Ana Ruiz",
                    token = "jwt-token",
                    tokenType = "Bearer",
                    expiresAt = "2026-12-01T00:00:00Z",
                    permission = "OWNER",
                ),
            )
        }

        override suspend fun signUp(request: SignUpDto): Response<AccountDto> {
            signUpCalled = true
            return Response.success(
                201,
                AccountDto(
                    subscriberId = "subscriber-uuid",
                    accountId = "account-uuid",
                    email = request.email,
                    fullName = request.fullName,
                    phone = request.phone,
                    accountName = "Ana's account",
                    createdAt = "2026-11-10T00:00:00Z",
                ),
            )
        }

        override suspend fun requestPasswordReset(request: PasswordResetRequestDto): Response<Unit> = Response.success(202, Unit)

        override suspend fun confirmPasswordReset(request: PasswordResetConfirmationDto): Response<Unit> = Response.success(204, Unit)
    }

    private class FakeAccountSessionApi : AccountSessionApi {
        var requestedAccountId: String? = null

        override suspend fun switchAccount(accountId: String): Response<AuthenticationDto> {
            requestedAccountId = accountId
            return Response.success(
                AuthenticationDto(
                    subscriberId = "subscriber-uuid",
                    accountId = accountId,
                    email = "ana@qlic.com",
                    fullName = "Ana Ruiz",
                    token = "shared-jwt-token",
                    tokenType = "Bearer",
                    expiresAt = "2026-12-01T00:00:00Z",
                    permission = "VIEWER",
                ),
            )
        }
    }

    private class FakeSessionStore : SessionStore {
        private val state = MutableStateFlow<AuthSession?>(null)
        override val session: Flow<AuthSession?> = state
        val savedSession: AuthSession? get() = state.value

        override suspend fun save(session: AuthSession) {
            state.value = session
        }

        override suspend fun clear() {
            state.value = null
        }

        override suspend fun clearIfCurrent(sessionId: String) {
            if (state.value?.sessionId == sessionId) state.value = null
        }
    }
}
