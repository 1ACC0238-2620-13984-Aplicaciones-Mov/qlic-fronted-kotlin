package com.qlic.mobile.feature.auth.domain

import java.util.UUID

data class SignInRequest(
    val email: String,
    val password: String,
)

data class SharedAccount(
    val accountId: String,
    val accountName: String,
    val permission: AccountPermission,
)

data class SignUpRequest(
    val fullName: String,
    val email: String,
    val password: String,
    val acceptedTerms: Boolean,
)

data class AuthSession(
    val accessToken: String,
    val accountId: String,
    val email: String = "",
    val fullName: String = "",
    val tokenType: String = "Bearer",
    val expiresAt: String? = null,
    val permission: AccountPermission = AccountPermission.Unknown,
    val accountName: String = "",
    val sharedAccounts: List<SharedAccount> = emptyList(),
    val sessionId: String = UUID.randomUUID().toString(),
)

enum class AccountPermission(val apiValue: String) {
    Owner("OWNER"),
    Operator("OPERATOR"),
    Viewer("VIEWER"),
    Unknown("");

    val canConfigure: Boolean get() = this == Owner || this == Operator
    val canHandleIncidents: Boolean get() = this == Owner || this == Operator
    val canManageSubscription: Boolean get() = this == Owner
    val canManageMembers: Boolean get() = this == Owner
    val canWrite: Boolean get() = canConfigure

    companion object {
        fun fromApi(value: String?): AccountPermission = entries.firstOrNull { it.apiValue == value } ?: Unknown
    }
}

data class TermsOfService(
    val version: String,
    val title: String,
    val content: String,
    val updatedOn: String,
)

enum class AuthError {
    InvalidName,
    InvalidEmail,
    InvalidPassword,
    TermsRequired,
    Unauthorized,
    Forbidden,
    Network,
    Server,
    Unknown,
}

sealed interface AuthResult<out T> {
    data class Success<T>(val value: T) : AuthResult<T>
    data class Failure(val error: AuthError) : AuthResult<Nothing>
}
