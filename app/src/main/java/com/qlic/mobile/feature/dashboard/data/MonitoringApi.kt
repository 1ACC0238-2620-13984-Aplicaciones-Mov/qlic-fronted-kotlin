package com.qlic.mobile.feature.dashboard.data

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface MonitoringApi {
    @GET("api/v1/monitoring/dashboard")
    suspend fun getDashboard(
        @Query("locationId") locationId: String?,
        @Header("If-None-Match") ifNoneMatch: String?,
    ): Response<MonitoringDashboard>

    @GET("api/v1/consumption-readings")
    suspend fun getConsumptionReadings(
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("locationId") locationId: String?,
    ): Response<List<MonitoringReading>>

    @GET("api/v1/locations")
    suspend fun getLocations(): Response<List<MonitoringLocation>>

    @POST("api/v1/locations")
    suspend fun createLocation(@Body body: CreateLocation): Response<MonitoringLocation>

    @GET("api/v1/water-points")
    suspend fun getWaterPoints(@Query("locationId") locationId: String?): Response<List<MonitoringWaterPoint>>

    @POST("api/v1/water-points")
    suspend fun createWaterPoint(@Body body: CreateWaterPoint): Response<MonitoringWaterPoint>
}

data class MonitoringReading(
    @SerializedName("recordedAt") val recordedAt: String?,
    @SerializedName("volumeLiters") val volumeLiters: Double?,
)

data class MonitoringLocation(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
)

data class MonitoringWaterPoint(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("locationId") val locationId: String,
    @SerializedName("locationName") val locationName: String?,
)

data class CreateLocation(@SerializedName("name") val name: String)

data class CreateWaterPoint(
    @SerializedName("locationId") val locationId: String,
    @SerializedName("name") val name: String,
)

data class MonitoringDashboard(
    @SerializedName("locationId") val locationId: String?,
    @SerializedName("generatedAt") val generatedAt: String,
    @SerializedName("lastReadingAt") val lastReadingAt: String?,
    @SerializedName("todayLiters") val todayLiters: Double,
    @SerializedName("monthLiters") val monthLiters: Double,
    @SerializedName("currentFlowLitersPerMinute") val currentFlowLitersPerMinute: Double,
    @SerializedName("averagePressureBar") val averagePressureBar: Double?,
    @SerializedName("devices") val devices: MonitoringDeviceSummary,
    @SerializedName("waterPoints") val waterPoints: List<MonitoringPointTelemetry>,
)

data class MonitoringDeviceSummary(
    @SerializedName("total") val total: Int,
    @SerializedName("online") val online: Int,
    @SerializedName("lowBattery") val lowBattery: Int,
    @SerializedName("offline") val offline: Int,
    @SerializedName("withoutWaterPoint") val withoutWaterPoint: Int,
)

data class MonitoringPointTelemetry(
    @SerializedName("waterPointId") val waterPointId: String,
    @SerializedName("name") val name: String,
    @SerializedName("locationName") val locationName: String?,
    @SerializedName("todayLiters") val todayLiters: Double,
    @SerializedName("monthLiters") val monthLiters: Double,
    @SerializedName("lastFlowLitersPerMinute") val lastFlowLitersPerMinute: Double?,
    @SerializedName("lastPressureBar") val lastPressureBar: Double?,
    @SerializedName("lastReadingAt") val lastReadingAt: String?,
)
