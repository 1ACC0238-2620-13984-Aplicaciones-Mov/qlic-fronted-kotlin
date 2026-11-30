package com.qlic.mobile.feature.tanks.data

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface TanksApi {
    @GET("api/v1/tanks")
    suspend fun getTanks(@Query("locationId") locationId: String?): Response<List<TankDto>>

    @GET("api/v1/tanks/{tankId}")
    suspend fun getTank(@Path("tankId") tankId: String): Response<TankDto>

    @GET("api/v1/tanks/{tankId}/levels")
    suspend fun getLevels(
        @Path("tankId") tankId: String,
        @Query("from") from: String,
        @Query("to") to: String,
    ): Response<List<TankLevelDto>>

    @POST("api/v1/tanks")
    suspend fun createTank(@Body request: SaveTankDto): Response<TankDto>

    @PUT("api/v1/tanks/{tankId}")
    suspend fun updateTank(@Path("tankId") tankId: String, @Body request: SaveTankDto): Response<TankDto>
}

data class SaveTankDto(
    @SerializedName("locationId") val locationId: String,
    @SerializedName("name") val name: String,
    @SerializedName("capacityLiters") val capacityLiters: BigDecimal,
    @SerializedName("criticalLevelPercentage") val criticalLevelPercentage: BigDecimal,
    @SerializedName("deviceId") val deviceId: String?,
)

data class TankDto(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("locationId") val locationId: String,
    @SerializedName("locationName") val locationName: String?,
    @SerializedName("capacityLiters") val capacityLiters: BigDecimal,
    @SerializedName("criticalLevelPercentage") val criticalLevelPercentage: BigDecimal,
    @SerializedName("deviceId") val deviceId: String?,
    @SerializedName("status") val status: String,
    @SerializedName("currentLevelPercentage") val currentLevelPercentage: BigDecimal?,
    @SerializedName("availableLiters") val availableLiters: BigDecimal?,
    @SerializedName("lastReadingAt") val lastReadingAt: String?,
    @SerializedName("prediction") val prediction: TankPredictionDto?,
)

data class TankPredictionDto(
    @SerializedName("available") val available: Boolean,
    @SerializedName("predictedCriticalAt") val predictedCriticalAt: String?,
)

data class TankLevelDto(
    @SerializedName("levelPercentage") val levelPercentage: BigDecimal,
    @SerializedName("recordedAt") val recordedAt: String,
)
