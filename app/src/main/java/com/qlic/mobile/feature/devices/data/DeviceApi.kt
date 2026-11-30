package com.qlic.mobile.feature.devices.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface DeviceApi {
    @GET("api/v1/devices")
    suspend fun getDevices(@Query("locationId") locationId: String?): Response<List<DeviceDto>>

    @POST("api/v1/devices")
    suspend fun registerDevice(@Body request: RegisterDeviceDto): Response<DeviceDto>

    @PATCH("api/v1/devices/{id}/water-point")
    suspend fun assignWaterPoint(
        @Path("id") deviceId: String,
        @Body request: AssignWaterPointDto,
    ): Response<DeviceDto>

    @PUT("api/v1/devices/{id}")
    suspend fun updateDevice(
        @Path("id") deviceId: String,
        @Body request: UpdateDeviceDto,
    ): Response<DeviceDto>

    @DELETE("api/v1/devices/{id}")
    suspend fun deleteDevice(@Path("id") deviceId: String): Response<Unit>
}
