package com.qlic.mobile.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.feature.auth.data.SessionStore
import com.qlic.mobile.feature.auth.domain.AccountPermission
import com.qlic.mobile.feature.auth.domain.AuthResult
import com.qlic.mobile.feature.auth.domain.SignInRequest
import com.qlic.mobile.feature.auth.domain.SignInUseCase
import com.qlic.mobile.feature.auth.domain.SignUpRequest
import com.qlic.mobile.feature.auth.domain.SignUpUseCase
import com.qlic.mobile.feature.auth.domain.SwitchAccountUseCase
import com.qlic.mobile.feature.auth.domain.TermsOfService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AuthViewModel(
    private val signInUseCase: SignInUseCase,
    private val signUpUseCase: SignUpUseCase,
    private val switchAccountUseCase: SwitchAccountUseCase,
    private val sessionStore: SessionStore,
    private val getTerms: suspend () -> ApiResult<TermsOfService> = { ApiResult.Empty },
    private val requestPasswordReset: suspend (String) -> AuthResult<Unit> = { AuthResult.Failure(com.qlic.mobile.feature.auth.domain.AuthError.Unknown) },
    private val confirmPasswordReset: suspend (String, String) -> AuthResult<Unit> = { _, _ -> AuthResult.Failure(com.qlic.mobile.feature.auth.domain.AuthError.Unknown) },
) : ViewModel() {
    private val mutableState = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = mutableState.asStateFlow()
    private var authentication: Job? = null
    private var termsRequest: Job? = null

    init {
        viewModelScope.launch {
            sessionStore.session.collect { session ->
                mutableState.update {
                    val changedSession = it.sessionId != session?.sessionId
                    it.copy(
                        mode = if (changedSession && session == null) AuthMode.SignIn else it.mode,
                        isAuthenticated = session != null,
                        accountId = session?.accountId.orEmpty(),
                        sessionEmail = session?.email.orEmpty(),
                        sessionFullName = session?.fullName.orEmpty(),
                        sessionId = session?.sessionId,
                        permission = session?.permission ?: AccountPermission.Unknown,
                        accountSwitch = if (changedSession) null else it.accountSwitch,
                        password = if (changedSession) "" else it.password,
                        fullName = if (changedSession) "" else it.fullName,
                        email = if (changedSession) "" else it.email,
                        acceptedTerms = if (changedSession) false else it.acceptedTerms,
                        error = if (changedSession) null else it.error,
                    )
                }
            }
        }
    }

    fun onEmailChanged(value: String) = mutableState.update { it.copy(email = value, error = null) }
    fun onPasswordChanged(value: String) = mutableState.update { it.copy(password = value, error = null) }
    fun onPasswordConfirmationChanged(value: String) = mutableState.update { it.copy(passwordConfirmation = value, error = null) }
    fun onResetTokenChanged(value: String) = mutableState.update { it.copy(resetToken = value, error = null) }
    fun beginPasswordReset() = mutableState.update { AuthUiState(mode = AuthMode.ResetRequest, email = it.email) }
    fun onNameChanged(value: String) = mutableState.update { it.copy(fullName = value, error = null) }
    fun onTermsChanged(value: Boolean) = mutableState.update { it.copy(acceptedTerms = value, error = null) }
    fun onModeChanged(mode: AuthMode) {
        if (mutableState.value.isLoading) return
        dismissTerms()
        mutableState.update { AuthUiState(mode = mode) }
    }

    fun switchAccount(accountId: String?, accountName: String? = null) {
        val current = mutableState.value
        if (!current.isAuthenticated || current.isLoading || current.accountId == accountId) return
        mutableState.update {
            it.copy(accountSwitch = AccountSwitchTarget(accountId, accountName), password = "", error = null)
        }
    }

    fun dismissAccountSwitch() {
        mutableState.update {
            if (it.isLoading) it else it.copy(accountSwitch = null, password = "", error = null)
        }
    }

    fun showTerms() {
        termsRequest?.cancel()
        mutableState.update { it.copy(termsDialog = TermsUiState.Loading) }
        termsRequest = viewModelScope.launch {
            val result = getTerms()
            mutableState.update {
                it.copy(
                    termsDialog = if (result is ApiResult.Success) TermsUiState.Available(result.value)
                    else TermsUiState.Unavailable,
                )
            }
        }
    }

    fun dismissTerms() {
        termsRequest?.cancel()
        mutableState.update { it.copy(termsDialog = null) }
    }

    fun submit() {
        val snapshot = mutableState.value
        val target = snapshot.accountSwitch
        if (snapshot.isLoading || (snapshot.isAuthenticated && target == null)) return
        mutableState.update { it.copy(isLoading = true, error = null) }
        authentication = viewModelScope.launch {
            val result = when {
                target != null -> target.accountId?.let { switchAccountUseCase(it) }
                    ?: AuthResult.Failure(com.qlic.mobile.feature.auth.domain.AuthError.Unknown)
                snapshot.mode == AuthMode.SignIn -> signInUseCase(SignInRequest(snapshot.email, snapshot.password))
                snapshot.mode == AuthMode.ResetRequest -> requestPasswordReset(snapshot.email)
                snapshot.mode == AuthMode.ResetConfirm -> if (snapshot.resetToken.isBlank() || snapshot.password != snapshot.passwordConfirmation || snapshot.password.length !in 8..72) AuthResult.Failure(com.qlic.mobile.feature.auth.domain.AuthError.InvalidPassword) else confirmPasswordReset(snapshot.resetToken, snapshot.password)
                else -> signUpUseCase(
                    SignUpRequest(
                        fullName = snapshot.fullName,
                        email = snapshot.email,
                        password = snapshot.password,
                        acceptedTerms = snapshot.acceptedTerms,
                    ),
                )
            }
            mutableState.update {
                when (result) {
                    is AuthResult.Success -> when (snapshot.mode) {
                        AuthMode.ResetRequest -> it.copy(isLoading = false, mode = AuthMode.ResetConfirm, resetRequested = true, password = "", passwordConfirmation = "")
                        AuthMode.ResetConfirm -> AuthUiState(mode = AuthMode.SignIn)
                        else -> it.copy(isLoading = false, password = "", accountSwitch = null)
                    }
                    is AuthResult.Failure -> it.copy(isLoading = false, error = result.error)
                }
            }
        }
    }

    fun signOut() {
        authentication?.cancel()
        mutableState.update { it.copy(isLoading = false, accountSwitch = null, password = "", error = null) }
        viewModelScope.launch { sessionStore.clear() }
    }

    class Factory(
        private val signInUseCase: SignInUseCase,
        private val signUpUseCase: SignUpUseCase,
        private val switchAccountUseCase: SwitchAccountUseCase,
        private val sessionStore: SessionStore,
        private val getTerms: suspend () -> ApiResult<TermsOfService> = { ApiResult.Empty },
        private val requestPasswordReset: suspend (String) -> AuthResult<Unit> = { AuthResult.Failure(com.qlic.mobile.feature.auth.domain.AuthError.Unknown) },
        private val confirmPasswordReset: suspend (String, String) -> AuthResult<Unit> = { _, _ -> AuthResult.Failure(com.qlic.mobile.feature.auth.domain.AuthError.Unknown) },
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AuthViewModel(signInUseCase, signUpUseCase, switchAccountUseCase, sessionStore, getTerms, requestPasswordReset, confirmPasswordReset) as T
    }
}
