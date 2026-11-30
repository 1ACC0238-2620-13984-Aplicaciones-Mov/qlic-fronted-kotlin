package com.qlic.mobile.feature.auth.data

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.POST

interface AuthApi {
    @POST("api/v1/authentication/sign-in")
    suspend fun signIn(@Body request: SignInDto): Response<AuthenticationDto>

    @POST("api/v1/authentication/sign-up")
    suspend fun signUp(@Body request: SignUpDto): Response<AccountDto>

    @GET("api/v1/terms-of-service/current")
    suspend fun getTerms(): Response<TermsOfServiceDto>

    @POST("api/v1/authentication/password-reset/request")
    suspend fun requestPasswordReset(@Body request: PasswordResetRequestDto): Response<Unit>

    @POST("api/v1/authentication/password-reset/confirm")
    suspend fun confirmPasswordReset(@Body request: PasswordResetConfirmationDto): Response<Unit>
}

data class PasswordResetRequestDto(@SerializedName("email") val email: String)

data class PasswordResetConfirmationDto(
    @SerializedName("token") val token: String,
    @SerializedName("newPassword") val newPassword: String,
)

data class SignInDto(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
)

interface AccountSessionApi {
    @POST("api/v1/accounts/{accountId}/sessions")
    suspend fun switchAccount(@Path("accountId") accountId: String): Response<AuthenticationDto>
}

data class TermsOfServiceDto(
    @SerializedName("version") val version: String,
    @SerializedName("language") val language: String,
    @SerializedName("title") val title: String,
    @SerializedName("content") val content: String,
    @SerializedName("updatedOn") val updatedOn: String,
)

data class SignUpDto(
    @SerializedName("fullName") val fullName: String,
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("acceptTerms") val acceptTerms: Boolean,
)

data class AccountDto(
    @SerializedName("subscriberId") val subscriberId: String,
    @SerializedName("accountId") val accountId: String,
    @SerializedName("email") val email: String,
    @SerializedName("fullName") val fullName: String,
    @SerializedName("phone") val phone: String?,
    @SerializedName("accountName") val accountName: String,
    @SerializedName("createdAt") val createdAt: String,
)

data class AuthenticationDto(
    @SerializedName("subscriberId") val subscriberId: String,
    @SerializedName("accountId") val accountId: String,
    @SerializedName("email") val email: String,
    @SerializedName("fullName") val fullName: String,
    @SerializedName("token") val token: String,
    @SerializedName("tokenType") val tokenType: String,
    @SerializedName("expiresAt") val expiresAt: String,
    @SerializedName("permission") val permission: String? = null,
    @SerializedName("accountName") val accountName: String? = null,
    @SerializedName("sharedAccounts") val sharedAccounts: List<SharedAccountDto> = emptyList(),
)

data class SharedAccountDto(
    @SerializedName("accountId") val accountId: String,
    @SerializedName("accountName") val accountName: String,
    @SerializedName("permission") val permission: String? = null,
)
