package com.qlic.mobile.feature.auth.domain

import com.qlic.mobile.core.network.ApiResult

interface AuthRepository {
    suspend fun signIn(request: SignInRequest): AuthResult<AuthSession>

    suspend fun signUp(request: SignUpRequest): AuthResult<AuthSession>

    suspend fun switchAccount(accountId: String): AuthResult<AuthSession>

    suspend fun getTerms(): ApiResult<TermsOfService>
}
