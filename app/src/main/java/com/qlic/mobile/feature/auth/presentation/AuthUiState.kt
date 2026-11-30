package com.qlic.mobile.feature.auth.presentation

import com.qlic.mobile.feature.auth.domain.AccountPermission
import com.qlic.mobile.feature.auth.domain.AuthError
import com.qlic.mobile.feature.auth.domain.TermsOfService

enum class AuthMode { SignIn, SignUp, ResetRequest, ResetConfirm }

data class AccountSwitchTarget(val accountId: String?, val accountName: String?)

sealed interface TermsUiState {
    data object Loading : TermsUiState
    data object Unavailable : TermsUiState
    data class Available(val terms: TermsOfService) : TermsUiState
}

data class AuthUiState(
    val mode: AuthMode = AuthMode.SignIn,
    val fullName: String = "",
    val email: String = "",
    val password: String = "",
    val passwordConfirmation: String = "",
    val resetToken: String = "",
    val resetRequested: Boolean = false,
    val acceptedTerms: Boolean = false,
    val isLoading: Boolean = false,
    val isAuthenticated: Boolean = false,
    val accountId: String = "",
    val sessionEmail: String = "",
    val sessionFullName: String = "",
    val error: AuthError? = null,
    val sessionId: String? = null,
    val permission: AccountPermission = AccountPermission.Unknown,
    val accountSwitch: AccountSwitchTarget? = null,
    val termsDialog: TermsUiState? = null,
) {
    val canWrite: Boolean get() = permission.canWrite
    val isOwner: Boolean get() = permission == AccountPermission.Owner
}
