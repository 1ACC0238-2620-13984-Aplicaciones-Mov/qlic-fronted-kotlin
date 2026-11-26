package com.qlic.mobile.feature.auth.data

import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.core.network.apiCall
import com.qlic.mobile.feature.auth.domain.AccountPermission
import com.qlic.mobile.feature.auth.domain.AuthError
import com.qlic.mobile.feature.auth.domain.AuthRepository
import com.qlic.mobile.feature.auth.domain.AuthResult
import com.qlic.mobile.feature.auth.domain.AuthSession
import com.qlic.mobile.feature.auth.domain.SignInRequest
import com.qlic.mobile.feature.auth.domain.SignUpRequest
import com.qlic.mobile.feature.auth.domain.TermsOfService
import java.io.IOException
import kotlinx.coroutines.CancellationException
import retrofit2.Response

class AuthRepositoryImpl(
    private val api: AuthApi,
    private val sessionStore: SessionStore,
) : AuthRepository {
    override suspend fun signIn(request: SignInRequest): AuthResult<AuthSession> = try {
        val response = api.signIn(SignInDto(request.email, request.password, request.accountId))
        response.toAuthResult()
            ?.takeIf { request.accountId == null || it.accountId == request.accountId }
            ?.also { sessionStore.save(it) }
            ?.let { AuthResult.Success(it) }
            ?: AuthResult.Failure(response.toAuthError())
    } catch (exception: CancellationException) {
        throw exception
    } catch (_: IOException) {
        AuthResult.Failure(AuthError.Network)
    } catch (_: Exception) {
        AuthResult.Failure(AuthError.Unknown)
    }

    override suspend fun signUp(request: SignUpRequest): AuthResult<AuthSession> = try {
        val response = api.signUp(
            SignUpDto(
                fullName = request.fullName,
                email = request.email,
                password = request.password,
                acceptTerms = request.acceptedTerms,
            ),
        )
        if (response.isSuccessful && response.body() != null) {
            signIn(SignInRequest(request.email, request.password))
        } else {
            AuthResult.Failure(response.toAuthError())
        }
    } catch (exception: CancellationException) {
        throw exception
    } catch (_: IOException) {
        AuthResult.Failure(AuthError.Network)
    } catch (_: Exception) {
        AuthResult.Failure(AuthError.Unknown)
    }

    override suspend fun getTerms(): ApiResult<TermsOfService> = when (val result = apiCall { api.getTerms() }) {
        is ApiResult.Success -> result.value.let {
            ApiResult.Success(TermsOfService(it.version, it.title, it.content, it.updatedOn))
        }
        ApiResult.Empty -> ApiResult.Empty
        ApiResult.NetworkError -> ApiResult.NetworkError
        ApiResult.Unauthorized -> ApiResult.Unauthorized
        is ApiResult.Failure -> result
    }

    private fun Response<AuthenticationDto>.toAuthResult(): AuthSession? = body()
        ?.takeIf { isSuccessful }
        ?.let { body ->
            AuthSession(
                accessToken = body.token,
                accountId = body.accountId,
                email = body.email,
                fullName = body.fullName,
                tokenType = body.tokenType,
                expiresAt = body.expiresAt,
                permission = AccountPermission.fromApi(body.permission),
            )
        }

    private fun Response<*>.toAuthError(): AuthError = when (code()) {
        401 -> AuthError.Unauthorized
        403 -> AuthError.Forbidden
        in 500..599 -> AuthError.Server
        else -> AuthError.Unknown
    }
}
