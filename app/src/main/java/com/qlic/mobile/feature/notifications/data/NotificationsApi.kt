package com.qlic.mobile.feature.notifications.data

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST
import retrofit2.http.Query

interface NotificationsApi {
    @POST("api/v1/notifications/device-tokens")
    suspend fun register(@Body request: DeviceTokenRequest): Response<Unit>

    @DELETE("api/v1/notifications/device-tokens")
    suspend fun unregister(@Query("token") token: String): Response<Unit>
}

data class DeviceTokenRequest(
    @SerializedName("token") val token: String,
    @SerializedName("platform") val platform: String = "ANDROID",
)
