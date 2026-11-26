package com.qlic.mobile.feature.account

import com.google.gson.annotations.SerializedName
import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.core.network.apiCall
import com.qlic.mobile.feature.auth.domain.AccountPermission
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT

interface AccountApi {
    @GET("api/v1/accounts/me")
    suspend fun getProfile(): Response<AccountProfileDto>

    @PUT("api/v1/accounts/me")
    suspend fun updateProfile(@Body request: ProfileUpdate): Response<AccountProfileDto>
}

data class AccountProfileDto(
    @SerializedName("accountId") val accountId: String,
    @SerializedName("accountName") val accountName: String,
    @SerializedName("email") val email: String,
    @SerializedName("fullName") val fullName: String,
    @SerializedName("phone") val phone: String?,
    @SerializedName("permission") val permission: String?,
)

data class AccountProfile(
    val accountId: String,
    val accountName: String,
    val email: String,
    val fullName: String,
    val phone: String?,
    val permission: AccountPermission,
)

data class ProfileUpdate(
    @SerializedName("fullName") val fullName: String,
    @SerializedName("phone") val phone: String?,
    @SerializedName("accountName") val accountName: String?,
)

interface AccountRepository {
    suspend fun getProfile(): ApiResult<AccountProfile>
    suspend fun updateProfile(request: ProfileUpdate): ApiResult<AccountProfile>
}

class AccountRepositoryImpl(private val api: AccountApi) : AccountRepository {
    override suspend fun getProfile(): ApiResult<AccountProfile> =
        apiCall { api.getProfile() }.toProfileResult()

    override suspend fun updateProfile(request: ProfileUpdate): ApiResult<AccountProfile> =
        apiCall { api.updateProfile(request) }.toProfileResult()

    private fun ApiResult<AccountProfileDto>.toProfileResult(): ApiResult<AccountProfile> = when (this) {
        is ApiResult.Success -> ApiResult.Success(
            AccountProfile(
                accountId = value.accountId,
                accountName = value.accountName,
                email = value.email,
                fullName = value.fullName,
                phone = value.phone,
                permission = AccountPermission.fromApi(value.permission),
            ),
        )
        ApiResult.Empty -> ApiResult.Empty
        ApiResult.NetworkError -> ApiResult.NetworkError
        ApiResult.Unauthorized -> ApiResult.Unauthorized
        is ApiResult.Failure -> this
    }
}
